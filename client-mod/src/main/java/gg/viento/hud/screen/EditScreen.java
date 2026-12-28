package gg.viento.hud.screen;

import gg.viento.hud.Config;
import gg.viento.hud.HudModule;
import gg.viento.hud.Modules;
import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/**
 * Moves the active HUD modules: drag (snaps to the edges, the center and other modules; Shift = free),
 * wheel = size, arrow keys = one pixel, right click = settings. Saved when the screen closes.
 */
public class EditScreen extends BaseScreen {
    private static final int SNAP = 4;
    private static final int MARGIN = 4;
    private static final int GUIDE = 0xFFFF5FA2;
    private static final int BAR_H = 18;

    private final Screen parent;
    private HudModule dragging;
    /** The one the arrow keys move. */
    private HudModule selected;
    private int grabX;
    private int grabY;
    /** Lines the dragged module is snapped to, -1 = none. */
    private int guideX = -1;
    private int guideY = -1;

    public EditScreen(Screen parent) {
        super(Mc.tr("viento-hud.menu.edit"));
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
        return font.width(Mc.str(BAR[i])) + 14;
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
        if (minecraft.player == null || minecraft.level == null) return;
        if (dragging != null) {
            g.fill(width / 2, 0, width / 2 + 1, height, 0x28FFFFFF);
            g.fill(0, height / 2, width, height / 2 + 1, 0x28FFFFFF);
        }
        HudModule hover = dragging != null ? dragging : at(mouseX, mouseY);
        HudModule.preview = true;
        try {
            for (HudModule m : shown()) {
                m.show(g, minecraft);
                int c = m == dragging || m == selected ? HudModule.ACCENT : m == hover ? 0xC0FFFFFF : 0x603EC5E8;
                g.outline(m.x - 1, m.y - 1, m.screenW() + 2, m.screenH() + 2, c);
                if (m == dragging || m == selected) g.outline(m.x - 2, m.y - 2, m.screenW() + 4, m.screenH() + 4, c);
            }
        } finally {
            HudModule.preview = false;
        }
        if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, GUIDE);
        if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, GUIDE);
        if (hover != null) {
            String s = hover.name().getString() + "  " + Math.round(hover.scale * 100) + "%";
            int w = font.width(s) + 8;
            int x = Math.max(2, Math.min(width - w - 2, hover.x));
            int y = hover.y >= 18 ? hover.y - 16 : hover.y + hover.screenH() + 4;
            g.panel(x, y, w, 13, 0xF0101820);
            g.text(font, s, x + 4, y + 3, HudModule.TEXT, false);
        }
        String hint = fit(Mc.str(shown().isEmpty() ? "viento-hud.edit.empty" : "viento-hud.edit.hint"), width - 20);
        g.panel((width - font.width(hint)) / 2 - 5, barY() + BAR_H + 6, font.width(hint) + 10, 14, 0x90101820);
        g.centeredText(font, hint, width / 2, barY() + BAR_H + 9, HudModule.TEXT);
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
                if (i == 0) Mc.setScreen(minecraft, new PresetScreen(this));
                else if (i == 1) gg.viento.hud.Presets.resetPlaces();
                else onClose();
                return true;
            }
        }
        HudModule m = at(mx, my);
        selected = m;
        if (m == null) return false;
        if (button == 1) {
            Mc.setScreen(minecraft, new ModuleSettingsScreen(this, m));
            return true;
        }
        if (button != 0) return false;
        dragging = m;
        grabX = (int) mx - m.x;
        grabY = (int) my - m.y;
        return true;
    }

    @Override
    protected boolean onDrag(double mx, double my) {
        if (dragging == null) return false;
        int nx = (int) mx - grabX;
        int ny = (int) my - grabY;
        guideX = guideY = -1;
        if (!Mc.shift(minecraft)) {
            List<Integer> xs = new ArrayList<>();
            List<Integer> ys = new ArrayList<>();
            xs.add(MARGIN);
            xs.add(width - MARGIN);
            ys.add(MARGIN);
            ys.add(height - MARGIN);
            for (HudModule o : shown()) {
                if (o == dragging) continue;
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
        dragging.moveTo(nx, ny, width, height);
        return true;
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
        dragging = null;
        guideX = guideY = -1;
        return false;
    }

    @Override
    protected boolean onScroll(double mx, double my, double vertical) {
        HudModule m = dragging != null ? dragging : at(mx, my);
        if (m == null || vertical == 0) return false;
        m.scale = Math.max(0.5f, Math.min(2f, Math.round((m.scale + (vertical > 0 ? 0.1f : -0.1f)) * 10) / 10f));
        m.moveTo(m.x, m.y, width, height);
        return true;
    }

    @Override
    protected boolean onKey(int key) {
        if (selected == null) return false;
        int dx = key == Mc.KEY_LEFT ? -1 : key == Mc.KEY_RIGHT ? 1 : 0;
        int dy = key == Mc.KEY_UP ? -1 : key == Mc.KEY_DOWN ? 1 : 0;
        if (dx == 0 && dy == 0) return false;
        selected.moveTo(selected.x + dx, selected.y + dy, width, height);
        return true;
    }

    @Override
    public void onClose() {
        Config.save();
        Mc.setScreen(minecraft, parent);
    }
}
