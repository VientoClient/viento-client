package gg.viento.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

/**
 * All built-in modules. Every one is cheap (plain text/item drawing, no world scans).
 * Light mode keeps the gameplay essentials; modules marked normal() are extra
 * statistics/visual panels that are only available in Normal mode.
 */
public final class Modules {
    /** Set from the launcher (config/viento-hud-launcher.json). */
    public static boolean lightMode;

    /** Servers whose rules forbid some modules (Hypixel: no reach display, no auto-sprint). */
    private static final String[] STRICT_SERVERS = {"hypixel.net", "hypixel.io"};
    public static boolean onStrictServer;

    /** Called every tick. */
    public static void updateServer(MinecraftClient mc) {
        ServerInfo s = mc.getCurrentServerEntry();
        boolean strict = false;
        if (s != null && s.address != null) {
            String a = s.address.toLowerCase(java.util.Locale.ROOT);
            for (String host : STRICT_SERVERS) {
                if (a.equals(host) || a.endsWith("." + host) || a.startsWith(host + ":") || a.contains("." + host + ":")) strict = true;
            }
        }
        onStrictServer = strict;
    }

    public static final List<HudModule> ALL = new ArrayList<>();
    /** PrtScn / Win+Shift+S: no pause menu while the snipping overlay has focus. */
    public static final Toggle SNIP_FIX = on(new Toggle("snipfix", "util", "PrtSc"));
    /** F2: ask in chat (copy to clipboard / save) instead of saving silently. */
    public static final Toggle F2_SHOT = on(new Toggle("f2shot", "util", "F2"));

    public static final Zoom ZOOM = new Zoom();
    public static final Fullbright FULLBRIGHT = new Fullbright();
    public static final Toggle HIDE_BOSSBAR = new Toggle("hidebossbar", "util", "[-]");
    public static final Toggle HIDE_SCOREBOARD = new Toggle("hidescoreboard", "util", "[=]");
    public static final Crosshair CROSSHAIR = (Crosshair) new Crosshair().normal();
    public static final ChatTime CHAT_TIME = (ChatTime) new ChatTime().normal();
    public static final Combo COMBO = new Combo();
    public static final Reach REACH = new Reach();
    public static final ToggleSneak TOGGLE_SNEAK = new ToggleSneak();
    public static final Toggle NO_HURTCAM = new Toggle("nohurtcam", "util", "~");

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
        ALL.add(new ToggleSprint().restricted());
        ALL.add(FULLBRIGHT);
        ALL.add(HIDE_BOSSBAR);
        ALL.add(HIDE_SCOREBOARD);
        // ---- Normal only
        ALL.add(new Keystrokes().normal());
        ALL.add(COMBO.normal());
        ALL.add(REACH.normal().restricted());
        ALL.add(new Speed().normal());
        ALL.add(new Clock("clock", 120, 52, ""));
        ALL.add(new Clock("clock2", 120, 36, "Europe/Amsterdam"));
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

    static TextRenderer tr(MinecraftClient mc) {
        return mc.textRenderer;
    }

    // ------------------------------------------------------------------ HUD (light)

    static final class Fps extends HudModule {
        final Opt.Bool label = bool("label", true);
        final Opt.Bool colorize = bool("colorize", false);
        Fps() { super("fps", "hud", true, 4, 4); }
        public String icon() { return "FPS"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            int f = mc.getCurrentFps();
            box(ctx, tr(mc), f + (label.v ? " FPS" : ""), colorize.v ? grade(f, 60, 30, false) : textColor());
        }
    }

    static final class Cps extends HudModule {
        final Opt.Choice show = choice("cps", 0, "both", "left", "right");
        final Opt.Bool label = bool("label", true);
        Cps() { super("cps", "pvp", false, 4, 20); }
        public String icon() { return "CPS"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            String v = show.is("left") ? String.valueOf(Clicks.left()) : show.is("right") ? String.valueOf(Clicks.right())
                    : Clicks.left() + " | " + Clicks.right();
            box(ctx, tr(mc), v + (label.v ? " CPS" : ""));
        }
    }

