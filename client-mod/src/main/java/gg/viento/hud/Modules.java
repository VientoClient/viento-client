package gg.viento.hud;

import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Loader;
import gg.viento.hud.compat.Mc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * All built-in modules. Every one is cheap (plain text/item drawing, no world scans).
 * Light mode keeps the gameplay essentials; modules marked normal() are extra
 * statistics/visual panels that are only available in Normal mode.
 */
public final class Modules {
    /** Set from the client (config/viento-hud-launcher.json). */
    public static boolean lightMode;

    /** Servers whose rules forbid some modules (Hypixel: no reach display, no auto-sprint). */
    private static final String[] STRICT_SERVERS = {"hypixel.net", "hypixel.io"};
    public static boolean onStrictServer;

    /** Called every tick. */
    static void updateServer(Minecraft mc) {
        ServerData s = mc.getCurrentServer();
        onStrictServer = s != null && s.ip != null && strict(s.ip);
        Servers.tick(s != null && mc.player != null && mc.getSingleplayerServer() == null && !Mc.realm(mc, s) ? s.ip : null);
    }

    static boolean strict(String address) {
        String a = address.trim().toLowerCase(Locale.ROOT);
        int port = a.indexOf(':');
        if (port >= 0) a = a.substring(0, port);
        while (a.endsWith(".")) a = a.substring(0, a.length() - 1);
        for (String host : STRICT_SERVERS) {
            if (a.equals(host) || a.endsWith("." + host)) return true;
        }
        return false;
    }

    public static final List<HudModule> ALL = new ArrayList<>();
    /** PrtScn / Win+Shift+S: no pause menu while the snipping overlay has focus. */
    public static final Toggle SNIP_FIX = on(new Toggle("snipfix"));
    /** F2: ask in chat (copy to clipboard / save) instead of saving silently. */
    public static final Toggle F2_SHOT = on(new Toggle("f2shot"));

    public static final Zoom ZOOM = new Zoom();
    public static final Fullbright FULLBRIGHT = new Fullbright();
    public static final Toggle HIDE_BOSSBAR = new Toggle("hidebossbar");
    public static final Toggle HIDE_SCOREBOARD = new Toggle("hidescoreboard");
    /** The game's own effect icons at the top right (our list shows the same with the time). */
    public static final Toggle HIDE_EFFECTS = new Toggle("hideeffects");
    public static final Crosshair CROSSHAIR = (Crosshair) new Crosshair().normal();
    public static final ChatTime CHAT_TIME = (ChatTime) new ChatTime().normal();
    public static final Combo COMBO = new Combo();
    public static final Reach REACH = new Reach();
    public static final ToggleSneak TOGGLE_SNEAK = new ToggleSneak();
    public static final ToggleSprint TOGGLE_SPRINT = new ToggleSprint();
    public static final Toggle NO_HURTCAM = new Toggle("nohurtcam");

    static {
        // ---- Light + Normal
        ALL.add(new Fps());
        ALL.add(new Cps());
        ALL.add(new Coords());
        ALL.add(new Direction());
        ALL.add(new Armor());
        ALL.add(new Effects());
        ALL.add(new Ping());
        ALL.add(new Memory());
        ALL.add(new ServerAddress());
        ALL.add(ZOOM);
        ALL.add(TOGGLE_SPRINT.restricted());
        ALL.add(FULLBRIGHT);
        ALL.add(HIDE_BOSSBAR);
        ALL.add(HIDE_SCOREBOARD);
        ALL.add(HIDE_EFFECTS);
        // ---- Normal only
        ALL.add(new Keystrokes().normal());
        ALL.add(COMBO.normal());
        ALL.add(REACH.normal().restricted());
        ALL.add(new Speed().normal());
        ALL.add(new Clock("clock", 120, 52).zone(""));
        ALL.add(new Clock("clock2", 120, 168).zone("Europe/Amsterdam"));
        ALL.add(new DayCounter().normal());
        ALL.add(new ItemCounter().normal());
        ALL.add(new LightLevel().normal());
        ALL.add(new Saturation().normal());
        ALL.add(new SessionTime().normal());
        ALL.add(new PackDisplay().normal());
        ALL.add(CROSSHAIR);
        ALL.add(CHAT_TIME);
        // ---- HUD 0.2
        ALL.add(new Health());
        ALL.add(new Biome());
        ALL.add(new Cooldowns());
        ALL.add(TOGGLE_SNEAK);
        ALL.add(NO_HURTCAM);
        ALL.add(new Stopwatch().normal());
        ALL.add(new CountdownTimer());
        ALL.add(SNIP_FIX);
        ALL.add(F2_SHOT);
        ALL.add(new TntTimer().normal());
        ALL.add(new YawPitch().normal());
        ALL.add(new EntityCount().normal());
    }

    private static Toggle on(Toggle t) {
        t.enabled = true;
        return t;
    }

    private Modules() {
    }

    public static HudModule byId(String id) {
        for (HudModule m : ALL) {
            if (m.id.equals(id)) return m;
        }
        throw new IllegalArgumentException(id);
    }

    /** Text in the player's language. */
    private static String t(String key, Object... args) {
        return Mc.str("viento-hud.txt." + key, args);
    }

    private static String fmt(String f, Object... args) {
        return String.format(Locale.ROOT, f, args);
    }

    /** options.txt gets the player's own values, not the ones modules set while the game runs. */
    public static void savingOptions(Options o, boolean before) {
        FULLBRIGHT.saving(o, before);
        TOGGLE_SNEAK.saving(o, before);
        ZOOM.saving(o, before);
    }

    // ------------------------------------------------------------------ HUD (light)

    static final class Fps extends HudModule {
        final Opt.Bool label = bool("label", true);
        final Opt.Bool colorize = bool("colorize", false);
        Fps() { super("fps", "hud", true, 4, 4); }
        protected void render(Gfx g, Minecraft mc) {
            int f = Mc.fps(mc);
            box(g, mc.font, f + (label.v ? " FPS" : ""), colorize.v ? grade(f, 60, 30, false) : textColor());
        }
    }

