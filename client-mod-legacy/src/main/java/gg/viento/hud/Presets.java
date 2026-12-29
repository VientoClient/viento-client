package gg.viento.hud;

import com.google.gson.JsonObject;
import gg.viento.hud.compat.Mc;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ready-made layouts: which modules are on and where they are. Styles and options stay as they are. */
public final class Presets {
    /** Settings before the last preset, reset or share code (until the game closes), null = nothing to undo. */
    public static JsonObject undo;
    /** True when undo switches the current server's own layout back on or off. */
    static boolean undoOwn;

    public static final String[] IDS = {"clean", "pvp", "survival", "full"};

    private Presets() {
    }

    /** Modules that are drawn, in order: left column from the top, then right column from the top. */
    private static List<List<String>> columns(String preset) {
        switch (preset) {
            case "pvp":
                return Arrays.asList(Arrays.asList("fps", "cps", "ping", "combo", "keystrokes"), Arrays.asList("effects", "armor", "items"));
            case "survival":
                return Arrays.asList(Arrays.asList("fps", "coords", "direction", "day", "light"), Arrays.asList("effects", "armor"));
            case "full":
                return Arrays.asList(
                        Arrays.asList("fps", "cps", "ping", "coords", "direction", "speed", "day", "clock", "keystrokes"),
                        Arrays.asList("effects", "armor", "items", "cooldowns", "saturation"));
            default:
                return Arrays.asList(Arrays.asList("fps", "coords"), Arrays.asList("effects"));
        }
    }

    public static void apply(String preset) {
        undo = Config.toJson();
        undoOwn = false;
        List<List<String>> columns = columns(preset);
        Set<String> used = new HashSet<>();
        for (int c = 0; c < 2; c++) {
            int y = 4;
            for (String id : columns.get(c)) {
                HudModule m = Modules.find(id);
                if (m == null) continue; // not in this game version
                used.add(id);
                m.enabled = true;
                m.unanchored = false;
                m.anchorX = c == 0 ? 0 : 2;
                m.anchorY = 0;
                m.offX = 4;
                m.offY = y;
                y += Math.round(height(id) * m.scale) + 3;
            }
        }
        for (HudModule m : Modules.ALL) {
            // Helpers without a box (zoom, F2...) are not part of a layout.
            if (m.hasHud() && !used.contains(m.id)) m.enabled = false;
        }
        // These layouts have our effect list at the top right, where 1.12 draws its own icons over it.
        if (Mc.HAS_EFFECT_ICONS) Modules.HIDE_EFFECTS.enabled = true;
        Config.save();
    }

    /** Usual height of the module's box, so that nothing overlaps when it fills up later. */
    private static int height(String id) {
        switch (id) {
            case "armor": return 92;
            case "effects": return 56;
            case "keystrokes": return 78;
            case "items": return 20;
            case "cooldowns": return 38;
            default: return 15;
        }
    }

    public static void resetPlaces() {
        undo = Config.toJson();
        undoOwn = false;
        for (HudModule m : Modules.ALL) m.resetPlace();
        Config.save();
    }

    public static void undo() {
        if (undo == null) return;
        if (undoOwn) {
            if (Servers.own()) {
                Servers.turnOff();
                return;
            }
            if (!Servers.restoreOwn()) return;
            JsonObject now = Config.modules();
            Config.applyModules(undo);
            undo = now;
            Config.save();
            return;
        }
        JsonObject now = Config.toJson();
        Config.apply(undo);
        undo = now;
        Config.save();
    }
}
