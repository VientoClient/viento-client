package gg.viento.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * An own HUD layout per server. While one is active the modules hold the server's layout and
 * the general HUD waits in "base". Stored under "_servers" in viento-hud.json.
 */
public final class Servers {
    private static final int MAX = 50;

    /** Server we are on, null = single player, Realms or the menus. */
    private static String current;
    /** The general HUD while a server layout is active, otherwise null. */
    private static JsonObject base;
    /** Oldest first. */
    private static final LinkedHashMap<String, JsonObject> layouts = new LinkedHashMap<>();
    private static String lastAddress;

    private Servers() {
    }

    /** One name for the ways of writing an address, null = not a server. */
    static String key(String address) {
        if (address == null) return null;
        String a = address.trim().toLowerCase(Locale.ROOT);
        if (a.length() > 255) return null;
        if (a.endsWith(":25565")) a = a.substring(0, a.length() - 6);
        while (a.endsWith(".")) a = a.substring(0, a.length() - 1);
        return a.isEmpty() ? null : a;
    }

    /** Called every tick, only does something when the address changes. */
    static void tick(String address) {
        if (address == null ? lastAddress == null : address.equals(lastAddress)) return;
        lastAddress = address;
        join(address);
    }

    /** Leaves the server we are on and takes the layout of the new one. */
    static void join(String address) {
        String next = key(address);
        if (next == null ? current == null : next.equals(current)) return;
        if (base != null) {
            // Stores the live HUD in the entry and the general one at the root.
            Config.save();
            Config.applyModules(base);
            base = null;
        }
        current = next;
        JsonObject own = next == null ? null : layouts.get(next);
        if (own != null) {
            base = Config.modules();
            Config.applyModules(own);
        }
        Presets.undo = null;
        Presets.undoOwn = false;
    }

    public static boolean available() {
        return current != null;
    }

    /** This server has its own layout. */
    public static boolean own() {
        return base != null;
    }

    public static void turnOn() {
        if (current == null || base != null) return;
        base = Config.modules();
        layouts.put(current, Config.modules());
        trim();
        Presets.undo = null;
        Presets.undoOwn = false;
        Config.save();
    }

    /** Re-enables the current server's own layout without touching Presets.undo. */
    static boolean restoreOwn() {
        if (current == null || base != null) return false;
        base = Config.modules();
        layouts.put(current, Config.modules());
        trim();
        return true;
    }

    public static void turnOff() {
        if (base == null) return;
        Presets.undo = Config.modules();
        Presets.undoOwn = true;
        layouts.remove(current);
        Config.applyModules(base);
        base = null;
        Config.save();
    }

    private static void trim() {
        Iterator<String> it = layouts.keySet().iterator();
        while (layouts.size() > MAX && it.hasNext()) {
            if (!it.next().equals(current)) it.remove();
        }
    }

    /** The general HUD while a server layout is active, null otherwise. */
    static JsonObject general() {
        if (base == null) return null;
        JsonObject copy = new JsonObject();
        for (Map.Entry<String, JsonElement> e : base.entrySet()) copy.add(e.getKey(), e.getValue());
        return copy;
    }

    /** "_servers" of the file, null when there are none. */
    static JsonObject write() {
        if (base != null) layouts.put(current, Config.modules());
        if (layouts.isEmpty()) return null;
        JsonObject all = new JsonObject();
        for (Map.Entry<String, JsonObject> e : layouts.entrySet()) all.add(e.getKey(), e.getValue());
        return all;
    }

    /** Reads "_servers"; anything of the wrong type is left out. */
    static void read(JsonElement all) {
        layouts.clear();
        if (all == null || !all.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> e : all.getAsJsonObject().entrySet()) {
            String k = key(e.getKey());
            if (k == null || !e.getValue().isJsonObject()) continue;
            JsonObject layout = new JsonObject();
            for (Map.Entry<String, JsonElement> m : e.getValue().getAsJsonObject().entrySet()) {
                if (!m.getKey().startsWith("_") && m.getValue().isJsonObject()) layout.add(m.getKey(), m.getValue());
            }
            layouts.put(k, layout);
        }
        trim();
    }

    /** Self-test: forgets everything. */
    static void clear() {
        layouts.clear();
        current = null;
        base = null;
        lastAddress = null;
        Presets.undo = null;
        Presets.undoOwn = false;
    }
}