    static final class Cps extends HudModule {
        final Opt.Choice show = choice("cps", 0, "both", "left", "right");
        final Opt.Bool label = bool("label", true);
        final Opt.Bool hideZero = bool("hidezero", false);
        Cps() { super("cps", "pvp", false, 4, 20); }
        protected void render(Gfx g, Minecraft mc) {
            int l = show.is("right") ? 0 : Clicks.left();
            int r = show.is("left") ? 0 : Clicks.right();
            if (hideZero.v && l + r == 0 && !preview) { nothing(); return; }
            String v = show.is("left") ? String.valueOf(l) : show.is("right") ? String.valueOf(r) : l + " | " + r;
            box(g, mc.font, v + (label.v ? " CPS" : ""));
        }
    }

    static final class Coords extends HudModule {
        final Opt.Choice layout = choice("layout", 0, "line", "stack");
        final Opt.Bool axes = bool("axes", false);
        final Opt.Bool decimals = bool("decimals", false);
        final Opt.Bool biome = bool("biome", true);
        final Opt.Bool facing = bool("facing", false);
        final Opt.Bool nether = bool("nether", false);
        Coords() { super("coords", "hud", true, 4, 36); }
        private String n(double v) {
            return decimals.v ? fmt("%.1f", v) : String.valueOf((int) Math.floor(v));
        }
        protected void render(Gfx g, Minecraft mc) {
            Player p = mc.player;
            String b = biome.v ? Biome.name(mc, true) : "";
            String f = facing.v ? Direction.name(p) : "";
            String other = "";
            if (nether.v) {
                boolean inNether = mc.level.dimension() == Level.NETHER;
                if (inNether || mc.level.dimension() == Level.OVERWORLD) {
                    double k = inNether ? 8 : 0.125;
                    other = t(inNether ? "overworld" : "nether") + " " + (int) Math.floor(p.getX() * k) + " " + (int) Math.floor(p.getZ() * k);
                }
            }
            if (layout.is("stack")) {
                List<String> rows = new ArrayList<>();
                rows.add("X " + n(p.getX()));
                rows.add("Y " + n(p.getY()));
                rows.add("Z " + n(p.getZ()) + (f.isEmpty() ? "" : "  " + f));
                if (!b.isEmpty()) rows.add(b);
                if (!other.isEmpty()) rows.add(other);
                lines(g, mc.font, rows);
            } else {
                String s = axes.v ? "X " + n(p.getX()) + "  Y " + n(p.getY()) + "  Z " + n(p.getZ()) : n(p.getX()) + " " + n(p.getY()) + " " + n(p.getZ());
                if (!f.isEmpty()) s += "  " + f;
                if (!b.isEmpty()) s += "  " + b;
                if (!other.isEmpty()) s += "  (" + other + ")";
                box(g, mc.font, s);
            }
        }
    }

    static final class Direction extends HudModule {
        final Opt.Bool degrees = bool("degrees", true);
        final Opt.Bool axis = bool("axis", false);
        Direction() { super("direction", "hud", false, 4, 52); }
        /** N, NE, E... in the player's language (dir.0 = south, clockwise). */
        static String name(Player p) {
            return t("dir." + Math.floorMod(Math.round(Mth.wrapDegrees(Mc.yaw(p)) / 45f), 8));
        }
        protected void render(Gfx g, Minecraft mc) {
            String s = name(mc.player);
            if (axis.v) {
                net.minecraft.core.Direction d = mc.player.getDirection();
                s += " " + d.getAxis().getName().toUpperCase(Locale.ROOT)
                        + (d.getAxisDirection() == net.minecraft.core.Direction.AxisDirection.POSITIVE ? "+" : "-");
            }
            if (degrees.v) s += "  " + Math.round(Mth.wrapDegrees(Mc.yaw(mc.player))) + "\u00b0";
            box(g, mc.font, s);
        }
    }

    static final class Ping extends HudModule {
        final Opt.Bool colorize = bool("colorize", true);
        final Opt.Bool hideSingle = bool("hidesingle", false);
        Ping() { super("ping", "hud", false, 4, 68); }
        protected void render(Gfx g, Minecraft mc) {
            if (mc.getConnection() == null || hideSingle.v && mc.hasSingleplayerServer() && !preview) { nothing(); return; }
            PlayerInfo e = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            int ms = e == null ? 0 : e.getLatency();
            box(g, mc.font, ms + " ms", colorize.v ? grade(ms, 80, 160, true) : textColor());
        }
    }

    static final class Memory extends HudModule {
        final Opt.Choice format = choice("memformat", 2, "percent", "mb", "both");
        final Opt.Bool colorize = bool("colorize", false);
        Memory() { super("memory", "hud", false, 4, 84); }
        protected void render(Gfx g, Minecraft mc) {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
            long max = rt.maxMemory() / 1048576L;
            long pct = used * 100 / Math.max(1, max);
            String s = format.is("percent") ? "RAM " + pct + "%" : format.is("mb") ? fmt("RAM %d/%d MB", used, max)
                    : fmt("RAM %d%% (%d/%d MB)", pct, used, max);
            box(g, mc.font, s, colorize.v ? grade(pct, 70, 85, true) : textColor());
        }
    }

    static final class ServerAddress extends HudModule {
        final Opt.Bool hideSingle = bool("hidesingle", false);
        final Opt.Bool name = bool("servername", false);
        ServerAddress() { super("server", "hud", false, 4, 100); }
        protected void render(Gfx g, Minecraft mc) {
            ServerData s = mc.getCurrentServer();
            if (s == null && hideSingle.v && !preview) { nothing(); return; }
            box(g, mc.font, s == null ? t("single") : name.v && s.name != null && !s.name.isEmpty() ? s.name : s.ip);
        }
    }

