package gg.viento.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * One module-specific setting (shown in the module's settings screen, saved in config under "opts").
 * Labels: lang key "viento-hud.opt.<key>"; choice values: "viento-hud.opt.<key>.<value>".
 * Version independent: the same file is used by the 1.21.4 and the 26.x mod.
 */
public abstract class Opt {
    public final String key;

    protected Opt(String key) {
        this.key = key;
    }

    public String labelKey() {
        return "viento-hud.opt." + key;
    }

    /** Lang key of the current value text, or null when the value is shown as a number. */
    public abstract String valueKey();

    /** Value text for number options. */
    public String valueText() {
        return "";
    }

    public abstract JsonElement write();

    public abstract void read(JsonElement e);

    /** On / off. */
    public static final class Bool extends Opt {
        public boolean v;

        public Bool(String key, boolean def) {
            super(key);
            v = def;
        }

        public void toggle() {
            v = !v;
        }

        @Override public String valueKey() { return v ? "viento-hud.on" : "viento-hud.off"; }
        @Override public JsonElement write() { return new JsonPrimitive(v); }
        @Override public void read(JsonElement e) { v = e.getAsBoolean(); }
    }

    /** One of a few named values (cycled with a click). */
    public static final class Choice extends Opt {
        public final String[] values;
        public int i;

        public Choice(String key, int def, String... values) {
            super(key);
            this.values = values;
            i = def;
        }

        public String get() {
            return values[i];
        }

        public boolean is(String value) {
            return values[i].equals(value);
        }

        public void next() {
            i = (i + 1) % values.length;
        }

        @Override public String valueKey() { return "viento-hud.opt." + key + "." + values[i]; }
        @Override public JsonElement write() { return new JsonPrimitive(values[i]); }

        @Override
        public void read(JsonElement e) {
            String s = e.getAsString();
            for (int k = 0; k < values.length; k++) {
                if (values[k].equals(s)) i = k;
            }
        }
    }

    /** A number with - / + buttons. */
    public static final class Num extends Opt {
        public final float min;
        public final float max;
        public final float step;
        public final String format;
        public float v;

        public Num(String key, float def, float min, float max, float step, String format) {
            super(key);
            this.v = def;
            this.min = min;
            this.max = max;
            this.step = step;
            this.format = format;
        }

        public void add(int dir) {
            v = Math.max(min, Math.min(max, Math.round((v + dir * step) / step) * step));
        }

        public int asInt() {
            return Math.round(v);
        }

        @Override public String valueKey() { return null; }
        @Override public String valueText() { return String.format(java.util.Locale.ROOT, format, v); }
        @Override public JsonElement write() { return new JsonPrimitive(v); }
        @Override public void read(JsonElement e) { v = Math.max(min, Math.min(max, e.getAsFloat())); }
    }
}
