package gg.viento.hud.screen;

import gg.viento.hud.Config;
import gg.viento.hud.HudModule;
import gg.viento.hud.Modules;
import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * Moves the active HUD modules: drag (snaps to the edges, the center and other modules; Shift = free),
 * wheel = size, arrow keys = one pixel, right click = settings. Saved when a change finishes or the screen closes.
 * Several boxes (rectangle on empty space, Ctrl + click) move and resize together.
 */
public class EditScreen extends BaseScreen {
    private static final int SNAP = 4;
    private static final int MARGIN = 4;
    private static final int GUIDE = 0xFFFF5FA2;
    private static final int BAR_H = 18;

    private final GuiScreen parent;
    private HudModule dragging;
    /** What the arrow keys, the wheel and dragging act on. */
    private final Set<HudModule> selected = new LinkedHashSet<>();
    /** A Ctrl click on a selected box takes it out, unless it turns into a drag. */
    private HudModule unpick;
    private boolean moved;
    /** Selection rectangle: on while the button is down on empty space. */
    private boolean banding;
    private final Set<HudModule> bandBase = new LinkedHashSet<>();
    private int bandX;
    private int bandY;
    private int bandX2;
    private int bandY2;
    private int grabX;
    private int grabY;
    /** Lines the dragged module is snapped to, -1 = none. */
    private int guideX = -1;
    private int guideY = -1;

    public EditScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    protected boolean dimmed() {
        return false;
    }

    private static List<HudModule> shown() {
        List<HudModule> out = new ArrayList<>();
        for (HudModule m : Modules.ALL) {
            if (m.active() && m.hasHud()) out.add(m);
        }
        return out;
    }

    private HudModule at(double mx, double my) {
        List<HudModule> all = shown();
        for (int i = all.size() - 1; i >= 0; i--) {
            HudModule m = all.get(i);
            if (inside(mx, my, m.x, m.y, m.screenW(), m.screenH())) return m;
        }
        return null;
    }

    // ------------------------------------------------------------------ bar at the bottom

    private static final String[] BAR = {"viento-hud.presets", "viento-hud.edit.reset", "viento-hud.set.done"};

    private int barW(int i) {
        return Gfx.textWidth(Mc.str(BAR[i])) + 14;
    }

    private int barX(int i) {
        int total = (BAR.length - 1) * 4;
        for (int k = 0; k < BAR.length; k++) total += barW(k);
        int x = (width - total) / 2;
        for (int k = 0; k < i; k++) x += barW(k) + 4;
        return x;
    }

