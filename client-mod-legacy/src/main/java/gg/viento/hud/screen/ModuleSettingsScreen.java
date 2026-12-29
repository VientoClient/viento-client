package gg.viento.hud.screen;

import gg.viento.hud.Config;
import gg.viento.hud.HudModule;
import gg.viento.hud.Modules;
import gg.viento.hud.Opt;
import gg.viento.hud.Zones;
import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiScreen;

/** Settings of one module: rows at the left, a live preview and actions at the right. */
public class ModuleSettingsScreen extends BaseScreen {
    private static final int ROW = 18;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFC9CDD2;
    private static final int ON = 0xFF2FA35F;
    private static final int OFF = 0xFF4A5058;
    private static final int PREVIEW_H = 84;

    private final GuiScreen parent;
    private final HudModule m;
    private final List<Row> rows = new ArrayList<>();
    private int scroll;
    private Row dragging;
    private boolean copied;

    public ModuleSettingsScreen(GuiScreen parent, HudModule m) {
        this.parent = parent;
        this.m = m;
    }

    // ------------------------------------------------------------------ rows

    /** One line: label at the left, control at the right. */
    private abstract class Row {
        final String label;

        Row(String label) {
            this.label = label;
        }

        /** Width of the control (its right edge is the right edge of the row). */
        abstract int size();

        abstract void draw(Gfx g, int x, int y, int mouseX, int mouseY);

        /** px = position inside the control. */
        abstract void click(double px, int button);

        void drag(double px) {
        }
    }

    private final class Header extends Row {
        Header(String label) { super(label); }
        int size() { return 0; }
        void draw(Gfx g, int x, int y, int mouseX, int mouseY) { }
        void click(double px, int button) { }
    }

    private final class Switch extends Row {
        final BooleanSupplier get;
        final Runnable flip;
        Switch(String label, BooleanSupplier get, Runnable flip) {
            super(label);
            this.get = get;
            this.flip = flip;
        }
        int size() { return 22; }
        void draw(Gfx g, int x, int y, int mouseX, int mouseY) {
            boolean on = get.getAsBoolean();
            g.panel(x, y + 4, 22, 10, on ? ON : OFF);
            g.panel(on ? x + 13 : x + 1, y + 5, 8, 8, WHITE);
        }
        void click(double px, int button) { flip.run(); }
    }

    private final class Pick extends Row {
        final Supplier<String> text;
        final IntConsumer step;
        Pick(String label, Supplier<String> text, IntConsumer step) {
            super(label);
            this.text = text;
            this.step = step;
        }
        int size() { return 104; }
        void draw(Gfx g, int x, int y, int mouseX, int mouseY) {
            boolean in = inside(mouseX, mouseY, x, y + 2, size(), 14);
            g.panel(x, y + 2, size(), 14, 0x40000000);
            g.text("<", x + 5, y + 5, in && mouseX < x + size() / 2 ? WHITE : GREY, false);
            g.text(">", x + size() - 10, y + 5, in && mouseX >= x + size() / 2 ? WHITE : GREY, false);
            g.centeredText(fit(text.get(), size() - 28), x + size() / 2, y + 5, WHITE);
        }
        void click(double px, int button) { step.accept(button == 1 || px < size() / 2.0 ? -1 : 1); }
    }

    private final class Slider extends Row {
        final DoubleSupplier part;
        final DoubleConsumer set;
        final Supplier<String> text;
        Slider(String label, DoubleSupplier part, DoubleConsumer set, Supplier<String> text) {
            super(label);
            this.part = part;
            this.set = set;
            this.text = text;
        }
        int size() { return 104; }
        void draw(Gfx g, int x, int y, int mouseX, int mouseY) {
            int track = size() - 34;
            int knob = (int) Math.round(part.getAsDouble() * (track - 6));
            g.panel(x, y + 7, track, 4, 0x60000000);
            g.panel(x, y + 7, knob + 3, 4, HudModule.ACCENT);
            g.panel(x + knob, y + 4, 6, 10, WHITE);
            String s = text.get();
            g.text(s, x + size() - Gfx.textWidth(s), y + 5, WHITE, false);
        }
        void click(double px, int button) { drag(px); }
        @Override void drag(double px) {
            set.accept(Math.max(0, Math.min(1, (px - 3) / (size() - 34 - 6))));
        }
    }

    /** Color squares; the last one is the rainbow. */
    private final class Colors extends Row {
        private static final int BOX = 11;
        Colors(String label) { super(label); }
        int size() { return (HudModule.COLORS.length + 1) * BOX; }
        void draw(Gfx g, int x, int y, int mouseX, int mouseY) {
            for (int i = 0; i <= HudModule.COLORS.length; i++) {
                boolean rainbow = i == HudModule.COLORS.length;
                boolean chosen = rainbow ? m.chroma : !m.chroma && m.color == i;
                int bx = x + i * BOX;
                if (chosen) g.panel(bx, y + 3, BOX, BOX + 1, WHITE);
                if (rainbow) {
                    for (int k = 0; k < 7; k++) g.fill(bx + 2 + k, y + 5, bx + 3 + k, y + 13, 0xFF000000 | java.awt.Color.HSBtoRGB(k / 7f, 0.7f, 1f));
                } else {
                    g.fill(bx + 2, y + 5, bx + BOX - 2, y + 13, HudModule.COLORS[i]);
                }
            }
        }
        void click(double px, int button) {
            int i = (int) (px / BOX);
            m.chroma = i >= HudModule.COLORS.length;
            if (!m.chroma) m.color = Math.max(0, i);
        }
    }

