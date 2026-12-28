package gg.viento.hud;

import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/** A toggleable feature. HUD modules draw a small box that can be moved in the editor. */
public abstract class HudModule {
    public static final int TEXT = 0xFFE6EDF3;
    public static final int ACCENT = 0xFF3EC5E8;
    public static final int MUTED = 0xFF8B98A8;
    public static final int WARN = 0xFFFF6B6B;

    /** True while the editor or a preview draws: modules without anything to show use an example. */
    public static boolean preview;

    public final String id;
    /** "hud", "pvp" or "util" (menu filter tabs). */
    public final String category;
    public boolean enabled;
    /** Only available when the client runs in Normal performance mode. */
    public boolean normalOnly;

    // ---- place: distance from a screen edge or the center, so it survives another window size or GUI scale
    /** 0 = left / top, 1 = center, 2 = right / bottom. */
    public int anchorX;
    public int anchorY;
    public int offX;
    public int offY;
    /** Place read from a file of an older version (plain x / y): gets its anchors when first drawn. */
    boolean unanchored;

    /** Where the box is right now (set by place()). */
    public int x;
    public int y;
    /** Size of the last drawn box, unscaled. */
    public int w;
    public int h;

    // ---- style (saved in config)
    /** Index into COLORS. */
    public int color;
    public boolean background = true;
    /** Background opacity in percent. */
    public int opacity = 56;
    public boolean border;
    public boolean shadow = true;
    public boolean brackets;
    public boolean chroma;
    /** 0.5 .. 2.0 */
    public float scale = 1.0f;
    /** Time zone for clock modules ("" = local), null = module has no zone setting. */
    public String zone;

    /** Module-specific settings (see Opt); the style above is shared by all HUD modules. */
    public final List<Opt> opts = new ArrayList<>();

    private final boolean defEnabled;
    private final int defX;
    private final int defY;
    private String defZone;

    protected HudModule(String id, String category, boolean enabled, int x, int y) {
        this.id = id;
        this.category = category;
        this.enabled = defEnabled = enabled;
        defX = x;
        defY = y;
        resetPlace();
    }

    // ------------------------------------------------------------------ options

    protected Opt.Bool bool(String key, boolean def) {
        return add(new Opt.Bool(key, def));
    }

    protected Opt.Choice choice(String key, int def, String... values) {
        return add(new Opt.Choice(key, def, values));
    }

    protected Opt.Num num(String key, float def, float min, float max, float step, String format) {
        return add(new Opt.Num(key, def, min, max, step, format));
    }

    private <T extends Opt> T add(T o) {
        opts.add(o);
        return o;
    }

    protected HudModule zone(String z) {
        zone = defZone = z;
        return this;
    }

    // ------------------------------------------------------------------ reset

    public void resetPlace() {
        anchorX = anchorY = 0;
        offX = defX;
        offY = defY;
        unanchored = false;
    }

    /** Style and options as on the first day; place and on/off stay. */
    public void resetSettings() {
        copyLook(null);
        scale = 1f;
        zone = defZone;
        for (Opt o : opts) o.reset();
    }

    public void resetAll() {
        resetSettings();
        resetPlace();
        enabled = defEnabled;
    }

    /** Takes color, background, border, shadow... from another module (null = the defaults). */
    public void copyLook(HudModule o) {
        color = o == null ? 0 : o.color;
        background = o == null || o.background;
        opacity = o == null ? 56 : o.opacity;
        border = o != null && o.border;
        shadow = o == null || o.shadow;
        brackets = o != null && o.brackets;
        chroma = o != null && o.chroma;
    }

    // ------------------------------------------------------------------ color

    public static final int[] COLORS = {
        0xFFE6EDF3, 0xFF3EC5E8, 0xFF7C8CFF, 0xFF3DDC97, 0xFFF5B546, 0xFFFF6B8B, 0xFFB57CFF, 0xFFFFFFFF,
        0xFFFFD54A, 0xFFFF8A3D, 0xFFFF4D4D, 0xFF9AA4B0
    };

    /** Text color of this module (animated when chroma is on). */
    public int textColor() {
        if (chroma) {
            float hue = (System.currentTimeMillis() % 4000L) / 4000f;
            return 0xFF000000 | (java.awt.Color.HSBtoRGB(hue, 0.6f, 1f) & 0xFFFFFF);
        }
        return COLORS[Math.floorMod(color, COLORS.length)];
    }

    protected int bg() {
        return Gfx.alpha(0x101820, opacity * 255 / 100);
    }