    static final class Coords extends HudModule {
        final Opt.Choice layout = choice("layout", 0, "line", "stack");
        final Opt.Bool decimals = bool("decimals", false);
        final Opt.Bool biome = bool("biome", true);
        final Opt.Bool facing = bool("facing", false);
        final Opt.Bool nether = bool("nether", false);
        Coords() { super("coords", "hud", true, 4, 36); }
        public String icon() { return "XYZ"; }
        private String n(double v) {
            return decimals.v ? String.format(java.util.Locale.ROOT, "%.1f", v) : String.valueOf((int) Math.floor(v));
        }
        public void render(DrawContext ctx, MinecraftClient mc) {
            PlayerEntity p = mc.player;
            if (p == null) return;
            BlockPos pos = p.getBlockPos();
            String b = !biome.v || mc.world == null ? "" : mc.world.getBiome(pos).getKey().map(k -> k.getValue().getPath().replace('_', ' ')).orElse("");
            String f = facing.v ? Direction.NAMES[Math.floorMod(Math.round(MathHelper.wrapDegrees(p.getYaw()) / 45f), 8)] : "";
            String other = "";
            if (nether.v && mc.world != null) {
                boolean inNether = mc.world.getRegistryKey() == net.minecraft.world.World.NETHER;
                double k = inNether ? 8 : 0.125;
                other = (inNether ? "OW " : "N ") + (int) Math.floor(p.getX() * k) + " " + (int) Math.floor(p.getZ() * k);
            }
            if (layout.is("stack")) {
                List<String> rows = new ArrayList<>();
                rows.add("X " + n(p.getX()));
                rows.add("Y " + n(p.getY()));
                rows.add("Z " + n(p.getZ()) + (f.isEmpty() ? "" : "  " + f));
                if (!b.isEmpty()) rows.add(b);
                if (!other.isEmpty()) rows.add(other);
                lines(ctx, tr(mc), rows);
            } else {
                String t = n(p.getX()) + " " + n(p.getY()) + " " + n(p.getZ());
                if (!f.isEmpty()) t += "  " + f;
                if (!b.isEmpty()) t += "  " + b;
                if (!other.isEmpty()) t += "  (" + other + ")";
                box(ctx, tr(mc), t);
            }
        }
    }

    static final class Direction extends HudModule {
        static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        final Opt.Bool degrees = bool("degrees", true);
        final Opt.Bool axis = bool("axis", false);
        Direction() { super("direction", "hud", false, 4, 52); }
        public String icon() { return "N"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
            int idx = Math.floorMod(Math.round(yaw / 45f), 8);
            String t = NAMES[idx];
            if (axis.v) {
                var hf = mc.player.getHorizontalFacing();
                t += " " + hf.getAxis().getName().toUpperCase(java.util.Locale.ROOT)
                        + (hf.getDirection() == net.minecraft.util.math.Direction.AxisDirection.POSITIVE ? "+" : "-");
            }
            if (degrees.v) t += "  " + Math.round(yaw) + "\u00b0";
            box(ctx, tr(mc), t);
        }
    }