    private int barY() {
        return height - 48;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void drawBehind(Gfx g, int mouseX, int mouseY) {
        g.fill(0, 0, width, height, 0x60000000);
        if (!Mc.inWorld()) return;
        if (dragging != null) {
            g.fill(width / 2, 0, width / 2 + 1, height, 0x28FFFFFF);
            g.fill(0, height / 2, width, height / 2 + 1, 0x28FFFFFF);
        }
        HudModule hover = dragging != null ? dragging : at(mouseX, mouseY);
        HudModule.preview = true;
        try {
            for (HudModule m : shown()) {
                m.show(g);
                int c = selected.contains(m) ? HudModule.ACCENT : m == hover ? 0xC0FFFFFF : 0x603EC5E8;
                g.outline(m.x - 1, m.y - 1, m.screenW() + 2, m.screenH() + 2, c);
                if (selected.contains(m)) g.outline(m.x - 2, m.y - 2, m.screenW() + 4, m.screenH() + 4, c);
            }
        } finally {
            HudModule.preview = false;
        }
        if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, GUIDE);
        if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, GUIDE);
        if (hover != null) {
            String s = hover.name() + "  " + Math.round(hover.scale * 100) + "%";
            int w = Gfx.textWidth(s) + 8;
            int x = Math.max(2, Math.min(width - w - 2, hover.x));
            int y = hover.y >= 18 ? hover.y - 16 : hover.y + hover.screenH() + 4;
            g.panel(x, y, w, 13, 0xF0101820);
            g.text(s, x + 4, y + 3, HudModule.TEXT, false);
        }
        String hint = fit(Mc.str(shown().isEmpty() ? "viento-hud.edit.empty" : "viento-hud.edit.hint"), width - 20);
        g.panel((width - Gfx.textWidth(hint)) / 2 - 5, barY() + BAR_H + 6, Gfx.textWidth(hint) + 10, 14, 0x90101820);
        g.centeredText(hint, width / 2, barY() + BAR_H + 9, HudModule.TEXT);
        int below = barY() + BAR_H + 20;
        if (!shown().isEmpty() && below + 10 <= height) {
            selected.retainAll(shown());
            int count = selected.size();
            String more = fit(count >= 2 ? Mc.str("viento-hud.edit.count", count) : Mc.str("viento-hud.edit.hint2"), width - 20);
            g.panel((width - Gfx.textWidth(more)) / 2 - 5, below, Gfx.textWidth(more) + 10, 10, 0x90101820);
            g.centeredText(more, width / 2, below + 1, HudModule.TEXT);
        }
        if (banding) {
            int x = Math.min(bandX, bandX2);
            int y = Math.min(bandY, bandY2);
            int w = Math.abs(bandX2 - bandX) + 1;
            int h = Math.abs(bandY2 - bandY) + 1;
            g.fill(x, y, x + w, y + h, 0x203EC5E8);
            g.outline(x, y, w, h, HudModule.ACCENT);
        }
        for (int i = 0; i < BAR.length; i++) {
            boolean done = i == BAR.length - 1;
            flat(g, Mc.str(BAR[i]), barX(i), barY(), barW(i), BAR_H, done ? 0xFF2FA35F : 0xE0202A35, 0xFFFFFFFF, mouseX, mouseY);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button == 0) {
            for (int i = 0; i < BAR.length; i++) {
                if (!inside(mx, my, barX(i), barY(), barW(i), BAR_H)) continue;
                if (i == 0) Mc.setScreen(new PresetScreen(this));
                else if (i == 1) gg.viento.hud.Presets.resetPlaces();
                else onClose();
                return true;
            }
        }
        // Modules that were switched off or are blocked on this server are no longer selected.
        selected.retainAll(shown());
        HudModule m = at(mx, my);
        if (m == null) {
            if (button != 0) return false;
            bandBase.clear();
            if (isCtrlKeyDown()) bandBase.addAll(selected);
            selected.clear();
            selected.addAll(bandBase);
            banding = true;
            bandX = bandX2 = (int) mx;
            bandY = bandY2 = (int) my;
            return true;
        }
        if (button == 1) {
            Mc.setScreen(new ModuleSettingsScreen(this, m));
            return true;
        }
        if (button != 0) return false;
        unpick = null;
        moved = false;
        if (isCtrlKeyDown()) {
            if (!selected.add(m)) unpick = m;
        } else if (!selected.contains(m)) {
            selected.clear();
            selected.add(m);
        }
        dragging = m;
        grabX = (int) mx - m.x;
        grabY = (int) my - m.y;
        return true;
    }

    @Override
    protected boolean onDrag(double mx, double my) {
        selected.retainAll(shown());
        if (banding) {
            bandBase.retainAll(shown());
            bandX2 = (int) mx;
            bandY2 = (int) my;
            band();
            return true;
        }
        if (dragging == null || !selected.contains(dragging)) return false;
        int nx = (int) mx - grabX;
        int ny = (int) my - grabY;
        guideX = guideY = -1;
        if (!isShiftKeyDown()) {
            List<Integer> xs = new ArrayList<>();
            List<Integer> ys = new ArrayList<>();
            xs.add(MARGIN);
            xs.add(width - MARGIN);
            ys.add(MARGIN);
            ys.add(height - MARGIN);
            for (HudModule o : shown()) {
                if (o == dragging || selected.contains(o)) continue;
                xs.add(o.x);
                xs.add(o.x + o.screenW());
                ys.add(o.y);
                ys.add(o.y + o.screenH());
                // A small gap when boxes are put next to or below each other.
                ys.add(o.y + o.screenH() + 3);
                ys.add(o.y - 3);
            }
            int[] sx = snap(nx, dragging.screenW(), width / 2, xs);
            int[] sy = snap(ny, dragging.screenH(), height / 2, ys);
            nx = sx[0];
            guideX = sx[1];
            ny = sy[0];
            guideY = sy[1];
        }
        int dx = nx - dragging.x;
        int dy = ny - dragging.y;
        if (dx != 0 || dy != 0) {
            unpick = null;
            moved = true;
        }
        moveSelected(dx, dy);
        return true;
    }

    /** Selects what the rectangle touches, on top of what Ctrl kept. */
    private void band() {
        selected.clear();
        selected.addAll(bandBase);
        for (HudModule m : shown()) {
            if (Math.min(bandX, bandX2) < m.x + m.screenW() && Math.max(bandX, bandX2) >= m.x
                    && Math.min(bandY, bandY2) < m.y + m.screenH() && Math.max(bandY, bandY2) >= m.y) {
                selected.add(m);
            }
        }
    }

    /** Moves all selected boxes by the same step, limited so that each of them stays on the screen. */
    private void moveSelected(int dx, int dy) {
        int left = Integer.MIN_VALUE;
        int top = Integer.MIN_VALUE;
        int right = Integer.MAX_VALUE;
        int bottom = Integer.MAX_VALUE;
        for (HudModule m : selected) {
            left = Math.max(left, -m.x);
            top = Math.max(top, -m.y);
            right = Math.min(right, width - m.screenW() - m.x);
            bottom = Math.min(bottom, height - m.screenH() - m.y);
        }
        int cx = Math.max(left, Math.min(Math.max(left, right), dx));
        int cy = Math.max(top, Math.min(Math.max(top, bottom), dy));
        if (cx != dx) guideX = -1;
        if (cy != dy) guideY = -1;
        for (HudModule m : selected) m.moveTo(m.x + cx, m.y + cy, width, height);
    }

    /** {new position, line it sits on or -1}: left edge, right edge or middle on the nearest line. */
    static int[] snap(int pos, int size, int center, List<Integer> lines) {
        int best = SNAP + 1;
        int to = pos;
        int line = -1;
        for (int l : lines) {
            int left = l - pos;
            int right = l - (pos + size);
            int d = Math.abs(left) <= Math.abs(right) ? left : right;
            if (Math.abs(d) < best) {
                best = Math.abs(d);
                to = pos + d;
                line = l;
            }
        }
        int d = center - (pos + size / 2);
        if (Math.abs(d) < best) return new int[] {pos + d, center};
        return new int[] {to, line};
    }

    @Override
    protected boolean onRelease() {
        if (unpick != null) selected.remove(unpick);
        unpick = null;
        if (moved) Config.save();
        moved = false;
        banding = false;
        dragging = null;
        guideX = guideY = -1;
        return false;
    }

    @Override
    protected boolean onScroll(double mx, double my, double vertical) {
        selected.retainAll(shown());
        HudModule m = dragging != null && selected.contains(dragging) ? dragging : at(mx, my);
        if (m == null || vertical == 0) return false;
        if (selected.contains(m)) {
            for (HudModule o : selected) resize(o, vertical > 0);
        } else {
            resize(m, vertical > 0);
        }
        Config.save();
        return true;
    }

    private void resize(HudModule m, boolean bigger) {
        m.scale = Math.max(0.5f, Math.min(2f, Math.round((m.scale + (bigger ? 0.1f : -0.1f)) * 10) / 10f));
        m.moveTo(m.x, m.y, width, height);
    }

    @Override
    protected boolean onKey(int key) {
        selected.retainAll(shown());
        if (selected.isEmpty()) return false;
        int dx = key == Keyboard.KEY_LEFT ? -1 : key == Keyboard.KEY_RIGHT ? 1 : 0;
        int dy = key == Keyboard.KEY_UP ? -1 : key == Keyboard.KEY_DOWN ? 1 : 0;
        if (dx == 0 && dy == 0) return false;
        moveSelected(dx, dy);
        Config.save();
        return true;
    }

    /** Also when the game replaces the screen itself (kicked, quitting): nothing may be lost. */
    @Override
    public void onGuiClosed() {
        Config.save();
        super.onGuiClosed();
    }

    @Override
    public void onClose() {
        Config.save();
        Mc.setScreen(parent);
    }
}