    private static String t(String key) {
        return Mc.str("viento-hud." + key);
    }

    private void build() {
        rows.clear();
        if (!m.opts.isEmpty() || m.zone != null) {
            if (m.hasHud()) rows.add(new Header(t("set.options")));
            if (m.zone != null) {
                rows.add(new Pick(t("set.zone"), () -> m.zone.isEmpty() ? t("set.zone.local") : Zones.city(m.zone), d -> m.zone = Zones.next(m.zone, d)));
            }
            for (Opt o : m.opts) {
                String label = Mc.str(o.labelKey());
                if (o instanceof Opt.Bool) {
                    Opt.Bool b = (Opt.Bool) o;
                    rows.add(new Switch(label, () -> b.v, b::toggle));
                } else if (o instanceof Opt.Choice) {
                    Opt.Choice c = (Opt.Choice) o;
                    rows.add(new Pick(label, () -> Mc.str(c.valueKey()), c::next));
                } else {
                    Opt.Num n = (Opt.Num) o;
                    rows.add(new Slider(label, n::part, n::setPart, n::valueText));
                }
            }
        }
        if (m.hasHud()) {
            rows.add(new Header(t("set.look")));
            rows.add(new Slider(t("set.scale"), () -> (m.scale - 0.5) / 1.5, p -> {
                m.scale = Math.round((0.5 + p * 1.5) * 20) / 20f;
            }, () -> Math.round(m.scale * 100) + "%"));
            rows.add(new Colors(t("set.color")));
            rows.add(new Switch(t("set.background"), () -> m.background, () -> m.background = !m.background));
            if (m.background) {
                rows.add(new Slider(t("set.opacity"), () -> m.opacity / 100.0, p -> m.opacity = (int) Math.round(p * 20) * 5, () -> m.opacity + "%"));
            }
            rows.add(new Switch(t("set.border"), () -> m.border, () -> m.border = !m.border));
            rows.add(new Switch(t("set.shadow"), () -> m.shadow, () -> m.shadow = !m.shadow));
            if (m.textBox()) rows.add(new Switch(t("set.brackets"), () -> m.brackets, () -> m.brackets = !m.brackets));
        }
    }

    // ------------------------------------------------------------------ sizes

    private int pw() {
        return Math.min(width - 20, 440);
    }

    private int ph() {
        return Math.min(height - 20, 256);
    }

    private int px() {
        return (width - pw()) / 2;
    }

    private int py() {
        return (height - ph()) / 2;
    }

    private int sideW() {
        return 128;
    }

    private int sideX() {
        return px() + pw() - sideW() - 8;
    }

    private int listX() {
        return px() + 10;
    }

    private int listW() {
        return pw() - sideW() - 34;
    }

    private int top() {
        return py() + 30;
    }

    private int bottom() {
        return py() + ph() - 8;
    }

    private int maxScroll() {
        return Math.max(0, rows.size() * ROW - (bottom() - top()));
    }

    /** Buttons under the preview, in order; "" = not for this module. */
    private String[] actions() {
        return new String[] {m.hasHud() ? "set.move" : "", m.hasHud() ? copied ? "set.applied" : "set.applyall" : "", rows.isEmpty() ? "" : "set.reset"};
    }

    private int actionY(int i) {
        return top() + PREVIEW_H + 6 + i * 20;
    }

    @Override
    public void initGui() {
        build();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void drawBehind(Gfx g, int mouseX, int mouseY) {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        g.panel(px(), py(), pw(), ph(), MenuStyle.solid());
        boolean back = inside(mouseX, mouseY, px() + 6, py() + 7, 16, 16);
        Icons.draw(g, "_back", px() + 8, py() + 9, 12, back ? WHITE : GREY);
        Icons.draw(g, m.id, px() + 28, py() + 7, 16, HudModule.ACCENT);
        g.text(fit(m.name(), pw() - 130), px() + 50, py() + 11, WHITE, false);
        boolean locked = m.normalOnly && Modules.lightMode || m.blockedHere();
        String state = t(m.blockedHere() ? "server_blocked" : locked ? "locked" : m.enabled ? "on" : "off");
        g.panel(px() + pw() - 76, py() + 7, 68, 16, locked ? 0xFF55595F : m.enabled ? ON : 0xFFB8384E);
        g.centeredText(fit(state, 64), px() + pw() - 42, py() + 11, WHITE);
        g.fill(px() + 8, py() + 27, px() + pw() - 8, py() + 28, 0x22FFFFFF);

        if (rows.isEmpty()) g.text(t("set.none"), listX(), top() + 6, HudModule.MUTED, false);
        g.enableScissor(listX() - 4, top(), listX() + listW() + 4, bottom());
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = top() + i * ROW - scroll;
            if (y + ROW < top() || y > bottom()) continue;
            if (r instanceof Header) {
                g.text(r.label, listX(), y + 6, HudModule.ACCENT, false);
                g.fill(listX() + Gfx.textWidth(r.label) + 6, y + 10, listX() + listW(), y + 11, 0x303EC5E8);
                continue;
            }
            if (mouseY >= top() && mouseY < bottom() && inside(mouseX, mouseY, listX() - 4, y, listW() + 8, ROW)) g.panel(listX() - 4, y, listW() + 8, ROW, 0x14FFFFFF);
            g.text(fit(r.label, listW() - r.size() - 6), listX(), y + 5, GREY, false);
            r.draw(g, listX() + listW() - r.size(), y, mouseX, mouseY);
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            int track = bottom() - top();
            int bar = Math.max(16, track * track / (rows.size() * ROW));
            int y = top() + (track - bar) * scroll / maxScroll();
            g.fill(listX() + listW() + 7, y, listX() + listW() + 9, y + bar, 0x80FFFFFF);
        }
        drawSide(g, mouseX, mouseY);
    }