    static final class Armor extends HudModule {
        private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
        };
        final Opt.Choice layout = choice("layout2", 0, "vertical", "horizontal");
        final Opt.Choice dura = choice("dura", 0, "number", "percent", "none");
        final Opt.Bool held = bool("held", true);
        final Opt.Bool offhand = bool("offhand", false);
        final Opt.Bool warn = bool("warn", true);
        Armor() { super("armor", "pvp", true, 4, 120); }
        @Override public boolean textBox() { return false; }
        protected void render(Gfx g, Minecraft mc) {
            List<Cell> out = new ArrayList<>();
            for (EquipmentSlot s : SLOTS) {
                if (s == EquipmentSlot.MAINHAND && !held.v || s == EquipmentSlot.OFFHAND && !offhand.v) continue;
                ItemStack st = mc.player.getItemBySlot(s);
                if (!st.isEmpty()) out.add(cell(st));
            }
            if (out.isEmpty() && preview) {
                for (Item i : new Item[] {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}) out.add(cell(new ItemStack(i)));
            }
            cells(g, mc.font, out, layout.is("horizontal"));
        }
        private Cell cell(ItemStack st) {
            String s = "";
            int color = textColor();
            if (st.isDamageableItem() && st.getMaxDamage() > 0) {
                int left = st.getMaxDamage() - st.getDamageValue();
                float frac = (float) left / st.getMaxDamage();
                s = dura.is("percent") ? Math.round(frac * 100) + "%" : dura.is("number") ? String.valueOf(left) : "";
                if (warn.v) color = frac < 0.2f ? WARN : frac < 0.5f ? 0xFFF5B546 : color;
            } else if (st.getCount() > 1) {
                s = "x" + st.getCount();
            }
            return new Cell(st, s, color);
        }
    }

    static final class Effects extends HudModule {
        private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        final Opt.Bool icon = bool("efficon", true);
        final Opt.Bool names = bool("effname", true);
        final Opt.Bool level = bool("level", true);
        final Opt.Bool warn = bool("effwarn", true);
        final Opt.Bool hideInfinite = bool("hideinfinite", false);
        Effects() { super("effects", "hud", true, 4, 220); }
        @Override public boolean textBox() { return false; }
        private String text(String name, int amplifier, String time) {
            String lv = level.v && amplifier > 0 ? amplifier < ROMAN.length ? ROMAN[amplifier] : String.valueOf(amplifier + 1) : "";
            // Without picture and name nobody could tell the effects apart.
            String s = names.v || !icon.v ? name + (lv.isEmpty() ? "" : " " + lv) : lv;
            return s.isEmpty() ? time : s + "  " + time;
        }
        protected void render(Gfx g, Minecraft mc) {
            List<Cell> out = new ArrayList<>();
            List<MobEffectInstance> all = new ArrayList<>(mc.player.getActiveEffects());
            all.sort((a, b) -> Integer.compare(Mc.infinite(b) ? Integer.MAX_VALUE : b.getDuration(), Mc.infinite(a) ? Integer.MAX_VALUE : a.getDuration()));
            for (MobEffectInstance e : all) {
                boolean infinite = Mc.infinite(e);
                if (hideInfinite.v && infinite) continue;
                int secs = e.getDuration() / 20;
                boolean blink = !infinite && warn.v && secs < 10 && (System.currentTimeMillis() / 300) % 2 == 0;
                String s = text(Mc.effectName(e), e.getAmplifier(), infinite ? "\u221e" : Timers.clock(secs));
                out.add(new Cell(Mc.effectId(e), s, blink ? WARN : textColor()));
            }
            if (out.isEmpty() && preview) {
                out.add(new Cell("minecraft:speed", text(t("sample.speed"), 1, "1:30"), textColor()));
                out.add(new Cell("minecraft:strength", text(t("sample.strength"), 0, "0:45"), textColor()));
            }
            if (icon.v) {
                cells(g, mc.font, out, false);
            } else if (out.isEmpty()) {
                nothing();
            } else {
                rows(g, mc.font, out);
            }
        }
        /** Text only, one line per effect. */
        private void rows(Gfx g, Font f, List<Cell> all) {
            w = 0;
            for (Cell c : all) w = Math.max(w, f.width(c.text) + 8);
            h = all.size() * 11 + 4;
            backdrop(g, x, y, w, h);
            for (int i = 0; i < all.size(); i++) {
                Cell c = all.get(i);
                int tx = anchorX == 2 ? x + w - 4 - f.width(c.text) : x + 4;
                g.text(f, c.text, tx, y + 3 + i * 11, chroma ? textColor() : c.color, shadow);
            }
        }
    }

    // ------------------------------------------------------------------ HUD (normal only)

    static final class Keystrokes extends HudModule {
        final Opt.Bool mouse = bool("mouse", true);
        final Opt.Bool cps = bool("keycps", true);
        final Opt.Bool space = bool("space", true);
        final Opt.Bool realKeys = bool("realkeys", false);
        final Opt.Bool fade = bool("keyfade", true);
        /** How strongly each key is lit (1 = pressed), eased while it goes out. */
        private final float[] lit = new float[7];
        private long last;
        Keystrokes() { super("keystrokes", "pvp", false, 4, 300); }
        @Override public boolean textBox() { return false; }

        private void key(Gfx g, Font f, int i, String label, int kx, int ky, int kw, boolean down, float dt) {
            lit[i] = down ? 1f : fade.v ? Math.max(0f, lit[i] - dt * 6f) : 0f;
            int c = textColor();
            if (background) g.panel(kx, ky, kw, 18, bg());
            if (lit[i] > 0f) g.panel(kx, ky, kw, 18, Gfx.alpha(c, (int) (0xC0 * lit[i])));
            if (border) g.outline(kx, ky, kw, 18, Gfx.alpha(c, 0xB0));
            int tc = lit[i] > 0.5f ? 0xFF04202A : c;
            if (label == null) g.fill(kx + kw / 2 - 10, ky + 8, kx + kw / 2 + 10, ky + 10, tc);
            else g.text(f, label, kx + (kw - f.width(label)) / 2, ky + 5, tc, shadow && lit[i] <= 0.5f);
        }

        private String name(KeyMapping k, String def) {
            if (!realKeys.v) return def;
            String s = k.getTranslatedKeyMessage().getString();
            return s.length() > 3 ? s.substring(0, 3) : s;
        }

        protected void render(Gfx g, Minecraft mc) {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - last) / 1e9f);
            last = now;
            Font f = mc.font;
            Options o = mc.options;
            key(g, f, 0, name(o.keyUp, "W"), x + 20, y, 18, o.keyUp.isDown(), dt);
            key(g, f, 1, name(o.keyLeft, "A"), x, y + 20, 18, o.keyLeft.isDown(), dt);
            key(g, f, 2, name(o.keyDown, "S"), x + 20, y + 20, 18, o.keyDown.isDown(), dt);
            key(g, f, 3, name(o.keyRight, "D"), x + 40, y + 20, 18, o.keyRight.isDown(), dt);
            int yy = y + 40;
            if (mouse.v) {
                key(g, f, 4, cps.v && Clicks.left() > 0 ? String.valueOf(Clicks.left()) : "LMB", x, yy, 28, o.keyAttack.isDown(), dt);
                key(g, f, 5, cps.v && Clicks.right() > 0 ? String.valueOf(Clicks.right()) : "RMB", x + 30, yy, 28, o.keyUse.isDown(), dt);
                yy += 20;
            }
            if (space.v) {
                key(g, f, 6, null, x, yy, 58, o.keyJump.isDown(), dt);
                yy += 20;
            }
            w = 58;
            h = yy - y - 2;
        }
    }

    /** Hits in a row without taking damage. */
    public static final class Combo extends HudModule {
        private int combo;
        private long lastHit;
        private int lastHurt;
        final Opt.Bool hideZero = bool("hidezero", false);
        final Opt.Num reset = num("reset", 3, 1, 10, 1, "%.0f s");
        Combo() { super("combo", "pvp", false, 120, 4); }
        void onHit() {
            combo++;
            lastHit = System.currentTimeMillis();
        }
        @Override
        public void tick(Minecraft mc) {
            if (mc.player == null) { combo = 0; return; }
            int hurt = mc.player.hurtTime;
            if (hurt > lastHurt) combo = 0; // got hit
            lastHurt = hurt;
            if (System.currentTimeMillis() - lastHit > reset.v * 1000) combo = 0;
        }
        protected void render(Gfx g, Minecraft mc) {
            if (hideZero.v && combo == 0 && !preview) { nothing(); return; }
            box(g, mc.font, t("combo", combo));
        }
    }

    /** Distance to the entity you last hit (eye to hitbox). */
    public static final class Reach extends HudModule {
        private double last = -1;
        private long at;
        final Opt.Num decimals = num("decimals", 2, 1, 3, 1, "%.0f");
        final Opt.Num keep = num("keep", 3, 1, 10, 1, "%.0f s");
        final Opt.Bool hideNone = bool("hideempty", false);
        Reach() { super("reach", "pvp", false, 120, 20); }
        void onHit(Player p, Entity target) {
            Vec3 eye = Mc.eye(p);
            AABB b = target.getBoundingBox();
            double dx = Math.max(Math.max(b.minX - eye.x, 0), eye.x - b.maxX);
            double dy = Math.max(Math.max(b.minY - eye.y, 0), eye.y - b.maxY);
            double dz = Math.max(Math.max(b.minZ - eye.z, 0), eye.z - b.maxZ);
            last = Math.sqrt(dx * dx + dy * dy + dz * dz);
            at = System.currentTimeMillis();
        }
        protected void render(Gfx g, Minecraft mc) {
            boolean fresh = last >= 0 && System.currentTimeMillis() - at < keep.v * 1000;
            if (!fresh && hideNone.v && !preview) { nothing(); return; }
            box(g, mc.font, fresh ? fmt("%." + decimals.asInt() + "f m", last) : "-- m");
        }
    }

    static final class Speed extends HudModule {
        private Vec3 from;
        private double speed;
        final Opt.Choice unit = choice("unit", 0, "bps", "kmh");
        final Opt.Bool vertical = bool("vertical", false);
        Speed() { super("speed", "hud", false, 120, 36); }

        @Override
        public void tick(Minecraft mc) {
            if (mc.player == null) { from = null; speed = 0; return; }
            Vec3 now = mc.player.position();
            if (from != null) {
                double dx = now.x - from.x;
                double dz = now.z - from.z;
                double dy = vertical.v ? now.y - from.y : 0;
                double v = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0;
                speed = v > 400 ? 0 : speed * 0.6 + v * 0.4; // faster than that is a teleport
            }
            from = now;
        }

        protected void render(Gfx g, Minecraft mc) {
            box(g, mc.font, unit.is("kmh") ? fmt("%.1f km/h", speed * 3.6) : fmt("%.2f m/s", speed));
        }
    }

    /** Real-time clock; zone "" = this PC, otherwise e.g. Europe/Amsterdam. */
    static final class Clock extends HudModule {
        final Opt.Bool h24 = bool("h24", true);
        final Opt.Bool seconds = bool("seconds", false);
        final Opt.Bool date = bool("date", false);
        final Opt.Bool city = bool("city", true);
        Clock(String id, int x, int y) { super(id, "hud", false, x, y); }
        protected void render(Gfx g, Minecraft mc) {
            box(g, mc.font, Zones.time(zone, h24.v, seconds.v, city.v) + (date.v ? "  " + Zones.date(zone) : ""));
        }
    }

    static final class DayCounter extends HudModule {
        final Opt.Bool time = bool("gametime", true);
        DayCounter() { super("day", "hud", false, 120, 68); }
        protected void render(Gfx g, Minecraft mc) {
            long now = Mc.dayTime(mc.level);
            long tod = (now + 6000) % 24000;
            box(g, mc.font, t("day", now / 24000 + 1) + (time.v ? fmt("  %02d:%02d", tod / 1000, (tod % 1000) * 60 / 1000) : ""));
        }
    }

    static final class ItemCounter extends HudModule {
        final Opt.Bool arrows = bool("arrows", true);
        final Opt.Bool totems = bool("totems", true);
        final Opt.Bool gapples = bool("gapples", true);
        final Opt.Bool pearls = bool("pearls", true);
        final Opt.Bool blocks = bool("blocks", false);
        final Opt.Bool heldTotal = bool("heldtotal", false);
        final Opt.Choice layout = choice("layout2", 1, "vertical", "horizontal");
        final Opt.Bool showZero = bool("showzero", false);
        ItemCounter() { super("items", "pvp", false, 120, 84); }
        @Override public boolean textBox() { return false; }

        private void add(List<Cell> out, ItemStack icon, int count) {
            if (count > 0 || showZero.v) out.add(new Cell(icon, String.valueOf(count), textColor()));
        }

        protected void render(Gfx g, Minecraft mc) {
            Inventory inv = Mc.inventory(mc.player);
            List<Cell> out = new ArrayList<>();
            if (arrows.v) add(out, new ItemStack(Items.ARROW), inv.countItem(Items.ARROW) + inv.countItem(Items.SPECTRAL_ARROW) + inv.countItem(Items.TIPPED_ARROW));
            if (totems.v) add(out, new ItemStack(Items.TOTEM_OF_UNDYING), inv.countItem(Items.TOTEM_OF_UNDYING));
            if (gapples.v) add(out, new ItemStack(Items.GOLDEN_APPLE), inv.countItem(Items.GOLDEN_APPLE) + inv.countItem(Items.ENCHANTED_GOLDEN_APPLE));
            if (pearls.v) add(out, new ItemStack(Items.ENDER_PEARL), inv.countItem(Items.ENDER_PEARL));
            if (blocks.v) {
                int b = 0;
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack st = inv.getItem(i);
                    if (st.getItem() instanceof BlockItem) b += st.getCount();
                }
                add(out, new ItemStack(Items.COBBLESTONE), b);
            }
            ItemStack hand = mc.player.getMainHandItem();
            if (heldTotal.v && !hand.isEmpty() && hand.getMaxStackSize() > 1) add(out, hand, inv.countItem(hand.getItem()));
            if (out.isEmpty() && preview) {
                out.add(new Cell(new ItemStack(Items.ARROW), "64", textColor()));
                out.add(new Cell(new ItemStack(Items.ENDER_PEARL), "16", textColor()));
            }
            cells(g, mc.font, out, layout.is("horizontal"));
        }
    }

    static final class LightLevel extends HudModule {
        final Opt.Bool sky_ = bool("sky", true);
        final Opt.Bool warn = bool("spawnwarn", true);
        LightLevel() { super("light", "hud", false, 120, 104); }
        protected void render(Gfx g, Minecraft mc) {
            BlockPos pos = mc.player.blockPosition();
            int block = mc.level.getBrightness(LightLayer.BLOCK, pos);
            int sky = mc.level.getBrightness(LightLayer.SKY, pos);
            box(g, mc.font, sky_.v ? t("lightsky", block, sky) : t("light", block), warn.v && block <= Mc.SPAWN_LIGHT ? WARN : textColor());
        }
    }

    static final class Saturation extends HudModule {
        final Opt.Bool food = bool("food", true);
        Saturation() { super("saturation", "hud", false, 120, 120); }
        protected void render(Gfx g, Minecraft mc) {
            FoodData f = mc.player.getFoodData();
            String sat = fmt("%.1f", f.getSaturationLevel());
            box(g, mc.font, food.v ? t("foodsat", f.getFoodLevel(), sat) : t("sat", sat));
        }
    }

    static final class SessionTime extends HudModule {
        private long start;
        SessionTime() { super("session", "hud", false, 120, 136); }
        @Override
        public void tick(Minecraft mc) {
            if (mc.level == null) start = 0;
            else if (start == 0) start = System.currentTimeMillis();
        }
        protected void render(Gfx g, Minecraft mc) {
            long s = start == 0 ? 0 : (System.currentTimeMillis() - start) / 1000;
            box(g, mc.font, fmt("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
        }
    }

    static final class PackDisplay extends HudModule {
        final Opt.Choice show = choice("packs", 1, "top", "all");
        final Opt.Bool hideDefault = bool("hidedefault", false);
        PackDisplay() { super("packs", "hud", false, 120, 152); }
        protected void render(Gfx g, Minecraft mc) {
            List<String> names = mc.getResourcePackRepository().getSelectedPacks().stream()
                    .filter(p -> chosen(p.getId()))
                    .map(p -> p.getTitle().getString())
                    .collect(Collectors.toList());
            if (names.isEmpty() && hideDefault.v && !preview) { nothing(); return; }
            java.util.Collections.reverse(names); // the first one is the one on top
            if (show.is("top") && names.size() > 1) names = names.subList(0, 1);
            if (names.size() > 4) names = names.subList(0, 4);
            List<String> rows = new ArrayList<>();
            for (String n : names) rows.add(mc.font.width(n) <= 150 ? n : mc.font.plainSubstrByWidth(n, 144) + "...");
            if (rows.isEmpty()) rows.add(t("defaultpack"));
            lines(g, mc.font, rows);
        }

        /** The player's and the server's packs; mods add theirs under the mod id. */
        private static boolean chosen(String id) {
            return id.startsWith("file/") || id.startsWith("server") || id.equals("programmer_art") || id.equals("high_contrast");
        }
    }

    // ------------------------------------------------------------------ HUD 0.2

    static final class Stopwatch extends HudModule {
        final Opt.Bool tenths = bool("tenths", true);
        Stopwatch() { super("stopwatch", "hud", false, 220, 4); }
        @Override
        public void tick(Minecraft mc) {
            if (mc.player != null) Timers.autoStartStopwatch();
        }
        protected void render(Gfx g, Minecraft mc) {
            long ms = Timers.stopwatchMs();
            String s = ms >= 3600_000 ? fmt("%d:%02d:%02d", ms / 3600_000, (ms / 60000) % 60, (ms / 1000) % 60)
                    : fmt("%02d:%02d", ms / 60000, (ms / 1000) % 60);
            if (tenths.v) s += "." + (ms / 100) % 10;
            box(g, mc.font, s, Timers.stopwatchRunning() ? textColor() : MUTED);
        }
    }

    /** Countdown: /viento timer 5m (or the timer key), rings with a bell when it reaches zero. */
    static final class CountdownTimer extends HudModule {
        final Opt.Bool label = bool("label", true);
        final Opt.Bool flash = bool("flash", true);
        final Opt.Bool hideIdle = bool("hideidle", false);
        CountdownTimer() { super("timer", "hud", false, 220, 116); }
        protected void render(Gfx g, Minecraft mc) {
            String pre = label.v ? t("timer") + " " : "";
            if (Timers.ringing()) {
                box(g, mc.font, pre + "00:00", flash.v && (System.currentTimeMillis() / 400) % 2 == 0 ? WARN : textColor());
                return;
            }
            boolean idle = !Timers.timerRunning() && !Timers.timerPaused();
            if (idle && hideIdle.v && !preview) { nothing(); return; }
            box(g, mc.font, pre + Timers.format(Timers.timerLeftMs()), Timers.timerRunning() ? textColor() : MUTED);
        }
    }

    static final class TntTimer extends HudModule {
        private int fuse = -1;
        final Opt.Num radius = num("radius", 16, 4, 32, 4, "%.0f");
        final Opt.Bool hideNone = bool("hidenone", false);
        TntTimer() { super("tnt", "pvp", false, 220, 20); }
        @Override
        public void tick(Minecraft mc) {
            fuse = -1;
            if (mc.level == null || mc.player == null) return;
            for (PrimedTnt e : mc.level.getEntitiesOfClass(PrimedTnt.class, mc.player.getBoundingBox().inflate(radius.v), e -> true)) {
                int f = Mc.fuse(e);
                if (fuse < 0 || f < fuse) fuse = f;
            }
        }
        protected void render(Gfx g, Minecraft mc) {
            if (fuse < 0 && hideNone.v && !preview) { nothing(); return; }
            box(g, mc.font, fuse < 0 ? "TNT --" : fmt("TNT %.1fs", fuse / 20f), fuse >= 0 && fuse < 20 ? WARN : textColor());
        }
    }

    static final class Health extends HudModule {
        final Opt.Choice format = choice("hpformat", 0, "hp", "hearts", "percent");
        final Opt.Bool absorption = bool("absorption", true);
        final Opt.Bool colorize = bool("colorize", true);
        Health() { super("health", "pvp", false, 220, 36); }
        protected void render(Gfx g, Minecraft mc) {
            float base = mc.player.getHealth();
            float extra = absorption.v ? mc.player.getAbsorptionAmount() : 0;
            float max = Math.max(1, mc.player.getMaxHealth());
            String s;
            if (format.is("hearts")) s = fmt("%.1f \u2764", (base + extra) / 2f);
            else if (format.is("percent")) s = Math.round(base / max * 100) + "%" + (extra > 0 ? " +" + Math.round(extra / max * 100) + "%" : "");
            else s = fmt("%.1f / %.0f", base, max) + (extra > 0 ? fmt(" +%.0f", extra) : "");
            box(g, mc.font, s, colorize.v ? grade(base / max, 0.6, 0.3, false) : textColor());
        }
    }

    static final class YawPitch extends HudModule {
        final Opt.Num decimals = num("decimals", 1, 0, 3, 1, "%.0f");
        YawPitch() { super("yawpitch", "hud", false, 220, 52); }
        protected void render(Gfx g, Minecraft mc) {
            String f = "%." + decimals.asInt() + "f";
            box(g, mc.font, fmt("Yaw " + f + "  Pitch " + f, Mth.wrapDegrees(Mc.yaw(mc.player)), Mc.pitch(mc.player)));
        }
    }

    static final class EntityCount extends HudModule {
        EntityCount() { super("entities", "hud", false, 220, 68); }
        protected void render(Gfx g, Minecraft mc) {
            box(g, mc.font, t("entities", mc.level.getEntityCount()));
        }
    }

    static final class Biome extends HudModule {
        final Opt.Bool caps = bool("caps", true);
        Biome() { super("biome", "hud", false, 220, 84); }

        /** The game's own translated name; "dark_forest" becomes "Dark Forest" when a mod has none. */
        static String name(Minecraft mc, boolean caps) {
            String id = Mc.biome(mc.level, mc.player.blockPosition());
            if (id.isEmpty()) return "";
            String key = "biome." + id.replace(':', '.').replace('/', '.');
            String s = Mc.str(key);
            if (s.equals(key)) s = id.substring(id.indexOf(':') + 1).replace('_', ' ');
            if (!caps) return s.toLowerCase(Locale.getDefault());
            StringBuilder sb = new StringBuilder();
            for (String word : s.split(" ")) {
                if (!word.isEmpty()) sb.append(sb.length() > 0 ? " " : "").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
            return sb.toString();
        }

        protected void render(Gfx g, Minecraft mc) {
            box(g, mc.font, name(mc, caps.v));
        }
    }

    /** Remaining cooldown of items in the hotbar and the other hand (ender pearl, chorus fruit, shield...). */
    static final class Cooldowns extends HudModule {
        final Opt.Choice layout = choice("layout2", 0, "vertical", "horizontal");
        final Opt.Choice unit = choice("cdunit", 0, "seconds", "percent");
        /** Part left at the last tick, and the length of the whole cooldown in ticks (0 = not known yet). */
        private final Map<Item, float[]> seen = new HashMap<>();
        Cooldowns() { super("cooldowns", "pvp", false, 220, 100); }
        @Override public boolean textBox() { return false; }

        private static List<ItemStack> stacks(Player p) {
            List<ItemStack> out = new ArrayList<>();
            Set<Item> had = new HashSet<>();
            Inventory inv = Mc.inventory(p);
            for (int i = 0; i <= 9; i++) {
                ItemStack st = i == 9 ? p.getOffhandItem() : inv.getItem(i);
                if (!st.isEmpty() && had.add(st.getItem())) out.add(st);
            }
            return out;
        }

        /** The game only tells the part that is left; how fast it shrinks gives the length. */
        @Override
        public void tick(Minecraft mc) {
            if (mc.player == null) { seen.clear(); return; }
            ItemCooldowns cd = mc.player.getCooldowns();
            for (ItemStack st : stacks(mc.player)) {
                float p = Mc.cooldown(cd, st);
                float[] s = seen.get(st.getItem());
                if (p <= 0f) seen.remove(st.getItem());
                else if (s == null || p > s[0]) seen.put(st.getItem(), new float[] {p, 0f});
                else if (p < s[0]) seen.put(st.getItem(), new float[] {p, 1f / (s[0] - p)});
            }
        }

        protected void render(Gfx g, Minecraft mc) {
            ItemCooldowns cd = mc.player.getCooldowns();
            List<Cell> out = new ArrayList<>();
            for (ItemStack st : stacks(mc.player)) {
                float p = Mc.cooldown(cd, st);
                if (p <= 0f) continue;
                float[] s = seen.get(st.getItem());
                boolean secs = unit.is("seconds") && s != null && s[1] > 0f;
                out.add(new Cell(st, secs ? fmt("%.1f s", p * s[1] / 20f) : Math.round(p * 100) + "%", textColor()));
            }
            if (out.isEmpty() && preview) out.add(new Cell(new ItemStack(Items.ENDER_PEARL), unit.is("seconds") ? "0.8 s" : "80%", textColor()));
            cells(g, mc.font, out, layout.is("horizontal"));
        }
    }

    // ------------------------------------------------------------------ helpers (mostly without a box)

    /** Uses the game's own "Sneak: Toggle" option, restored when turned off. */
    public static final class ToggleSneak extends HudModule {
        private Boolean saved;
        final Opt.Bool show = bool("status", false);
        ToggleSneak() { super("togglesneak", "util", false, 4, 264); }
        @Override public boolean hasHud() { return show.v; }
        void sync(Minecraft mc) {
            if (active()) {
                if (saved == null) saved = Mc.toggleSneak(mc.options);
                Mc.toggleSneak(mc.options, true);
            } else if (saved != null) {
                Mc.toggleSneak(mc.options, saved);
                if (!saved) mc.options.keyShift.setDown(false); // or a latched key would keep the player sneaking
                saved = null;
            }
        }
        void saving(Options o, boolean before) {
            if (saved != null) Mc.toggleSneak(o, before ? saved : true);
        }
        protected void render(Gfx g, Minecraft mc) {
            if (!mc.options.keyShift.isDown() && !preview) { nothing(); return; }
            box(g, mc.font, t("sneaking"));
        }
    }

    /** Simple on/off feature used by a mixin (hide boss bar / scoreboard...). */
    public static final class Toggle extends HudModule {
        Toggle(String id) { super(id, "util", false, 0, 0); }
        @Override public boolean hasHud() { return false; }
        protected void render(Gfx g, Minecraft mc) { }
    }

    /**
     * Hold (or tap) the zoom key to zoom in. Smooth transition, mouse wheel changes the zoom,
     * slower mouse while zoomed, optional cinematic camera (OptiFine style).
     * Field of view in GameRendererMixin / CameraMixin, wheel and mouse speed in MouseMixin.
     */
    public static final class Zoom extends HudModule {
        /** A zoom mod of the player's own is installed: ours stays off so the C key does one thing. */
        public static final boolean OTHER_ZOOM = Stream.of("ok_zoomer", "okzoomer", "zoomify", "logical_zoom", "wi_zoom", "zoomer_boomer", "simple_zoom")
                .anyMatch(Loader::isModLoaded);

        public boolean held;
        private boolean wasDown;
        public final Opt.Choice mode = choice("zoommode", 0, "hold", "toggle");
        public final Opt.Num level = num("zoomlevel", 4, 1.5f, 10, 0.5f, "%.1fx");
        public final Opt.Bool smooth = bool("smooth", true);
        public final Opt.Bool scroll = bool("scroll", true);
        public final Opt.Bool keepScroll = bool("keepscroll", false);
        public final Opt.Bool slowMouse = bool("slowmouse", true);
        public final Opt.Bool cinematic = bool("cinematic", false);
        private float wheel = 1f;
        private float cur = 1f;
        private long last;
        private Boolean savedSmooth;
        Zoom() { super("zoom", "util", true, 0, 0); }
        @Override public boolean hasHud() { return false; }
        protected void render(Gfx g, Minecraft mc) { }

        /** Called every tick with the key state. */
        void update(Minecraft mc, boolean down) {
            if (OTHER_ZOOM) down = false; // the player's own zoom mod (Ok Zoomer, Zoomify...) wins
            boolean zoom = down;
            if (mode.is("toggle")) zoom = active() && mc.player != null && (down && !wasDown ? !held : held);
            wasDown = down;
            if (held && !zoom && !keepScroll.v) wheel = 1f;
            held = zoom;
            if (!active() || mc.player == null) cur = 1f; // no frames ease it back in the menus
            if (cinematic.v && zoom) {
                if (savedSmooth == null) savedSmooth = mc.options.smoothCamera;
                mc.options.smoothCamera = true;
            } else if (savedSmooth != null) {
                mc.options.smoothCamera = savedSmooth;
                savedSmooth = null;
            }
        }

        void saving(Options o, boolean before) {
            if (savedSmooth != null) o.smoothCamera = before ? savedSmooth : true;
        }

        /** Mouse wheel while zooming: true = used (the hotbar does not scroll). */
        public boolean onWheel(double amount) {
            if (OTHER_ZOOM || !held || !scroll.v || amount == 0) return false;
            wheel *= amount > 0 ? 1.25f : 0.8f;
            float total = level.v * wheel;
            if (total < 1.1f) wheel = 1.1f / level.v;
            if (total > 50f) wheel = 50f / level.v;
            return true;
        }

        /** Current zoom divisor (1 = none), eased per frame. */
        public float factor() {
            long now = System.nanoTime();
            float dt = last == 0 ? 0.016f : Math.min(0.1f, (now - last) / 1e9f);
            last = now;
            float target = held ? level.v * wheel : 1f;
            if (!smooth.v) cur = target;
            else cur += (target - cur) * Math.min(1f, dt * 14f);
            if (Math.abs(cur - target) < 0.001f) cur = target;
            return cur;
        }

        /** Mouse speed multiplier while zoomed. */
        public double mouseScale() {
            return slowMouse.v && cur > 1.001f ? 1.0 / cur : 1.0;
        }
    }

    /** Custom crosshair (drawn with the HUD; GuiMixin hides the game's one). */
    public static final class Crosshair extends HudModule {
        public static final int[] CROSS_COLORS = {0xFF3EC5E8, 0xFFFFFFFF, 0xFF3DDC97, 0xFFFF4D4D, 0xFFF5D547, 0xFFFF6BD5, 0xFFB57CFF, 0xFF000000};
        public final Opt.Choice style = choice("xstyle", 0, "plus", "dot", "x", "square");
        public final Opt.Choice ccolor = choice("xcolor", 0, "cyan", "white", "green", "red", "yellow", "pink", "purple", "black");
        public final Opt.Num size = num("xsize", 4, 1, 12, 1, "%.0f");
        public final Opt.Num gap = num("xgap", 2, 0, 8, 1, "%.0f");
        public final Opt.Num thick = num("xthick", 1, 1, 4, 1, "%.0f");
        public final Opt.Bool dot = bool("xdot", true);
        public final Opt.Bool outline = bool("xoutline", false);
        Crosshair() { super("crosshair", "pvp", false, 0, 0); }
        @Override public boolean hasHud() { return false; }
        protected void render(Gfx g, Minecraft mc) { }

        private static void rect(Gfx ctx, int x1, int y1, int x2, int y2, int c, boolean outline) {
            if (outline) ctx.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xC0000000);
            ctx.fill(x1, y1, x2, y2, c);
        }

        /** Spectators and the F3 screen keep the game's own crosshair. */
        public boolean replacesVanilla() {
            Minecraft mc = Minecraft.getInstance();
            return mc.player != null && !mc.player.isSpectator() && !Mc.hudHidden(mc);
        }

        /** Draws it in the middle of the screen (first person only, like the game's one). */
        void drawInGame(Gfx g, Minecraft mc) {
            if (mc.options.getCameraType().isFirstPerson() && replacesVanilla()) draw(g, g.width() / 2, g.height() / 2);
        }

        /** Also used by the preview in the settings. */
        public void draw(Gfx ctx, int cx, int cy) {
            int c = CROSS_COLORS[ccolor.i];
            int s = size.asInt();
            int g = gap.asInt();
            int t = thick.asInt();
            int h = t / 2;
            boolean o = outline.v;
            if (style.is("plus")) {
                rect(ctx, cx - g - s, cy - h, cx - g, cy - h + t, c, o);
                rect(ctx, cx + g + 1, cy - h, cx + g + 1 + s, cy - h + t, c, o);
                rect(ctx, cx - h, cy - g - s, cx - h + t, cy - g, c, o);
                rect(ctx, cx - h, cy + g + 1, cx - h + t, cy + g + 1 + s, c, o);
            } else if (style.is("x")) {
                for (int i = g; i < g + s; i++) {
                    rect(ctx, cx + i + 1, cy + i + 1, cx + i + 1 + t, cy + i + 1 + t, c, o);
                    rect(ctx, cx - i - t, cy + i + 1, cx - i, cy + i + 1 + t, c, o);
                    rect(ctx, cx + i + 1, cy - i - t, cx + i + 1 + t, cy - i, c, o);
                    rect(ctx, cx - i - t, cy - i - t, cx - i, cy - i, c, o);
                }
            } else if (style.is("square")) {
                int r = g + s;
                rect(ctx, cx - r, cy - r, cx + r + 1, cy - r + t, c, o);
                rect(ctx, cx - r, cy + r + 1 - t, cx + r + 1, cy + r + 1, c, o);
                rect(ctx, cx - r, cy - r, cx - r + t, cy + r + 1, c, o);
                rect(ctx, cx + r + 1 - t, cy - r, cx + r + 1, cy + r + 1, c, o);
            }
            if (dot.v || style.is("dot")) {
                int d = Math.max(1, style.is("dot") ? Math.max(t, s / 2) : t);
                rect(ctx, cx - d / 2, cy - d / 2, cx - d / 2 + d, cy - d / 2 + d, c, o);
            }
        }
    }

    /** Chat timestamps (ChatHudMixin). */
    public static final class ChatTime extends HudModule {
        public final Opt.Bool h24 = bool("h24", true);
        public final Opt.Bool seconds = bool("seconds", false);
        ChatTime() { super("chattime", "util", false, 0, 0); }
        @Override public boolean hasHud() { return false; }
        protected void render(Gfx g, Minecraft mc) { }
        public String stamp() {
            return Zones.time("", h24.v, seconds.v, false);
        }
    }

    /** Holds the game's own sprint key, so the game's rules for sprinting stay in force. */
    public static final class ToggleSprint extends HudModule {
        private boolean holding;
        final Opt.Bool show = bool("status", false);
        ToggleSprint() { super("togglesprint", "pvp", false, 4, 248); }
        @Override public boolean hasHud() { return show.v; }
        void sync(Minecraft mc) {
            KeyMapping key = mc.options.keySprint;
            if (active() && mc.player != null && Mc.screen(mc) == null) {
                if (!key.isDown()) key.setDown(true);
                holding = true;
            } else if (holding) {
                holding = false;
                key.setDown(false);
                if (key.isDown()) key.setDown(true); // "Sprint: Toggle" in the options switches on every press
            }
        }
        protected void render(Gfx g, Minecraft mc) {
            box(g, mc.font, t(mc.player.isSprinting() ? "sprinting" : "sprintready"), mc.player.isSprinting() ? textColor() : MUTED);
        }
    }

    /** Maximum brightness via the gamma option (restored when turned off). */
    public static final class Fullbright extends HudModule {
        private static final double MAX = 15.0;
        private Double saved;
        Fullbright() { super("fullbright", "util", false, 0, 0); }
        @Override public boolean hasHud() { return false; }

        /** Called every tick, also while disabled, so the old value comes back. */
        void sync(Minecraft mc) {
            if (active()) {
                if (saved == null) saved = Mc.gamma(mc.options);
                if (Mc.gamma(mc.options) < MAX) Mc.gamma(mc.options, MAX);
            } else if (saved != null) {
                Mc.gamma(mc.options, saved);
                saved = null;
            }
        }

        void saving(Options o, boolean before) {
            if (saved != null) Mc.gamma(o, before ? saved : MAX);
        }

        protected void render(Gfx g, Minecraft mc) { }
    }
}