    static final class Ping extends HudModule {
        final Opt.Bool colorize = bool("colorize", true);
        final Opt.Bool hideSingle = bool("hidesingle", false);
        Ping() { super("ping", "hud", false, 4, 68); }
        public String icon() { return "ms"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null || mc.getNetworkHandler() == null) return;
            if (hideSingle.v && mc.isInSingleplayer() && !editing(mc)) { w = 0; h = 0; return; }
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            int ms = e == null ? 0 : e.getLatency();
            box(ctx, tr(mc), ms + " ms", colorize.v ? grade(ms, 80, 160, true) : textColor());
        }
    }

    static final class Memory extends HudModule {
        final Opt.Choice format = choice("memformat", 2, "percent", "mb", "both");
        final Opt.Bool colorize = bool("colorize", false);
        Memory() { super("memory", "hud", false, 4, 84); }
        public String icon() { return "RAM"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
            long max = rt.maxMemory() / 1048576L;
            long pct = used * 100 / Math.max(1, max);
            String t = format.is("percent") ? "RAM " + pct + "%" : format.is("mb") ? String.format("RAM %d/%d MB", used, max)
                    : String.format("RAM %d%% (%d/%d MB)", pct, used, max);
            box(ctx, tr(mc), t, colorize.v ? grade(pct, 70, 85, true) : textColor());
        }
    }

    static final class ServerAddress extends HudModule {
        final Opt.Bool hideSingle = bool("hidesingle", false);
        final Opt.Bool name = bool("servername", false);
        ServerAddress() { super("server", "hud", false, 4, 100); }
        public String icon() { return "IP"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            ServerInfo s = mc.getCurrentServerEntry();
            if (s == null && hideSingle.v && !editing(mc)) { w = 0; h = 0; return; }
            box(ctx, tr(mc), s == null ? "Singleplayer" : name.v && s.name != null && !s.name.isEmpty() ? s.name : s.address);
        }
    }

    static final class Armor extends HudModule {
        private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND
        };
        final Opt.Choice layout = choice("layout2", 0, "vertical", "horizontal");
        final Opt.Choice dura = choice("dura", 0, "number", "percent", "none");
        final Opt.Bool held = bool("held", true);
        final Opt.Bool warn = bool("warn", true);
        Armor() { super("armor", "pvp", true, 4, 120); }
        public String icon() { return "[#]"; }
        @Override public boolean textBox() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            TextRenderer t = tr(mc);
            boolean horiz = layout.is("horizontal");
            int n = 0;
            int maxW = 0;
            int cx = x;
            for (EquipmentSlot s : SLOTS) {
                if (s == EquipmentSlot.MAINHAND && !held.v) continue;
                ItemStack st = mc.player.getEquippedStack(s);
                if (st.isEmpty()) continue;
                int xx = horiz ? cx : x;
                int yy = horiz ? y : y + n * 18;
                ctx.drawItem(st, xx, yy);
                String txt = "";
                int color = textColor();
                if (st.isDamageable() && st.getMaxDamage() > 0) {
                    int left = st.getMaxDamage() - st.getDamage();
                    float frac = (float) left / st.getMaxDamage();
                    txt = dura.is("percent") ? Math.round(frac * 100) + "%" : dura.is("number") ? String.valueOf(left) : "";
                    if (warn.v && !chroma) color = frac < 0.2f ? 0xFFFF6B6B : frac < 0.5f ? 0xFFF5B546 : color;
                } else if (st.getCount() > 1) {
                    txt = "x" + st.getCount();
                }
                if (horiz) {
                    if (!txt.isEmpty()) ctx.drawText(t, txt, xx + 8 - t.getWidth(txt) / 2, yy + 17, color, shadow);
                    cx += Math.max(18, t.getWidth(txt) + 2);
                } else {
                    if (!txt.isEmpty()) ctx.drawText(t, txt, xx + 19, yy + 5, color, shadow);
                    maxW = Math.max(maxW, 19 + t.getWidth(txt));
                }
                n++;
            }
            w = horiz ? Math.max(cx - x, 16) : Math.max(maxW, 16);
            h = horiz ? 27 : Math.max(n * 18, 16);
        }
    }

    static final class Effects extends HudModule {
        final Opt.Bool level = bool("level", true);
        final Opt.Bool warn = bool("effwarn", true);
        final Opt.Bool hideInfinite = bool("hideinfinite", false);
        private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        Effects() { super("effects", "hud", true, 4, 220); }
        public String icon() { return "(+)"; }
        @Override public boolean textBox() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            TextRenderer t = tr(mc);
            int row = 0;
            int maxW = 0;
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                if (hideInfinite.v && e.isInfinite()) continue;
                String name = e.getEffectType().value().getName().getString();
                int a = e.getAmplifier();
                if (level.v && a > 0) name += " " + (a < ROMAN.length ? ROMAN[a] : String.valueOf(a + 1));
                String time;
                int col = textColor();
                if (e.isInfinite()) {
                    time = "**:**";
                } else {
                    int secs = e.getDuration() / 20;
                    time = String.format("%d:%02d", secs / 60, secs % 60);
                    if (warn.v && !chroma && secs < 10 && (System.currentTimeMillis() / 300) % 2 == 0) col = 0xFFFF6B6B;
                }
                String line = name + "  " + time;
                if (background) ctx.fill(x - 2, y + row * 12 - 2, x + t.getWidth(line) + 2, y + row * 12 + 10, BG);
                ctx.drawText(t, line, x, y + row * 12, col, shadow);
                maxW = Math.max(maxW, t.getWidth(line));
                row++;
            }
            w = Math.max(maxW, 40);
            h = Math.max(row * 12, 10);
        }
    }

    // ------------------------------------------------------------------ HUD (normal only)

    static final class Keystrokes extends HudModule {
        final Opt.Bool mouse = bool("mouse", true);
        final Opt.Bool cps = bool("keycps", true);
        final Opt.Bool space = bool("space", true);
        final Opt.Bool realKeys = bool("realkeys", false);
        Keystrokes() { super("keystrokes", "pvp", false, 4, 300); }
        public String icon() { return "WASD"; }
        @Override public boolean textBox() { return false; }

        private void key(DrawContext ctx, TextRenderer t, String label, int kx, int ky, int kw, boolean down) {
            int c = textColor();
            ctx.fill(kx, ky, kx + kw, ky + 18, down ? (0xC0000000 | (c & 0xFFFFFF)) : (background ? BG : 0x40101820));
            int tw = t.getWidth(label);
            ctx.drawText(t, label, kx + (kw - tw) / 2, ky + 5, down ? 0xFF04202A : c, shadow && !down);
        }

        private String name(net.minecraft.client.option.KeyBinding k, String def) {
            if (!realKeys.v) return def;
            String s = k.getBoundKeyLocalizedText().getString();
            return s.length() > 3 ? s.substring(0, 3) : s;
        }

        public void render(DrawContext ctx, MinecraftClient mc) {
            TextRenderer t = tr(mc);
            var o = mc.options;
            key(ctx, t, name(o.forwardKey, "W"), x + 20, y, 18, o.forwardKey.isPressed());
            key(ctx, t, name(o.leftKey, "A"), x, y + 20, 18, o.leftKey.isPressed());
            key(ctx, t, name(o.backKey, "S"), x + 20, y + 20, 18, o.backKey.isPressed());
            key(ctx, t, name(o.rightKey, "D"), x + 40, y + 20, 18, o.rightKey.isPressed());
            int yy = y + 40;
            if (mouse.v) {
                key(ctx, t, cps.v ? Clicks.left() + " LMB" : "LMB", x, yy, 28, o.attackKey.isPressed());
                key(ctx, t, cps.v ? Clicks.right() + " RMB" : "RMB", x + 30, yy, 28, o.useKey.isPressed());
                yy += 20;
            }
            if (space.v) {
                key(ctx, t, "___", x, yy, 58, o.jumpKey.isPressed());
                yy += 20;
            }
            w = 58;
            h = yy - y - 2;
        }
    }

    /** Hits in a row without taking damage (fed by the attack callback in VientoHud). */
    public static final class Combo extends HudModule {
        private int combo;
        private long lastHit;
        private int lastHurt;
        final Opt.Bool hideZero = bool("hidezero", false);
        final Opt.Num reset = num("reset", 3, 1, 10, 1, "%.0f s");
        Combo() { super("combo", "pvp", false, 120, 4); }
        public String icon() { return "x3"; }
        public void onHit() {
            combo++;
            lastHit = System.currentTimeMillis();
        }
        @Override
        public void tick(MinecraftClient mc) {
            if (mc.player == null) return;
            int hurt = mc.player.hurtTime;
            if (hurt > lastHurt) combo = 0; // got hit
            lastHurt = hurt;
            if (System.currentTimeMillis() - lastHit > reset.v * 1000) combo = 0;
        }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (hideZero.v && combo == 0 && !editing(mc)) { w = 0; h = 0; return; }
            box(ctx, tr(mc), "Combo: " + combo);
        }
    }

    /** Distance to the entity you last hit (eye to hitbox). */
    public static final class Reach extends HudModule {
        private double last = -1;
        private long at;
        final Opt.Num decimals = num("decimals", 2, 1, 3, 1, "%.0f");
        final Opt.Num keep = num("keep", 3, 1, 10, 1, "%.0f s");
        Reach() { super("reach", "pvp", false, 120, 20); }
        public String icon() { return "3.0m"; }
        public void onHit(PlayerEntity p, Entity target) {
            Vec3d eye = p.getEyePos();
            Box b = target.getBoundingBox();
            double dx = Math.max(Math.max(b.minX - eye.x, 0), eye.x - b.maxX);
            double dy = Math.max(Math.max(b.minY - eye.y, 0), eye.y - b.maxY);
            double dz = Math.max(Math.max(b.minZ - eye.z, 0), eye.z - b.maxZ);
            last = Math.sqrt(dx * dx + dy * dy + dz * dz);
            at = System.currentTimeMillis();
        }
        public void render(DrawContext ctx, MinecraftClient mc) {
            boolean fresh = last >= 0 && System.currentTimeMillis() - at < keep.v * 1000;
            box(ctx, tr(mc), fresh ? String.format(java.util.Locale.ROOT, "%." + decimals.asInt() + "f m", last) : "-- m");
        }
    }

    static final class Speed extends HudModule {
        private double lastX;
        private double lastY;
        private double lastZ;
        private double speed;
        private boolean init;

        final Opt.Choice unit = choice("unit", 0, "bps", "kmh");
        final Opt.Bool vertical = bool("vertical", false);
        Speed() { super("speed", "hud", false, 120, 36); }
        public String icon() { return "m/s"; }

        @Override
        public void tick(MinecraftClient mc) {
            if (mc.player == null) { init = false; return; }
            double px = mc.player.getX();
            double pz = mc.player.getZ();
            if (init) {
                double dx = px - lastX;
                double dz = pz - lastZ;
                double dy = vertical.v ? mc.player.getY() - lastY : 0;
                speed = speed * 0.6 + Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0 * 0.4;
            }
            lastX = px;
            lastY = mc.player.getY();
            lastZ = pz;
            init = true;
        }

        public void render(DrawContext ctx, MinecraftClient mc) {
            box(ctx, tr(mc), unit.is("kmh") ? String.format(java.util.Locale.ROOT, "%.1f km/h", speed * 3.6)
                    : String.format(java.util.Locale.ROOT, "%.2f b/s", speed));
        }
    }

    /** Real-time clock; zone "" = this PC, otherwise e.g. Europe/Amsterdam (right-click in the menu to change). */
    static final class Clock extends HudModule {
        final Opt.Bool h24 = bool("h24", true);
        final Opt.Bool seconds = bool("seconds", false);
        final Opt.Bool city = bool("city", true);
        Clock(String id, int x, int y, String zone) {
            super(id, "hud", false, x, y);
            this.zone = zone;
        }
        public String icon() { return "12:00"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            box(ctx, tr(mc), Zones.time(zone, h24.v, seconds.v, city.v));
        }
    }

    static final class DayCounter extends HudModule {
        final Opt.Bool time = bool("gametime", true);
        DayCounter() { super("day", "hud", false, 120, 68); }
        public String icon() { return "D7"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.world == null) return;
            long t = mc.world.getTimeOfDay();
            long tod = (t + 6000) % 24000;
            box(ctx, tr(mc), time.v ? String.format("Day %d  %02d:%02d", t / 24000 + 1, tod / 1000, (tod % 1000) * 60 / 1000)
                    : "Day " + (t / 24000 + 1));
        }
    }

    static final class ItemCounter extends HudModule {
        final Opt.Bool arrows = bool("arrows", true);
        final Opt.Bool totems = bool("totems", true);
        final Opt.Bool gapples = bool("gapples", true);
        final Opt.Bool pearls = bool("pearls", true);
        final Opt.Bool blocks = bool("blocks", false);
        final Opt.Choice layout = choice("layout2", 1, "vertical", "horizontal");
        final Opt.Bool showZero = bool("showzero", false);
        ItemCounter() { super("items", "pvp", false, 120, 84); }
        public String icon() { return "x64"; }
        @Override public boolean textBox() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            var inv = mc.player.getInventory();
            List<ItemStack> shown = new ArrayList<>();
            List<Integer> counts = new ArrayList<>();
            if (arrows.v) { shown.add(new ItemStack(Items.ARROW)); counts.add(inv.count(Items.ARROW)); }
            if (totems.v) { shown.add(new ItemStack(Items.TOTEM_OF_UNDYING)); counts.add(inv.count(Items.TOTEM_OF_UNDYING)); }
            if (gapples.v) { shown.add(new ItemStack(Items.GOLDEN_APPLE)); counts.add(inv.count(Items.GOLDEN_APPLE) + inv.count(Items.ENCHANTED_GOLDEN_APPLE)); }
            if (pearls.v) { shown.add(new ItemStack(Items.ENDER_PEARL)); counts.add(inv.count(Items.ENDER_PEARL)); }
            if (blocks.v) {
                int b = 0;
                for (int i = 0; i < inv.size(); i++) {
                    ItemStack st = inv.getStack(i);
                    if (st.getItem() instanceof net.minecraft.item.BlockItem) b += st.getCount();
                }
                shown.add(new ItemStack(Items.COBBLESTONE));
                counts.add(b);
            }
            boolean horiz = layout.is("horizontal");
            int n = 0;
            int maxW = 16;
            for (int i = 0; i < shown.size(); i++) {
                int c = counts.get(i);
                if (c == 0 && !showZero.v) continue;
                int xx = horiz ? x + n * 34 : x;
                int yy = horiz ? y : y + n * 18;
                ctx.drawItem(shown.get(i), xx, yy);
                ctx.drawText(tr(mc), String.valueOf(c), xx + 17, yy + 5, textColor(), shadow);
                maxW = Math.max(maxW, 17 + tr(mc).getWidth(String.valueOf(c)));
                n++;
            }
            w = horiz ? Math.max(n * 34, 16) : maxW;
            h = horiz ? 16 : Math.max(n * 18, 16);
        }
    }

    static final class LightLevel extends HudModule {
        final Opt.Bool sky_ = bool("sky", true);
        final Opt.Bool warn = bool("spawnwarn", true);
        LightLevel() { super("light", "hud", false, 120, 104); }
        public String icon() { return "*"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null || mc.world == null) return;
            BlockPos pos = mc.player.getBlockPos();
            int block = mc.world.getLightLevel(LightType.BLOCK, pos);
            int sky = mc.world.getLightLevel(LightType.SKY, pos);
            box(ctx, tr(mc), sky_.v ? "Light " + block + " / sky " + sky : "Light " + block,
                    warn.v && !chroma && block < 1 ? 0xFFFF6B6B : textColor());
        }
    }

    static final class Saturation extends HudModule {
        final Opt.Bool food = bool("food", true);
        Saturation() { super("saturation", "hud", false, 120, 120); }
        public String icon() { return "%"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            var h = mc.player.getHungerManager();
            box(ctx, tr(mc), food.v ? String.format(java.util.Locale.ROOT, "Food %d  Sat %.1f", h.getFoodLevel(), h.getSaturationLevel())
                    : String.format(java.util.Locale.ROOT, "Sat %.1f", h.getSaturationLevel()));
        }
    }

    static final class SessionTime extends HudModule {
        private long start;
        SessionTime() { super("session", "hud", false, 120, 136); }
        public String icon() { return "0:42"; }
        @Override
        public void tick(MinecraftClient mc) {
            if (mc.world == null) start = 0;
            else if (start == 0) start = System.currentTimeMillis();
        }
        public void render(DrawContext ctx, MinecraftClient mc) {
            long s = start == 0 ? 0 : (System.currentTimeMillis() - start) / 1000;
            box(ctx, tr(mc), String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
        }
    }

    static final class PackDisplay extends HudModule {
        final Opt.Bool hideDefault = bool("hidedefault", false);
        PackDisplay() { super("packs", "hud", false, 120, 152); }
        public String icon() { return "PACK"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            String names = mc.getResourcePackManager().getEnabledProfiles().stream()
                    .filter(p -> !p.getId().equals("vanilla") && !p.getId().startsWith("fabric"))
                    .map(p -> p.getDisplayName().getString())
                    .collect(Collectors.joining(", "));
            if (names.isEmpty() && hideDefault.v && !editing(mc)) { w = 0; h = 0; return; }
            box(ctx, tr(mc), names.isEmpty() ? "Default pack" : names);
        }
    }

    // ------------------------------------------------------------------ HUD 0.2

    static final class Stopwatch extends HudModule {
        final Opt.Bool tenths = bool("tenths", true);
        Stopwatch() { super("stopwatch", "hud", false, 220, 4); }
        public String icon() { return "00:00"; }
        @Override
        public void tick(MinecraftClient mc) {
            Timers.autoStartStopwatch();
        }
        public void render(DrawContext ctx, MinecraftClient mc) {
            long ms = Timers.stopwatchMs();
            String t = ms >= 3600_000
                    ? String.format("%d:%02d:%02d", ms / 3600_000, (ms / 60000) % 60, (ms / 1000) % 60)
                    : String.format("%02d:%02d", ms / 60000, (ms / 1000) % 60);
            if (tenths.v) t += "." + (ms / 100) % 10;
            box(ctx, tr(mc), Timers.stopwatchRunning() ? t : t + " ||");
        }
    }

    /** Countdown: /viento timer 5m (or the timer key), rings with a bell when it reaches zero. */
    static final class CountdownTimer extends HudModule {
        final Opt.Bool label = bool("label", true);
        final Opt.Bool flash = bool("flash", true);
        CountdownTimer() { super("timer", "hud", false, 220, 52); }
        public String icon() { return "5:00"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (Timers.ringing()) {
                boolean on = flash.v && (System.currentTimeMillis() / 400) % 2 == 0;
                int c = color;
                if (on) color = 5; // pink/red flash
                box(ctx, tr(mc), (label.v ? "Timer " : "") + "00:00 !");
                color = c;
                return;
            }
            String t = Timers.format(Timers.timerLeftMs());
            if (Timers.timerPaused()) t += " ||";
            else if (!Timers.timerRunning()) t += " -";
            box(ctx, tr(mc), (label.v ? "Timer " : "") + t);
        }
    }

    static final class TntTimer extends HudModule {
        private int fuse = -1;
        final Opt.Num radius = num("radius", 16, 4, 32, 4, "%.0f");
        final Opt.Bool hideNone = bool("hidenone", false);
        TntTimer() { super("tnt", "pvp", false, 220, 20); }
        public String icon() { return "TNT"; }
        @Override
        public void tick(MinecraftClient mc) {
            fuse = -1;
            if (mc.world == null || mc.player == null) return;
            for (var e : mc.world.getEntitiesByClass(net.minecraft.entity.TntEntity.class, mc.player.getBoundingBox().expand(radius.v), t -> true)) {
                if (fuse < 0 || e.getFuse() < fuse) fuse = e.getFuse();
            }
        }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (fuse < 0 && hideNone.v && !editing(mc)) { w = 0; h = 0; return; }
            box(ctx, tr(mc), fuse < 0 ? "TNT --" : String.format(java.util.Locale.ROOT, "TNT %.1fs", fuse / 20f),
                    fuse >= 0 && fuse < 20 && !chroma ? 0xFFFF6B6B : textColor());
        }
    }

    static final class Health extends HudModule {
        final Opt.Choice format = choice("hpformat", 0, "hp", "hearts", "percent");
        final Opt.Bool absorption = bool("absorption", true);
        final Opt.Bool colorize = bool("colorize", true);
        Health() { super("health", "pvp", false, 220, 36); }
        public String icon() { return "20"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            float base = mc.player.getHealth();
            float abs = absorption.v ? mc.player.getAbsorptionAmount() : 0;
            float max = mc.player.getMaxHealth();
            String t;
            if (format.is("hearts")) t = String.format(java.util.Locale.ROOT, "%.1f \u2764", (base + abs) / 2f);
            else if (format.is("percent")) t = Math.round(base / Math.max(1, max) * 100) + "%" + (abs > 0 ? " +" + Math.round(abs) : "");
            else t = String.format(java.util.Locale.ROOT, "HP %.1f / %.0f", base + abs, max);
            box(ctx, tr(mc), t, colorize.v ? grade(base / Math.max(1, max), 0.6, 0.3, false) : textColor());
        }
    }

    static final class YawPitch extends HudModule {
        final Opt.Num decimals = num("decimals", 1, 0, 3, 1, "%.0f");
        YawPitch() { super("yawpitch", "hud", false, 220, 52); }
        public String icon() { return "Y/P"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            String f = "%." + decimals.asInt() + "f";
            box(ctx, tr(mc), String.format(java.util.Locale.ROOT, "Yaw " + f + "  Pitch " + f, MathHelper.wrapDegrees(mc.player.getYaw()), mc.player.getPitch()));
        }
    }

    static final class EntityCount extends HudModule {
        EntityCount() { super("entities", "hud", false, 220, 68); }
        public String icon() { return "E:12"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.world == null) return;
            box(ctx, tr(mc), "Entities " + mc.world.getRegularEntityCount());
        }
    }

    static final class Biome extends HudModule {
        final Opt.Bool caps = bool("caps", true);
        Biome() { super("biome", "hud", false, 220, 84); }
        public String icon() { return "~"; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null || mc.world == null) return;
            String b = mc.world.getBiome(mc.player.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("?");
            String n = b.replace('_', ' ');
            if (caps.v) {
                StringBuilder sb = new StringBuilder();
                for (String w : n.split(" ")) if (!w.isEmpty()) sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' ');
                n = sb.toString().trim();
            }
            box(ctx, tr(mc), n);
        }
    }

    /** Remaining cooldown of items in the hotbar (ender pearl, chorus fruit, shield...). */
    static final class Cooldowns extends HudModule {
        final Opt.Choice layout = choice("layout2", 0, "vertical", "horizontal");
        Cooldowns() { super("cooldowns", "pvp", false, 220, 100); }
        public String icon() { return "CD"; }
        @Override public boolean textBox() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) {
            if (mc.player == null) return;
            var cd = mc.player.getItemCooldownManager();
            var inv = mc.player.getInventory();
            int row = 0;
            int maxW = 0;
            java.util.Set<net.minecraft.item.Item> seen = new java.util.HashSet<>();
            for (int i = 0; i < 9; i++) {
                ItemStack st = inv.getStack(i);
                if (st.isEmpty() || !seen.add(st.getItem())) continue;
                float p = cd.getCooldownProgress(st, 0f);
                if (p <= 0f) continue;
                int xx = layout.is("horizontal") ? x + row * 40 : x;
                int yy = layout.is("horizontal") ? y : y + row * 18;
                ctx.drawItem(st, xx, yy);
                String t = Math.round(p * 100) + "%";
                ctx.drawText(tr(mc), t, xx + 19, yy + 5, textColor(), shadow);
                maxW = Math.max(maxW, 19 + tr(mc).getWidth(t));
                row++;
            }
            boolean horiz = layout.is("horizontal");
            w = horiz ? Math.max(row * 40, 16) : Math.max(maxW, 16);
            h = horiz ? 16 : Math.max(row * 18, 16);
        }
    }

    /** Uses the game's own "Sneak: Toggle" option, restored when turned off. */
    static final class ToggleSneak extends HudModule {
        private Boolean saved;
        ToggleSneak() { super("togglesneak", "util", false, 0, 0); }
        public String icon() { return "v"; }
        @Override public boolean hasHud() { return false; }
        public void sync(MinecraftClient mc) {
            var opt = mc.options.getSneakToggled();
            if (active()) {
                if (saved == null) saved = opt.getValue();
                if (!opt.getValue()) opt.setValue(true);
            } else if (saved != null) {
                opt.setValue(saved);
                saved = null;
            }
        }
        public void render(DrawContext ctx, MinecraftClient mc) { }
    }

    // ------------------------------------------------------------------ non-HUD

    /** Simple on/off feature used by a mixin (hide boss bar / scoreboard, crosshair, chat time). */
    public static final class Toggle extends HudModule {
        private final String icon;
        Toggle(String id, String cat, String icon) {
            super(id, cat, false, 0, 0);
            this.icon = icon;
        }
        public String icon() { return icon; }
        @Override public boolean hasHud() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) { }
    }

    /**
     * Hold the zoom key to zoom in. Smooth transition, mouse wheel changes the zoom while held,
     * slower mouse while zoomed, optional cinematic camera (OptiFine style).
     * FOV in GameRendererMixin, wheel and mouse speed in MouseMixin.
     */
    public static final class Zoom extends HudModule {
        public boolean held;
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
        public String icon() { return "(o)"; }
        @Override public boolean hasHud() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) { }

        /** Called every tick with the key state. */
        /** A zoom mod of the player's own is installed: ours stays off so the C key does one thing. */
        public static final boolean OTHER_ZOOM = java.util.stream.Stream.of("ok_zoomer", "okzoomer", "zoomify", "logical_zoom", "wi_zoom", "zoomer_boomer", "simple_zoom")
            .anyMatch(net.fabricmc.loader.api.FabricLoader.getInstance()::isModLoaded);

        public void update(MinecraftClient mc, boolean down) {
            if (OTHER_ZOOM) down = false; // the player's own zoom mod (Ok Zoomer, Zoomify...) wins
            if (held && !down && !keepScroll.v) wheel = 1f;
            held = down;
            if (cinematic.v && down) {
                if (savedSmooth == null) savedSmooth = mc.options.smoothCameraEnabled;
                mc.options.smoothCameraEnabled = true;
            } else if (savedSmooth != null) {
                mc.options.smoothCameraEnabled = savedSmooth;
                savedSmooth = null;
            }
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

    /** Custom crosshair (drawn by the crosshair hook). */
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
        public String icon() { return "+"; }
        @Override public boolean hasHud() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) { }

        private static void rect(DrawContext ctx, int x1, int y1, int x2, int y2, int c, boolean outline) {
            if (outline) ctx.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xC0000000);
            ctx.fill(x1, y1, x2, y2, c);
        }

        public void draw(DrawContext ctx, int cx, int cy) {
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
        public String icon() { return "12:00"; }
        @Override public boolean hasHud() { return false; }
        public void render(DrawContext ctx, MinecraftClient mc) { }
        public String stamp() {
            return Zones.time("", h24.v, seconds.v, false);
        }
    }


    /** Keeps sprinting while walking forward (same as holding the sprint key). */
    static final class ToggleSprint extends HudModule {
        ToggleSprint() { super("togglesprint", "pvp", false, 0, 0); }
        public String icon() { return ">>"; }
        @Override public boolean hasHud() { return false; }
        @Override
        public void tick(MinecraftClient mc) {
            var p = mc.player;
            if (p == null) return;
            if (mc.options.forwardKey.isPressed() && !p.isSneaking() && !p.isUsingItem()
                    && p.getHungerManager().getFoodLevel() > 6 && !p.horizontalCollision) {
                p.setSprinting(true);
            }
        }
        public void render(DrawContext ctx, MinecraftClient mc) { }
    }

    /** Maximum brightness via the gamma option (restored when turned off). */
    public static final class Fullbright extends HudModule {
        private Double saved;
        Fullbright() { super("fullbright", "util", false, 0, 0); }
        public String icon() { return "(*)"; }
        @Override public boolean hasHud() { return false; }

        /** Called every tick, also while disabled, so the old value comes back. */
        public void sync(MinecraftClient mc) {
            var gamma = mc.options.getGamma();
            boolean on = active();
            if (on) {
                if (saved == null) saved = gamma.getValue();
                if (gamma.getValue() < 15.0) ((gg.viento.hud.mixin.SimpleOptionAccessor) (Object) gamma).viento$setValue(15.0);
            } else if (saved != null) {
                ((gg.viento.hud.mixin.SimpleOptionAccessor) (Object) gamma).viento$setValue(saved);
                saved = null;
            }
        }
        public void render(DrawContext ctx, MinecraftClient mc) { }
    }
}
