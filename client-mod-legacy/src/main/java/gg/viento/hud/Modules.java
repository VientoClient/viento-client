package gg.viento.hud;

import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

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
    static void updateServer() {
        ServerData s = Mc.mc().getCurrentServerData();
        // These games keep the last server's data after leaving it.
        String ip = s != null && Mc.inWorld() && !Mc.mc().isSingleplayer() ? s.serverIP : null;
        onStrictServer = ip != null && strict(ip);
        Servers.tick(ip);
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
    /** The effect icons the game draws at the top right from 1.9 on (our list shows the same with the time). */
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
        if (Mc.HAS_EFFECT_ICONS) ALL.add(HIDE_EFFECTS);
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
        if (Mc.HAS_COOLDOWNS) ALL.add(new Cooldowns());
        ALL.add(TOGGLE_SNEAK);
        ALL.add(NO_HURTCAM);
        ALL.add(new Stopwatch().normal());
        ALL.add(new CountdownTimer());
        ALL.add(SNIP_FIX);
        if (Mc.HAS_SCREENSHOT_EVENT) ALL.add(F2_SHOT);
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
        HudModule m = find(id);
        if (m == null) throw new IllegalArgumentException(id);
        return m;
    }

    /** Null when this game version does not have the module. */
    static HudModule find(String id) {
        for (HudModule m : ALL) {
            if (m.id.equals(id)) return m;
        }
        return null;
    }

    /** -180..180 */
    static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }

    private static Item item(String name) {
        return Item.getByNameOrId("minecraft:" + name); // null when this version does not have it
    }

    private static int count(IInventoryView inv, Item... items) {
        int n = 0;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.get(i);
            if (Mc.isEmpty(st)) continue;
            for (Item it : items) {
                if (it != null && st.getItem() == it) n += Mc.count(st);
            }
        }
        return n;
    }

    private interface IInventoryView {
        int size();
        ItemStack get(int i);
    }

    private static IInventoryView view(final InventoryPlayer inv) {
        return new IInventoryView() {
            public int size() { return inv.getSizeInventory(); }
            public ItemStack get(int i) { return inv.getStackInSlot(i); }
        };
    }

    /** True while the key or mouse button of a binding is physically held. */
    static boolean held(int code) {
        if (code < 0) return Mouse.isButtonDown(code + 100);
        return code > 0 && Keyboard.isKeyDown(code);
    }

    /** Text in the player's language. */
    private static String t(String key, Object... args) {
        return Mc.str("viento-hud.txt." + key, args);
    }

    private static String fmt(String f, Object... args) {
        return String.format(Locale.ROOT, f, args);
    }

    // ------------------------------------------------------------------ HUD (light)

    static final class Fps extends HudModule {
        final Opt.Bool label = bool("label", true);
        final Opt.Bool colorize = bool("colorize", false);
        Fps() { super("fps", "hud", true, 4, 4); }
        protected void render(Gfx g) {
            int f = Mc.fps();
            box(g, f + (label.v ? " FPS" : ""), colorize.v ? grade(f, 60, 30, false) : textColor());
        }
    }

    static final class Cps extends HudModule {
        final Opt.Choice show = choice("cps", 0, "both", "left", "right");
        final Opt.Bool label = bool("label", true);
        final Opt.Bool hideZero = bool("hidezero", false);
        Cps() { super("cps", "pvp", false, 4, 20); }
        protected void render(Gfx g) {
            int l = show.is("right") ? 0 : Clicks.left();
            int r = show.is("left") ? 0 : Clicks.right();
            if (hideZero.v && l + r == 0 && !preview) { nothing(); return; }
            String v = show.is("left") ? String.valueOf(l) : show.is("right") ? String.valueOf(r) : l + " | " + r;
            box(g, v + (label.v ? " CPS" : ""));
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
        protected void render(Gfx g) {
            EntityPlayerSP p = Mc.player();
            String b = biome.v ? Biome.name(true) : "";
            String f = facing.v ? Direction.name(p) : "";
            String other = "";
            if (nether.v) {
                boolean inNether = p.dimension == -1;
                if (inNether || p.dimension == 0) {
                    double k = inNether ? 8 : 0.125;
                    other = t(inNether ? "overworld" : "nether") + " " + (int) Math.floor(p.posX * k) + " " + (int) Math.floor(p.posZ * k);
                }
            }
            if (layout.is("stack")) {
                List<String> rows = new ArrayList<>();
                rows.add("X " + n(p.posX));
                rows.add("Y " + n(p.posY));
                rows.add("Z " + n(p.posZ) + (f.isEmpty() ? "" : "  " + f));
                if (!b.isEmpty()) rows.add(b);
                if (!other.isEmpty()) rows.add(other);
                lines(g, rows);
            } else {
                String s = axes.v ? "X " + n(p.posX) + "  Y " + n(p.posY) + "  Z " + n(p.posZ) : n(p.posX) + " " + n(p.posY) + " " + n(p.posZ);
                if (!f.isEmpty()) s += "  " + f;
                if (!b.isEmpty()) s += "  " + b;
                if (!other.isEmpty()) s += "  (" + other + ")";
                box(g, s);
            }
        }
    }

    static final class Direction extends HudModule {
        final Opt.Bool degrees = bool("degrees", true);
        final Opt.Bool axis = bool("axis", false);
        Direction() { super("direction", "hud", false, 4, 52); }
        /** N, NE, E... in the player's language (dir.0 = south, clockwise). */
        static String name(EntityPlayer p) {
            return t("dir." + Math.floorMod(Math.round(wrap(p.rotationYaw) / 45f), 8));
        }
        protected void render(Gfx g) {
            EntityPlayerSP p = Mc.player();
            String s = name(p);
            if (axis.v) {
                // 0 = south (Z+), 1 = west (X-), 2 = north (Z-), 3 = east (X+)
                s += " " + new String[] {"Z+", "X-", "Z-", "X+"}[Math.floorMod(Math.round(wrap(p.rotationYaw) / 90f), 4)];
            }
            if (degrees.v) s += "  " + Math.round(wrap(Mc.player().rotationYaw)) + "\u00b0";
            box(g, s);
        }
    }

    static final class Ping extends HudModule {
        final Opt.Bool colorize = bool("colorize", true);
        final Opt.Bool hideSingle = bool("hidesingle", false);
        Ping() { super("ping", "hud", false, 4, 68); }
        protected void render(Gfx g) {
            if (Mc.connection() == null || hideSingle.v && Mc.mc().isSingleplayer() && !preview) { nothing(); return; }
            NetworkPlayerInfo e = Mc.connection().getPlayerInfo(Mc.player().getUniqueID());
            int ms = e == null ? 0 : e.getResponseTime();
            box(g, ms + " ms", colorize.v ? grade(ms, 80, 160, true) : textColor());
        }
    }

    static final class Memory extends HudModule {
        final Opt.Choice format = choice("memformat", 2, "percent", "mb", "both");
        final Opt.Bool colorize = bool("colorize", false);
        Memory() { super("memory", "hud", false, 4, 84); }
        protected void render(Gfx g) {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
            long max = rt.maxMemory() / 1048576L;
            long pct = used * 100 / Math.max(1, max);
            String s = format.is("percent") ? "RAM " + pct + "%" : format.is("mb") ? fmt("RAM %d/%d MB", used, max)
                    : fmt("RAM %d%% (%d/%d MB)", pct, used, max);
            box(g, s, colorize.v ? grade(pct, 70, 85, true) : textColor());
        }
    }

    static final class ServerAddress extends HudModule {
        final Opt.Bool hideSingle = bool("hidesingle", false);
        final Opt.Bool name = bool("servername", false);
        ServerAddress() { super("server", "hud", false, 4, 100); }
        protected void render(Gfx g) {
            ServerData s = Mc.mc().getCurrentServerData();
            if (s == null && hideSingle.v && !preview) { nothing(); return; }
            box(g, s == null ? t("single") : name.v && s.serverName != null && !s.serverName.isEmpty() ? s.serverName : s.serverIP);
        }
    }

    static final class Armor extends HudModule {
        final Opt.Choice layout = choice("layout2", 0, "vertical", "horizontal");
        final Opt.Choice dura = choice("dura", 0, "number", "percent", "none");
        final Opt.Bool held = bool("held", true);
        final Opt.Bool offhand = Mc.HAS_OFFHAND ? bool("offhand", false) : null;
        final Opt.Bool warn = bool("warn", true);
        Armor() { super("armor", "pvp", true, 4, 120); }
        @Override public boolean textBox() { return false; }
        protected void render(Gfx g) {
            List<Cell> out = new ArrayList<>();
            EntityPlayerSP p = Mc.player();
            for (int slot = 3; slot >= 0; slot--) add(out, Mc.armor(slot));
            if (held.v) add(out, Mc.held(p));
            if (offhand != null && offhand.v) add(out, Mc.offhand(p));
            if (out.isEmpty() && preview) {
                for (String n : new String[] {"diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots"}) out.add(cell(new ItemStack(item(n))));
            }
            cells(g, out, layout.is("horizontal"));
        }
        private void add(List<Cell> out, ItemStack st) {
            if (!Mc.isEmpty(st)) out.add(cell(st));
        }
        private Cell cell(ItemStack st) {
            String s = "";
            int color = textColor();
            if (st.isItemStackDamageable() && st.getMaxDamage() > 0) {
                int left = st.getMaxDamage() - st.getItemDamage();
                float frac = (float) left / st.getMaxDamage();
                s = dura.is("percent") ? Math.round(frac * 100) + "%" : dura.is("number") ? String.valueOf(left) : "";
                if (warn.v) color = frac < 0.2f ? WARN : frac < 0.5f ? 0xFFF5B546 : color;
            } else if (Mc.count(st) > 1) {
                s = "x" + Mc.count(st);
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
        protected void render(Gfx g) {
            List<Cell> out = new ArrayList<>();
            List<PotionEffect> all = new ArrayList<>(Mc.player().getActivePotionEffects());
            all.sort((a, b) -> Integer.compare(Mc.infinite(b) ? Integer.MAX_VALUE : b.getDuration(), Mc.infinite(a) ? Integer.MAX_VALUE : a.getDuration()));
            for (PotionEffect e : all) {
                boolean infinite = Mc.infinite(e);
                if (hideInfinite.v && infinite) continue;
                int secs = e.getDuration() / 20;
                boolean blink = !infinite && warn.v && secs < 10 && (System.currentTimeMillis() / 300) % 2 == 0;
                String s = text(Mc.str(e.getEffectName()), e.getAmplifier(), infinite ? "\u221e" : Timers.clock(secs));
                out.add(new Cell(Mc.effectIcon(e), s, blink ? WARN : textColor()));
            }
            if (out.isEmpty() && preview) {
                out.add(new Cell(Mc.sampleIcon("speed"), text(t("sample.speed"), 1, "1:30"), textColor()));
                out.add(new Cell(Mc.sampleIcon("strength"), text(t("sample.strength"), 0, "0:45"), textColor()));
            }
            if (icon.v) {
                cells(g, out, false);
            } else if (out.isEmpty()) {
                nothing();
            } else {
                rows(g, out);
            }
        }
        /** Text only, one line per effect. */
        private void rows(Gfx g, List<Cell> all) {
            w = 0;
            for (Cell c : all) w = Math.max(w, g.width(c.text) + 8);
            h = all.size() * 11 + 4;
            backdrop(g, x, y, w, h);
            for (int i = 0; i < all.size(); i++) {
                Cell c = all.get(i);
                int tx = anchorX == 2 ? x + w - 4 - g.width(c.text) : x + 4;
                g.text(c.text, tx, y + 3 + i * 11, chroma ? textColor() : c.color, shadow);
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

        private void key(Gfx g, int i, String label, int kx, int ky, int kw, boolean down, float dt) {
            lit[i] = down ? 1f : fade.v ? Math.max(0f, lit[i] - dt * 6f) : 0f;
            int c = textColor();
            if (background) g.panel(kx, ky, kw, 18, bg());
            if (lit[i] > 0f) g.panel(kx, ky, kw, 18, Gfx.alpha(c, (int) (0xC0 * lit[i])));
            if (border) g.outline(kx, ky, kw, 18, Gfx.alpha(c, 0xB0));
            int tc = lit[i] > 0.5f ? 0xFF04202A : c;
            if (label == null) g.fill(kx + kw / 2 - 10, ky + 8, kx + kw / 2 + 10, ky + 10, tc);
            else g.text(label, kx + (kw - g.width(label)) / 2, ky + 5, tc, shadow && lit[i] <= 0.5f);
        }

        private String name(KeyBinding k, String def) {
            if (!realKeys.v) return def;
            String s = net.minecraft.client.settings.GameSettings.getKeyDisplayString(k.getKeyCode());
            return s.length() > 3 ? s.substring(0, 3) : s;
        }

        protected void render(Gfx g) {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - last) / 1e9f);
            last = now;
            net.minecraft.client.settings.GameSettings o = Mc.settings();
            key(g, 0, name(o.keyBindForward, "W"), x + 20, y, 18, o.keyBindForward.isKeyDown(), dt);
            key(g, 1, name(o.keyBindLeft, "A"), x, y + 20, 18, o.keyBindLeft.isKeyDown(), dt);
            key(g, 2, name(o.keyBindBack, "S"), x + 20, y + 20, 18, o.keyBindBack.isKeyDown(), dt);
            key(g, 3, name(o.keyBindRight, "D"), x + 40, y + 20, 18, o.keyBindRight.isKeyDown(), dt);
            int yy = y + 40;
            if (mouse.v) {
                key(g, 4, cps.v && Clicks.left() > 0 ? String.valueOf(Clicks.left()) : "LMB", x, yy, 28, o.keyBindAttack.isKeyDown(), dt);
                key(g, 5, cps.v && Clicks.right() > 0 ? String.valueOf(Clicks.right()) : "RMB", x + 30, yy, 28, o.keyBindUseItem.isKeyDown(), dt);
                yy += 20;
            }
            if (space.v) {
                key(g, 6, null, x, yy, 58, o.keyBindJump.isKeyDown(), dt);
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
        int count() { return combo; }
        void onHit() {
            combo++;
            lastHit = System.currentTimeMillis();
        }
        @Override
        public void tick() {
            if (Mc.player() == null) { combo = 0; return; }
            int hurt = Mc.player().hurtTime;
            if (hurt > lastHurt) combo = 0; // got hit
            lastHurt = hurt;
            if (System.currentTimeMillis() - lastHit > reset.v * 1000) combo = 0;
        }
        protected void render(Gfx g) {
            if (hideZero.v && combo == 0 && !preview) { nothing(); return; }
            box(g, t("combo", combo));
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
        double last() { return last; }
        void onHit(EntityPlayer p, Entity target) {
            last = Mc.reach(p, target);
            at = System.currentTimeMillis();
        }
        protected void render(Gfx g) {
            boolean fresh = last >= 0 && System.currentTimeMillis() - at < keep.v * 1000;
            if (!fresh && hideNone.v && !preview) { nothing(); return; }
            box(g, fresh ? fmt("%." + decimals.asInt() + "f m", last) : "-- m");
        }
    }

    static final class Speed extends HudModule {
        private boolean has;
        private double fx, fy, fz;
        private double speed;
        final Opt.Choice unit = choice("unit", 0, "bps", "kmh");
        final Opt.Bool vertical = bool("vertical", false);
        Speed() { super("speed", "hud", false, 120, 36); }

        @Override
        public void tick() {
            EntityPlayerSP p = Mc.player();
            if (p == null) { has = false; speed = 0; return; }
            if (has) {
                double dx = p.posX - fx;
                double dz = p.posZ - fz;
                double dy = vertical.v ? p.posY - fy : 0;
                double v = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0;
                speed = v > 400 ? 0 : speed * 0.6 + v * 0.4; // faster than that is a teleport
            }
            has = true;
            fx = p.posX;
            fy = p.posY;
            fz = p.posZ;
        }

        protected void render(Gfx g) {
            box(g, unit.is("kmh") ? fmt("%.1f km/h", speed * 3.6) : fmt("%.2f m/s", speed));
        }
    }

    /** Real-time clock; zone "" = this PC, otherwise e.g. Europe/Amsterdam. */
    static final class Clock extends HudModule {
        final Opt.Bool h24 = bool("h24", true);
        final Opt.Bool seconds = bool("seconds", false);
        final Opt.Bool date = bool("date", false);
        final Opt.Bool city = bool("city", true);
        Clock(String id, int x, int y) { super(id, "hud", false, x, y); }
        protected void render(Gfx g) {
            box(g, Zones.time(zone, h24.v, seconds.v, city.v) + (date.v ? "  " + Zones.date(zone) : ""));
        }
    }

    static final class DayCounter extends HudModule {
        final Opt.Bool time = bool("gametime", true);
        DayCounter() { super("day", "hud", false, 120, 68); }
        protected void render(Gfx g) {
            if (!Mc.inWorld()) { nothing(); return; }
            long now = Mc.world().getWorldTime();
            long tod = (now + 6000) % 24000;
            box(g, t("day", now / 24000 + 1) + (time.v ? fmt("  %02d:%02d", tod / 1000, (tod % 1000) * 60 / 1000) : ""));
        }
    }

    static final class ItemCounter extends HudModule {
        final Opt.Bool arrows = bool("arrows", true);
        final Opt.Bool totems = Mc.HAS_OFFHAND ? bool("totems", true) : null; // no totems before 1.11
        final Opt.Bool gapples = bool("gapples", true);
        final Opt.Bool pearls = bool("pearls", true);
        final Opt.Bool blocks = bool("blocks", false);
        final Opt.Bool heldTotal = bool("heldtotal", false);
        final Opt.Choice layout = choice("layout2", 1, "vertical", "horizontal");
        final Opt.Bool showZero = bool("showzero", false);
        ItemCounter() { super("items", "pvp", false, 120, 84); }
        @Override public boolean textBox() { return false; }

        private boolean looked;
        private Item arrow, spectral, tipped, totem, apple, pearl, cobble;
        private ItemStack arrowIcon, totemIcon, appleIcon, pearlIcon, cobbleIcon;

        private static ItemStack icon(Item it) {
            return it == null ? null : new ItemStack(it);
        }

        private void look() {
            if (looked) return;
            looked = true;
            arrow = item("arrow");
            spectral = item("spectral_arrow");
            tipped = item("tipped_arrow");
            totem = item("totem_of_undying");
            apple = item("golden_apple");
            pearl = item("ender_pearl");
            cobble = item("cobblestone");
            arrowIcon = icon(arrow);
            totemIcon = icon(totem);
            appleIcon = icon(apple);
            pearlIcon = icon(pearl);
            cobbleIcon = icon(cobble);
        }

        private void add(List<Cell> out, ItemStack icon, int count) {
            if (icon != null && (count > 0 || showZero.v)) out.add(new Cell(icon, String.valueOf(count), textColor()));
        }

        protected void render(Gfx g) {
            look();
            EntityPlayerSP p = Mc.player();
            IInventoryView inv = view(p.inventory);
            List<Cell> out = new ArrayList<>();
            if (arrows.v) add(out, arrowIcon, count(inv, arrow, spectral, tipped));
            if (totems != null && totems.v) add(out, totemIcon, count(inv, totem));
            if (gapples.v) add(out, appleIcon, count(inv, apple));
            if (pearls.v) add(out, pearlIcon, count(inv, pearl));
            if (blocks.v) {
                int b = 0;
                for (int i = 0; i < inv.size(); i++) {
                    ItemStack st = inv.get(i);
                    if (!Mc.isEmpty(st) && st.getItem() instanceof ItemBlock) b += Mc.count(st);
                }
                add(out, cobbleIcon, b);
            }
            ItemStack hand = Mc.held(p);
            if (heldTotal.v && !Mc.isEmpty(hand) && hand.getMaxStackSize() > 1) add(out, hand, count(inv, hand.getItem()));
            if (out.isEmpty() && preview) {
                if (arrowIcon != null) out.add(new Cell(arrowIcon, "64", textColor()));
                if (pearlIcon != null) out.add(new Cell(pearlIcon, "16", textColor()));
            }
            cells(g, out, layout.is("horizontal"));
        }
    }

    static final class LightLevel extends HudModule {
        final Opt.Bool sky_ = bool("sky", true);
        final Opt.Bool warn = bool("spawnwarn", true);
        LightLevel() { super("light", "hud", false, 120, 104); }
        protected void render(Gfx g) {
            int block = Mc.light(false);
            int sky = Mc.light(true);
            box(g, sky_.v ? t("lightsky", block, sky) : t("light", block), warn.v && block <= 7 ? WARN : textColor());
        }
    }

    static final class Saturation extends HudModule {
        final Opt.Bool food = bool("food", true);
        Saturation() { super("saturation", "hud", false, 120, 120); }
        protected void render(Gfx g) {
            net.minecraft.util.FoodStats f = Mc.player().getFoodStats();
            String sat = fmt("%.1f", f.getSaturationLevel());
            box(g, food.v ? t("foodsat", f.getFoodLevel(), sat) : t("sat", sat));
        }
    }

    static final class SessionTime extends HudModule {
        private long start;
        SessionTime() { super("session", "hud", false, 120, 136); }
        @Override
        public void tick() {
            if (Mc.world() == null) start = 0;
            else if (start == 0) start = System.currentTimeMillis();
        }
        protected void render(Gfx g) {
            long s = start == 0 ? 0 : (System.currentTimeMillis() - start) / 1000;
            box(g, fmt("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
        }
    }

    static final class PackDisplay extends HudModule {
        final Opt.Choice show = choice("packs", 1, "top", "all");
        final Opt.Bool hideDefault = bool("hidedefault", false);
        PackDisplay() { super("packs", "hud", false, 120, 152); }
        protected void render(Gfx g) {
            List<String> names = new ArrayList<>(Mc.packNames());
            if (names.isEmpty() && hideDefault.v && !preview) { nothing(); return; }
            java.util.Collections.reverse(names); // the first one is the one on top
            if (show.is("top") && names.size() > 1) names = names.subList(0, 1);
            if (names.size() > 4) names = names.subList(0, 4);
            List<String> rows = new ArrayList<>();
            for (String n : names) rows.add(g.width(n) <= 150 ? n : Gfx.cut(n, 144) + "...");
            if (rows.isEmpty()) rows.add(t("defaultpack"));
            lines(g, rows);
        }
    }

    // ------------------------------------------------------------------ HUD 0.2

    static final class Stopwatch extends HudModule {
        final Opt.Bool tenths = bool("tenths", true);
        Stopwatch() { super("stopwatch", "hud", false, 220, 4); }
        @Override
        public void tick() {
            if (Mc.player() != null) Timers.autoStartStopwatch();
        }
        protected void render(Gfx g) {
            long ms = Timers.stopwatchMs();
            String s = ms >= 3600_000 ? fmt("%d:%02d:%02d", ms / 3600_000, (ms / 60000) % 60, (ms / 1000) % 60)
                    : fmt("%02d:%02d", ms / 60000, (ms / 1000) % 60);
            if (tenths.v) s += "." + (ms / 100) % 10;
            box(g, s, Timers.stopwatchRunning() ? textColor() : MUTED);
        }
    }

    /** Countdown: /viento timer 5m (or the timer key), rings with a bell when it reaches zero. */
    static final class CountdownTimer extends HudModule {
        final Opt.Bool label = bool("label", true);
        final Opt.Bool flash = bool("flash", true);
        final Opt.Bool hideIdle = bool("hideidle", false);
        CountdownTimer() { super("timer", "hud", false, 220, 116); }
        protected void render(Gfx g) {
            String pre = label.v ? t("timer") + " " : "";
            if (Timers.ringing()) {
                box(g, pre + "00:00", flash.v && (System.currentTimeMillis() / 400) % 2 == 0 ? WARN : textColor());
                return;
            }
            boolean idle = !Timers.timerRunning() && !Timers.timerPaused();
            if (idle && hideIdle.v && !preview) { nothing(); return; }
            box(g, pre + Timers.format(Timers.timerLeftMs()), Timers.timerRunning() ? textColor() : MUTED);
        }
    }

    static final class TntTimer extends HudModule {
        private int fuse = -1;
        final Opt.Num radius = num("radius", 16, 4, 32, 4, "%.0f");
        final Opt.Bool hideNone = bool("hidenone", false);
        TntTimer() { super("tnt", "pvp", false, 220, 20); }
        @Override
        public void tick() {
            fuse = Mc.player() == null ? -1 : Mc.tntFuse(radius.v);
        }
        protected void render(Gfx g) {
            if (fuse < 0 && hideNone.v && !preview) { nothing(); return; }
            box(g, fuse < 0 ? "TNT --" : fmt("TNT %.1fs", fuse / 20f), fuse >= 0 && fuse < 20 ? WARN : textColor());
        }
    }

    static final class Health extends HudModule {
        final Opt.Choice format = choice("hpformat", 0, "hp", "hearts", "percent");
        final Opt.Bool absorption = bool("absorption", true);
        final Opt.Bool colorize = bool("colorize", true);
        Health() { super("health", "pvp", false, 220, 36); }
        protected void render(Gfx g) {
            float base = Mc.player().getHealth();
            float extra = absorption.v ? Mc.player().getAbsorptionAmount() : 0;
            float max = Math.max(1, Mc.player().getMaxHealth());
            String s;
            if (format.is("hearts")) s = fmt("%.1f \u2764", (base + extra) / 2f);
            else if (format.is("percent")) s = Math.round(base / max * 100) + "%" + (extra > 0 ? " +" + Math.round(extra / max * 100) + "%" : "");
            else s = fmt("%.1f / %.0f", base, max) + (extra > 0 ? fmt(" +%.0f", extra) : "");
            box(g, s, colorize.v ? grade(base / max, 0.6, 0.3, false) : textColor());
        }
    }

    static final class YawPitch extends HudModule {
        final Opt.Num decimals = num("decimals", 1, 0, 3, 1, "%.0f");
        YawPitch() { super("yawpitch", "hud", false, 220, 52); }
        protected void render(Gfx g) {
            String f = "%." + decimals.asInt() + "f";
            box(g, fmt("Yaw " + f + "  Pitch " + f, wrap(Mc.player().rotationYaw), Mc.player().rotationPitch));
        }
    }

    static final class EntityCount extends HudModule {
        EntityCount() { super("entities", "hud", false, 220, 68); }
        protected void render(Gfx g) {
            if (!Mc.inWorld()) { nothing(); return; }
            box(g, t("entities", Mc.world().loadedEntityList.size()));
        }
    }

    static final class Biome extends HudModule {
        final Opt.Bool caps = bool("caps", true);
        Biome() { super("biome", "hud", false, 220, 84); }

        /** The game's own biome name (not translated in these versions). */
        static String name(boolean caps) {
            String s = Mc.biome();
            if (!caps) return s.toLowerCase(Locale.ROOT);
            StringBuilder sb = new StringBuilder();
            for (String word : s.split(" ")) {
                if (!word.isEmpty()) sb.append(sb.length() > 0 ? " " : "").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
            return sb.toString();
        }

        protected void render(Gfx g) {
            box(g, name(caps.v));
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

        private static List<ItemStack> stacks(EntityPlayerSP p) {
            List<ItemStack> out = new ArrayList<>();
            Set<Item> had = new HashSet<>();
            for (int i = 0; i <= 9; i++) {
                ItemStack st = i == 9 ? Mc.offhand(p) : p.inventory.getStackInSlot(i);
                if (!Mc.isEmpty(st) && had.add(st.getItem())) out.add(st);
            }
            return out;
        }

        /** The game only tells the part that is left; how fast it shrinks gives the length. */
        @Override
        public void tick() {
            if (Mc.player() == null) { seen.clear(); return; }
            for (ItemStack st : stacks(Mc.player())) {
                float p = Mc.cooldown(st);
                float[] s = seen.get(st.getItem());
                if (p <= 0f) seen.remove(st.getItem());
                else if (s == null || p > s[0]) seen.put(st.getItem(), new float[] {p, 0f});
                else if (p < s[0]) seen.put(st.getItem(), new float[] {p, 1f / (s[0] - p)});
            }
        }

        protected void render(Gfx g) {
            List<Cell> out = new ArrayList<>();
            for (ItemStack st : stacks(Mc.player())) {
                float p = Mc.cooldown(st);
                if (p <= 0f) continue;
                float[] s = seen.get(st.getItem());
                boolean secs = unit.is("seconds") && s != null && s[1] > 0f;
                out.add(new Cell(st, secs ? fmt("%.1f s", p * s[1] / 20f) : Math.round(p * 100) + "%", textColor()));
            }
            if (out.isEmpty() && preview) out.add(new Cell(new ItemStack(item("ender_pearl")), unit.is("seconds") ? "0.8 s" : "80%", textColor()));
            cells(g, out, layout.is("horizontal"));
        }
    }

    // ------------------------------------------------------------------ helpers (mostly without a box)

    /**
     * These versions have no "Sneak: Toggle" option: a press of the sneak key switches, and the game's
     * sneak key is held while on. Nothing is written to options.txt.
     */
    public static final class ToggleSneak extends HudModule {
        private boolean latched;
        private int heldCode;
        final Opt.Bool show = bool("status", false);
        ToggleSneak() { super("togglesneak", "util", false, 4, 264); }
        @Override public boolean hasHud() { return show.v; }
        /** A press of the sneak key (also used by the self-test). */
        void pressed() {
            if (active()) latched = !latched;
        }
        /** After every key event and every tick: the game releases the key when the real one goes up. */
        void sync() {
            int code = Mc.settings().keyBindSneak.getKeyCode();
            if (!active() || !Mc.inWorld()) latched = false;
            boolean want = latched && Mc.screen() == null && code != 0;
            if (heldCode != 0 && (!want || code != heldCode)) {
                KeyBinding.setKeyBindState(heldCode, Modules.held(heldCode));
                heldCode = 0;
            }
            if (want) {
                KeyBinding.setKeyBindState(code, true);
                heldCode = code;
            }
        }
        protected void render(Gfx g) {
            if (!Mc.settings().keyBindSneak.isKeyDown() && !preview) { nothing(); return; }
            box(g, t("sneaking"));
        }
    }

    /** Simple on/off feature read elsewhere (hide boss bar / scoreboard...). */
    public static final class Toggle extends HudModule {
        Toggle(String id) { super(id, "util", false, 0, 0); }
        @Override public boolean hasHud() { return false; }
        protected void render(Gfx g) { }
    }

    /**
     * Hold (or tap) the zoom key to zoom in. Smooth transition, mouse wheel changes the zoom,
     * slower mouse while zoomed, optional cinematic camera (OptiFine style).
     * Field of view, wheel and mouse speed are handled in VientoHud.
     */
    public static final class Zoom extends HudModule {
        /** A zoom mod of the player's own is installed: ours stays off so the C key does one thing. */
        public static final boolean OTHER_ZOOM = Mc.hasOptiFine() // has its own zoom on C
                || Stream.of("okzoomer", "zoomify", "simple_zoom").anyMatch(Mc::isModLoaded);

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
        private boolean smoothed;
        private boolean ownSmooth;
        Zoom() { super("zoom", "util", true, 0, 0); }
        @Override public boolean hasHud() { return false; }
        protected void render(Gfx g) { }

        /** Called every tick with the key state. */
        void update(boolean down) {
            if (OTHER_ZOOM) down = false; // the player's own zoom mod (Ok Zoomer, Zoomify...) wins
            if (!active() || !Mc.inWorld()) {
                wasDown = false;
                held = false;
                cur = 1f;
                last = 0;
                wheel = 1f;
                return;
            }
            boolean zoom = down;
            if (mode.is("toggle")) zoom = down && !wasDown ? !held : held;
            wasDown = down;
            if (held && !zoom && !keepScroll.v) wheel = 1f;
            held = zoom;
        }

        /** The cinematic camera only exists while a frame is drawn, so options.txt never gets it. */
        void frameStart() {
            if (!cinematic.v || !held || Mc.screen() != null || !Mc.inWorld()) return;
            ownSmooth = Mc.settings().smoothCamera;
            Mc.settings().smoothCamera = true;
            smoothed = true;
        }

        void frameEnd() {
            if (!smoothed) return;
            smoothed = false;
            Mc.settings().smoothCamera = ownSmooth;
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
            return active() && Mc.inWorld() && slowMouse.v && cur > 1.001f ? 1.0 / cur : 1.0;
        }
    }

    /** Custom crosshair (drawn with the HUD; the game's one is cancelled). */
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
        protected void render(Gfx g) { }

        private static void rect(Gfx ctx, int x1, int y1, int x2, int y2, int c, boolean outline) {
            if (outline) ctx.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xC0000000);
            ctx.fill(x1, y1, x2, y2, c);
        }

        /** Spectators and the F3 screen keep the game's own crosshair. */
        public boolean replacesVanilla() {
            return Mc.player() != null && !Mc.player().isSpectator() && !Mc.settings().hideGUI && !Mc.settings().showDebugInfo;
        }

        /** Draws it in the middle of the screen (first person only, like the game's one). */
        void drawInGame(Gfx g) {
            if (Mc.settings().thirdPersonView == 0 && replacesVanilla()) draw(g, g.screenWidth() / 2, g.screenHeight() / 2);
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

    /** Chat timestamps (added when a chat message arrives). */
    public static final class ChatTime extends HudModule {
        public final Opt.Bool h24 = bool("h24", true);
        public final Opt.Bool seconds = bool("seconds", false);
        ChatTime() { super("chattime", "util", false, 0, 0); }
        @Override public boolean hasHud() { return false; }
        protected void render(Gfx g) { }
        public String stamp() {
            return Zones.time("", h24.v, seconds.v, false);
        }
    }

    /** Holds the game's own sprint key, so the game's rules for sprinting stay in force. */
    public static final class ToggleSprint extends HudModule {
        private int heldCode;
        final Opt.Bool show = bool("status", false);
        ToggleSprint() { super("togglesprint", "pvp", false, 4, 248); }
        @Override public boolean hasHud() { return show.v; }
        void sync() {
            int code = Mc.settings().keyBindSprint.getKeyCode();
            boolean want = active() && Mc.inWorld() && Mc.screen() == null && code != 0;
            if (heldCode != 0 && (!want || code != heldCode)) {
                KeyBinding.setKeyBindState(heldCode, Modules.held(heldCode));
                heldCode = 0;
            }
            if (want) {
                if (!Mc.settings().keyBindSprint.isKeyDown()) KeyBinding.setKeyBindState(code, true);
                heldCode = code;
            }
        }
        protected void render(Gfx g) {
            boolean on = Mc.player().isSprinting();
            box(g, t(on ? "sprinting" : "sprintready"), on ? textColor() : MUTED);
        }
    }

    /**
     * Maximum brightness. The gamma value is raised only while a frame is drawn and put back right after,
     * so the player's own value is what options.txt gets, whenever and however the game saves it.
     */
    public static final class Fullbright extends HudModule {
        static final float MAX = 15f;
        private boolean raised;
        private float own;
        Fullbright() { super("fullbright", "util", false, 0, 0); }
        @Override public boolean hasHud() { return false; }

        void frameStart() {
            if (!active()) return;
            own = Mc.settings().gammaSetting;
            Mc.settings().gammaSetting = MAX;
            raised = true;
        }

        void frameEnd() {
            if (!raised) return;
            raised = false;
            // The brightness slider moves while a frame is drawn: then the new value stays.
            if (Mc.settings().gammaSetting == MAX) Mc.settings().gammaSetting = own;
        }

        protected void render(Gfx g) { }
    }
}
