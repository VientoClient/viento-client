package gg.viento.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import gg.viento.hud.compat.Mc;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Saves the modules (on/off, place, style, options) to config/viento-hud.json. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Config() {
    }

    private static Path file() {
        return Mc.configDir().toPath().resolve("viento-hud.json");
    }

    private static String read(Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    /** Writes next to the file first, so a crash or a full disk cannot leave half a file. */
    private static void write(Path p, String text) throws IOException {
        Files.createDirectories(p.getParent());
        Path tmp = p.resolveSibling(p.getFileName() + ".tmp");
        Files.write(tmp, text.getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** The client writes {"mode":"light"|"normal"} to config/viento-hud-launcher.json. */
    public static void loadLauncherMode() {
        try {
            Path p = Mc.configDir().toPath().resolve("viento-hud-launcher.json");
            if (!Files.exists(p)) return;
            JsonObject o = GSON.fromJson(read(p), JsonObject.class);
            Modules.lightMode = o.has("mode") && "light".equals(o.get("mode").getAsString());
        } catch (Exception e) {
            VientoHud.LOG.warn("Could not read viento-hud-launcher.json", e);
        }
    }

    private static Boolean exclusive;

    /** Window mode of newer versions (no borderless window here); kept so the file stays the same. */
    public static boolean exclusiveFullscreen() {
        if (exclusive == null) {
            exclusive = false;
            try {
                if (Files.exists(file())) {
                    JsonObject root = GSON.fromJson(read(file()), JsonObject.class);
                    if (root.has("_window")) {
                        JsonObject w = root.getAsJsonObject("_window");
                        exclusive = w.has("exclusive") && w.get("exclusive").getAsBoolean();
                    }
                }
            } catch (Exception e) {
                VientoHud.LOG.warn("Could not read window mode", e);
            }
        }
        return exclusive;
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                JsonObject root = GSON.fromJson(read(file()), JsonObject.class);
                Servers.read(root.get("_servers"));
                if (root.has("_menu")) {
                    try {
                        gg.viento.hud.screen.MenuStyle.read(root.getAsJsonObject("_menu"));
                    } catch (RuntimeException ignored) {
                        // A broken entry: keep what is there.
                    }
                }
                applyModules(root);
            }
        } catch (Exception e) {
            VientoHud.LOG.warn("Could not read viento-hud.json, using defaults", e);
            try {
                Files.copy(file(), file().resolveSibling("viento-hud.broken.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // Nothing left to save.
            }
        }
    }

    /** Sets everything that is in the file; what is missing keeps its value. */
    static void apply(JsonObject root) {
        if (root.has("_menu")) gg.viento.hud.screen.MenuStyle.read(root.getAsJsonObject("_menu"));
        for (HudModule m : Modules.ALL) {
            if (root.has(m.id)) read(m, root.getAsJsonObject(m.id));
        }
    }

    /** The modules alone, as a server layout holds them. */
    static JsonObject modules() {
        JsonObject root = toJson();
        root.remove("_menu");
        return root;
    }

    /** Like apply for modules only; one that cannot be read goes back to what it was. */
    static void applyModules(JsonObject root) {
        for (HudModule m : Modules.ALL) {
            if (!root.has(m.id)) continue;
            JsonObject before = toJson(m);
            try {
                read(m, root.getAsJsonObject(m.id));
            } catch (RuntimeException ignored) {
                // A broken entry: keep what was there before.
                read(m, before);
            }
        }
    }

    private static void read(HudModule m, JsonObject o) {
        if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
        if (o.has("ax")) {
            m.anchorX = clamp(o.get("ax").getAsInt(), 0, 2);
            m.anchorY = clamp(o.get("ay").getAsInt(), 0, 2);
            m.offX = o.get("ox").getAsInt();
            m.offY = o.get("oy").getAsInt();
            m.unanchored = false;
        } else if (o.has("x") && o.has("y")) {
            m.anchorX = m.anchorY = 0;
            m.offX = o.get("x").getAsInt();
            m.offY = o.get("y").getAsInt();
            m.unanchored = true;
        }
        if (o.has("color")) m.color = Math.floorMod(o.get("color").getAsInt(), HudModule.COLORS.length);
        if (o.has("background")) m.background = o.get("background").getAsBoolean();
        if (o.has("opacity")) m.opacity = clamp(o.get("opacity").getAsInt(), 0, 100);
        if (o.has("border")) m.border = o.get("border").getAsBoolean();
        if (o.has("shadow")) m.shadow = o.get("shadow").getAsBoolean();
        if (o.has("brackets")) m.brackets = o.get("brackets").getAsBoolean();
        if (o.has("chroma")) m.chroma = o.get("chroma").getAsBoolean();
        if (o.has("zone") && m.zone != null && java.util.Arrays.asList(Zones.LIST).contains(o.get("zone").getAsString())) {
            m.zone = o.get("zone").getAsString();
        }
        if (o.has("scale")) {
            float s = o.get("scale").getAsFloat();
            if (s == s) m.scale = Math.max(0.5f, Math.min(2f, s)); // not NaN
        }
        if (o.has("opts")) {
            JsonObject oo = o.getAsJsonObject("opts");
            for (Opt op : m.opts) {
                try {
                    if (oo.has(op.key)) op.read(oo.get(op.key));
                } catch (RuntimeException ignored) {
                    // A value of another version: keep the default.
                }
            }
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static JsonObject toJson(HudModule m) {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", m.enabled);
        if (m.unanchored) {
            o.addProperty("x", m.offX);
            o.addProperty("y", m.offY);
        } else {
            o.addProperty("ax", m.anchorX);
            o.addProperty("ay", m.anchorY);
            o.addProperty("ox", m.offX);
            o.addProperty("oy", m.offY);
        }
        o.addProperty("color", m.color);
        o.addProperty("background", m.background);
        o.addProperty("opacity", m.opacity);
        o.addProperty("border", m.border);
        o.addProperty("shadow", m.shadow);
        o.addProperty("brackets", m.brackets);
        o.addProperty("chroma", m.chroma);
        o.addProperty("scale", m.scale);
        if (m.zone != null) o.addProperty("zone", m.zone);
        if (!m.opts.isEmpty()) {
            JsonObject oo = new JsonObject();
            for (Opt op : m.opts) oo.add(op.key, op.write());
            o.add("opts", oo);
        }
        return o;
    }

    static JsonObject toJson() {
        JsonObject root = new JsonObject();
        for (HudModule m : Modules.ALL) root.add(m.id, toJson(m));
        root.add("_menu", gg.viento.hud.screen.MenuStyle.write());
        return root;
    }

    public static void save() {
        // With a server layout active the root keeps the general HUD.
        JsonObject root = Servers.general();
        if (root == null) root = toJson();
        else root.add("_menu", gg.viento.hud.screen.MenuStyle.write());
        JsonObject servers = Servers.write();
        if (servers != null) root.add("_servers", servers);
        JsonObject w = new JsonObject();
        w.addProperty("exclusive", exclusiveFullscreen());
        root.add("_window", w);
        try {
            write(file(), GSON.toJson(root));
        } catch (IOException e) {
            VientoHud.LOG.warn("Could not save viento-hud.json", e);
        }
    }

    // ------------------------------------------------------------------ share codes

    private static final String CODE = "VHUD1-";

    /** The whole HUD (places, styles, options) as one line of text. */
    public static String code() {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.util.zip.DeflaterOutputStream z = new java.util.zip.DeflaterOutputStream(out)) {
            z.write(new Gson().toJson(toJson()).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return CODE + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    /** Uses a code made by code(); false when it is not one. */
    public static boolean useCode(String text) {
        String s = text == null ? "" : text.trim();
        if (!s.startsWith(CODE) || s.length() > 100_000) return false;
        try (java.io.InputStream in = new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(
                java.util.Base64.getUrlDecoder().decode(s.substring(CODE.length()))))) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > 60_000) return false; // a full layout is about 12 KB
            }
            JsonObject root = GSON.fromJson(new String(out.toByteArray(), StandardCharsets.UTF_8), JsonObject.class);
            JsonObject before = toJson();
            try {
                apply(root);
                save();
            } catch (RuntimeException e) {
                apply(before);
                return false;
            }
            Presets.undo = before;
            Presets.undoOwn = false;
            return true;
        } catch (IOException | RuntimeException | StackOverflowError e) { // the last one: thousands of nested brackets
            return false;
        }
    }
}