    /** Green / yellow / red by thresholds (good when value is high unless lowIsGood). */
    public static int grade(double value, double good, double ok, boolean lowIsGood) {
        boolean g = lowIsGood ? value <= good : value >= good;
        boolean o = lowIsGood ? value <= ok : value >= ok;
        return g ? 0xFF3DDC97 : o ? 0xFFF5B546 : WARN;
    }

    // ------------------------------------------------------------------ place and size

    /** On-screen size including scale. */
    public int screenW() {
        return Math.round(Math.max(w, 10) * scale);
    }

    public int screenH() {
        return Math.round(Math.max(h, 10) * scale);
    }

    private static int from(int anchor, int off, int screen, int size) {
        int p = anchor == 0 ? off : anchor == 1 ? (screen - size) / 2 + off : screen - size - off;
        return Math.max(0, Math.min(Math.max(0, screen - size), p));
    }

    private static int nearest(int pos, int size, int screen) {
        int mid = pos + size / 2;
        return mid < screen / 3 ? 0 : mid > screen * 2 / 3 ? 2 : 1;
    }

    private static int offset(int anchor, int pos, int size, int screen) {
        return anchor == 0 ? pos : anchor == 1 ? pos - (screen - size) / 2 : screen - size - pos;
    }

    /** Works out x / y for this screen size; never outside the screen. */
    public void place(int sw, int sh) {
        if (unanchored && w > 0 && offX + screenW() <= sw && offY + screenH() <= sh) moveTo(offX, offY, sw, sh);
        x = from(anchorX, offX, sw, screenW());
        y = from(anchorY, offY, sh, screenH());
    }

    /** Puts the box at x / y and remembers the distance to the nearest edge or the center. */
    public void moveTo(int nx, int ny, int sw, int sh) {
        int bw = screenW();
        int bh = screenH();
        nx = Math.max(0, Math.min(Math.max(0, sw - bw), nx));
        ny = Math.max(0, Math.min(Math.max(0, sh - bh), ny));
        anchorX = nearest(nx, bw, sw);
        anchorY = nearest(ny, bh, sh);
        offX = offset(anchorX, nx, bw, sw);
        offY = offset(anchorY, ny, bh, sh);
        unanchored = false;
        x = nx;
        y = ny;
    }

    /** Just turned on: gets a free spot on the first frame with something to show. */
    private boolean fresh;

    /** On/off from the menu. A module nobody has moved yet must not land on top of another one. */
    public void toggle() {
        enabled = !enabled;
        fresh = enabled && anchorX == 0 && anchorY == 0 && offX == defX && offY == defY;
    }

    private boolean free(int nx, int ny) {
        for (HudModule o : Modules.ALL) {
            if (o == this || !o.active() || !o.hasHud() || o.w <= 0) continue;
            if (nx < o.x + o.screenW() + 2 && nx + screenW() + 2 > o.x && ny < o.y + o.screenH() + 2 && ny + screenH() + 2 > o.y) return false;
        }
        return true;
    }