    private void drawSide(Gfx g, int mouseX, int mouseY) {
        int x = sideX();
        g.panel(x, top(), sideW(), PREVIEW_H, 0xFF5B8A5F);
        g.panel(x, top(), sideW(), PREVIEW_H / 2, 0xFF7FB0E0);
        if (Mc.inWorld()) {
            g.enableScissor(x, top(), x + sideW(), top() + PREVIEW_H);
            try {
                if (m == Modules.CROSSHAIR) {
                    Modules.CROSSHAIR.draw(g, x + sideW() / 2, top() + PREVIEW_H / 2);
                } else if (m.hasHud()) {
                    int ox = m.x;
                    int oy = m.y;
                    HudModule.preview = true;
                    try {
                        m.x = x + Math.max(3, (sideW() - m.screenW()) / 2);
                        m.y = top() + Math.max(3, (PREVIEW_H - m.screenH()) / 2);
                        m.draw(g);
                    } finally {
                        HudModule.preview = false;
                        m.x = ox;
                        m.y = oy;
                    }
                } else {
                    Icons.draw(g, m.id, x + sideW() / 2 - 16, top() + PREVIEW_H / 2 - 16, 32, WHITE);
                }
            } finally {
                g.disableScissor();
            }
        }
        String[] actions = actions();
        for (int i = 0; i < actions.length; i++) {
            if (actions[i].isEmpty()) continue;
            flat(g, t(actions[i]), x, actionY(i), sideW(), 16, 0x38FFFFFF, WHITE, mouseX, mouseY);
        }
        // What the module does, in the room that is left.
        int ty = actionY(actions.length) + 2;
        for (String line : wrap(m.about(), sideW())) {
            if (ty + 9 > bottom()) break;
            g.text(line, x, ty, HudModule.MUTED, false);
            ty += 10;
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button > 1) return false;
        if (inside(mx, my, px() + 6, py() + 7, 16, 16)) {
            onClose();
            return true;
        }
        if (inside(mx, my, px() + pw() - 76, py() + 7, 68, 16)) {
            if (!(m.normalOnly && Modules.lightMode) && !m.blockedHere()) {
                m.toggle();
                Config.save();
            }
            return true;
        }
        String[] actions = actions();
        for (int i = 0; i < actions.length; i++) {
            if (actions[i].isEmpty() || !inside(mx, my, sideX(), actionY(i), sideW(), 16)) continue;
            if (i == 0) {
                m.enabled = true;
                if (parent instanceof EditScreen) onClose();
                else Mc.setScreen(new EditScreen(this));
            } else if (i == 1) {
                for (HudModule o : Modules.ALL) {
                    if (o != m) o.copyLook(m);
                }
                copied = true;
                Config.save();
            } else {
                m.resetSettings();
                build();
                Config.save();
            }
            return true;
        }
        if (my < top() || my >= bottom()) return false;
        int i = (int) ((my - top() + scroll) / ROW);
        if (i < 0 || i >= rows.size() || mx < listX() - 4 || mx >= listX() + listW() + 4) return false;
        Row r = rows.get(i);
        double at = mx - (listX() + listW() - r.size());
        // A switch also reacts to its label, the others only to the control itself.
        if (r instanceof Header || at < 0 && !(r instanceof Switch)) return false;
        r.click(at, button);
        copied = false;
        if (r instanceof Slider) dragging = r;
        else {
            build(); // some rows only exist while a switch is on
            Config.save();
        }
        return true;
    }

    @Override
    protected boolean onDrag(double mx, double my) {
        if (dragging == null) return false;
        dragging.drag(mx - (listX() + listW() - dragging.size()));
        return true;
    }

    @Override
    protected boolean onRelease() {
        if (dragging != null) {
            dragging = null;
            Config.save();
        }
        return false;
    }

    @Override
    protected boolean onScroll(double mx, double my, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(vertical) * ROW));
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