    /** First free spot from the top: left column, right column, then the rest. */
    private void findSpot(int sw, int sh) {
        fresh = false;
        if (free(x, y)) return;
        int[] columns = {4, sw - screenW() - 4, sw / 4, sw / 2};
        for (int cx : columns) {
            // Not into the hotbar and the chat field at the bottom.
            for (int cy = 4; cy + screenH() < sh - 44; cy += 3) {
                if (cx >= 0 && free(cx, cy)) {
                    moveTo(cx, cy, sw, sh);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ state

    /** Marks the module as Normal-mode only (builder style, used in Modules). */
    public HudModule normal() {
        this.normalOnly = true;
        return this;
    }

    /** Not allowed on servers with strict rules (e.g. Hypixel bans reach display and auto-sprint). */
    public boolean restricted;

    public HudModule restricted() {
        this.restricted = true;
        return this;
    }

    /** True when the current server forbids this module. */
    public boolean blockedHere() {
        return restricted && Modules.onStrictServer;
    }

    /** Enabled by the player, allowed in the current performance mode and on the current server. */
    public boolean active() {
        return enabled && !(normalOnly && Modules.lightMode) && !blockedHere();
    }

    public Component name() {
        return Mc.tr("module.viento-hud." + id);
    }

    /** One sentence: what the module does. */
    public String about() {
        return Mc.str("about.viento-hud." + id);
    }

    /** False for modules without anything on screen (zoom, full brightness). */
    public boolean hasHud() {
        return true;
    }

    /** True when the module draws a single text box (brackets apply). */
    public boolean textBox() {
        return true;
    }

    public void tick(Minecraft mc) {
    }

    // ------------------------------------------------------------------ drawing

    /** Places and draws the module on the screen. */
    public final void show(Gfx g, Minecraft mc) {
        place(g.width(), g.height());
        draw(g, mc);
        if (fresh && w > 0) findSpot(g.width(), g.height());
    }

    /** Draws it at x / y with its scale. */
    public final void draw(Gfx g, Minecraft mc) {
        if (scale == 1.0f) {
            render(g, mc);
            return;
        }
        g.pushScaled(x, y, scale);
        render(g, mc);
        g.pop();
    }

    protected abstract void render(Gfx ctx, Minecraft mc);

    /** Nothing to show right now. */
    protected void nothing() {
        w = h = 0;
    }

    protected void backdrop(Gfx g, int bx, int by, int bw, int bh) {
        if (background && opacity > 0) g.panel(bx, by, bw, bh, bg());
        if (border) g.outline(bx, by, bw, bh, Gfx.alpha(textColor(), 0xB0));
    }

    /** Draws one line of text in the standard Viento box and records the size. */
    protected void box(Gfx g, Font f, String text) {
        box(g, f, text, textColor());
    }

    /** Same, with a value color (e.g. green / yellow / red FPS); chroma still wins. */
    protected void box(Gfx g, Font f, String text, int col) {
        if (brackets) text = "[" + text + "]";
        w = f.width(text) + 8;
        h = f.lineHeight + 6;
        backdrop(g, x, y, w, h);
        g.text(f, text, x + 4, y + 4, chroma ? textColor() : col, shadow);
    }

    /** Several lines in one box. */
    protected void lines(Gfx g, Font f, List<String> rows) {
        int width = 0;
        for (String r : rows) width = Math.max(width, f.width(brackets ? "[" + r + "]" : r));
        int lh = f.lineHeight + 2;
        w = width + 8;
        h = rows.size() * lh + 4;
        backdrop(g, x, y, w, h);
        for (int i = 0; i < rows.size(); i++) {
            g.text(f, brackets ? "[" + rows.get(i) + "]" : rows.get(i), x + 4, y + 3 + i * lh, textColor(), shadow);
        }
    }

    /** One picture with a text next to it (armor, items, cooldowns, effects). */
    protected static final class Cell {
        final net.minecraft.world.item.ItemStack item;
        /** Status effect id "namespace:name" when there is no item. */
        final String effect;
        final String text;
        final int color;

        Cell(net.minecraft.world.item.ItemStack item, String text, int color) {
            this.item = item;
            this.effect = null;
            this.text = text;
            this.color = color;
        }

        Cell(String effect, String text, int color) {
            this.item = null;
            this.effect = effect;
            this.text = text;
            this.color = color;
        }
    }

    /** Cells below or next to each other in one box. On the right side of the screen the pictures are at the right. */
    protected void cells(Gfx g, Font f, List<Cell> cells, boolean horizontal) {
        if (cells.isEmpty()) {
            nothing();
            return;
        }
        int textW = 0;
        int total = 0;
        for (Cell c : cells) {
            int tw = c.text.isEmpty() ? 0 : f.width(c.text) + 3;
            textW = Math.max(textW, tw);
            total += 16 + tw;
        }
        w = horizontal ? total + (cells.size() - 1) * 6 + 6 : 16 + textW + 6;
        h = horizontal ? 20 : cells.size() * 18 + 2;
        backdrop(g, x, y, w, h);
        boolean mirror = !horizontal && anchorX == 2;
        int cx = x + 3;
        int cy = y + 2;
        for (Cell c : cells) {
            int tw = c.text.isEmpty() ? 0 : f.width(c.text);
            int ix = mirror ? x + w - 19 : cx;
            int tx = mirror ? ix - 3 - tw : cx + 19;
            if (c.item != null) {
                g.item(c.item, ix, cy);
            } else {
                int colon = c.effect.indexOf(':');
                if (colon > 0) g.effect(c.effect.substring(0, colon), c.effect.substring(colon + 1), ix, cy, 16);
            }
            if (tw > 0) g.text(f, c.text, tx, cy + 4, chroma ? textColor() : c.color, shadow);
            if (horizontal) cx += 16 + (tw == 0 ? 0 : tw + 3) + 6;
            else cy += 18;
        }
    }
}
