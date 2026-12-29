package gg.viento.hud.screen;

import gg.viento.hud.Config;
import gg.viento.hud.HudModule;
import gg.viento.hud.Presets;
import gg.viento.hud.Servers;
import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import net.minecraft.client.gui.screens.Screen;

/** Ready-made layouts, share codes and undo. */
public class PresetScreen extends BaseScreen {
    /** Boxes in the small pictures: rows left, rows right. */
    private static final int[][] SKETCH = {{2, 1}, {5, 5}, {5, 4}, {8, 7}};
    private static final int GAP = 6;
    /** Width of the server pill without its text: padding and switch. */
    private static final int OWN_EXTRA = 30;
    /** Width of the server pill with the switch alone. */
    private static final int OWN_SWITCH = 24;
    private static final String[] BUTTONS = {"copy", "paste", "undo", "edit"};

    private final Screen parent;
    /** Result of the last click ("" = nothing yet). */
    private String message = "";
    private boolean failed;

    public PresetScreen(Screen parent) {
        super(Mc.tr("viento-hud.presets"));
        this.parent = parent;
    }

    private int pw() {
        return Math.min(width - 20, 360);
    }

    private int ph() {
        return Math.min(height - 20, 216);
    }

    private int px() {
        return (width - pw()) / 2;
    }

    private int py() {
        return (height - ph()) / 2;
    }

    private int cardW() {
        return (pw() - 16 - GAP) / 2;
    }

    private int cardH() {
        return (ph() - 28 - 44 - GAP) / 2;
    }

    private int cardX(int i) {
        return px() + 8 + (i % 2) * (cardW() + GAP);
    }

    private int cardY(int i) {
        return py() + 28 + (i / 2) * (cardH() + GAP);
    }

    private int buttonW() {
        return (pw() - 16 - 3 * 4) / 4;
    }

    private int buttonX(int i) {
        return px() + 8 + i * (buttonW() + 4);
    }

    private int buttonY() {
        return py() + ph() - 24;
    }

    /** Space between the title and the right edge of the panel. */
    private int ownSpace() {
        return pw() - 26 - font.width(getTitle().getString()) - 8 - 6;
    }

    /** "Only on this server", cut so that it never reaches the title, "" when only the switch fits. */
    private String ownLabel() {
        String full = Mc.str("viento-hud.server.own");
        int room = ownSpace() - OWN_EXTRA;
        if (font.width(full) <= room) return full;
        if (full.length() < 3 || room < font.width(full.substring(0, 3)) + 6) return "";
        return fit(full, room);
    }

    /** Width of the server pill, 0 when not even the switch fits. */
    private int ownW() {
        if (ownSpace() < OWN_SWITCH) return 0;
        String label = ownLabel();
        return label.isEmpty() ? OWN_SWITCH : font.width(label) + OWN_EXTRA;
    }

    private int ownX() {
        return px() + pw() - 6 - ownW();
    }

    /** Pill with a small switch at the right end of the title row. */
    private void drawOwn(Gfx g, int mouseX, int mouseY) {
        int w = ownW();
        if (!Servers.available() || w == 0) return;
        String label = ownLabel();
        int x = ownX();
        int y = py() + 6;
        g.panel(x, y, w, 16, 0x22FFFFFF);
        if (inside(mouseX, mouseY, x, y, w, 16)) g.panel(x, y, w, 16, 0x26FFFFFF);
        if (!label.isEmpty()) g.text(font, label, x + 6, y + 4, 0xFFFFFFFF, false);
        int sx = x + w - 20;
        g.panel(sx, y + 4, 16, 8, Servers.own() ? 0xFF2FA35F : 0x50FFFFFF);
        g.panel(Servers.own() ? sx + 9 : sx + 1, y + 5, 6, 6, 0xFFFFFFFF);
    }

    @Override
    protected void drawBehind(Gfx g, int mouseX, int mouseY) {
        g.panel(px(), py(), pw(), ph(), MenuStyle.solid());
        boolean back = inside(mouseX, mouseY, px() + 6, py() + 6, 16, 16);
        Icons.draw(g, "_back", px() + 8, py() + 8, 12, back ? 0xFFFFFFFF : 0xFFB4B8BE);
        g.text(font, getTitle(), px() + 26, py() + 10, 0xFFFFFFFF, false);
        drawOwn(g, mouseX, mouseY);
        for (int i = 0; i < Presets.IDS.length; i++) {
            int x = cardX(i);
            int y = cardY(i);
            boolean hover = inside(mouseX, mouseY, x, y, cardW(), cardH());
            g.panel(x, y, cardW(), cardH(), hover ? 0x40FFFFFF : 0x22FFFFFF);
            int sw = 46;
            int sh = Math.min(cardH() - 12, 40);
            int sy = y + (cardH() - sh) / 2;
            g.panel(x + 6, sy, sw, sh, 0xFF2B3A4A);
            for (int side = 0; side < 2; side++) {
                for (int r = 0; r < SKETCH[i][side] && 3 + r * 4 + 3 < sh; r++) {
                    int w = 8 + (r * 5 + side * 3) % 7;
                    g.fill(side == 0 ? x + 8 : x + 6 + sw - 2 - w, sy + 3 + r * 4, side == 0 ? x + 8 + w : x + 6 + sw - 2, sy + 5 + r * 4, HudModule.ACCENT);
                }
            }
            int tx = x + sw + 12;
            int tw = cardW() - sw - 16;
            g.text(font, Mc.str("viento-hud.preset." + Presets.IDS[i]), tx, sy + 2, 0xFFFFFFFF, false);
            int ty = sy + 14;
            for (String line : wrap(Mc.str("viento-hud.preset." + Presets.IDS[i] + ".about"), tw)) {
                if (ty + 9 > y + cardH()) break;
                g.text(font, line, tx, ty, HudModule.MUTED, false);
                ty += 9;
            }
        }
        String info = message.isEmpty() ? Mc.str("viento-hud.presets.info") : message;
        g.text(font, fit(info, pw() - 16), px() + 8, buttonY() - 13, message.isEmpty() ? HudModule.MUTED : failed ? HudModule.WARN : 0xFF3DDC97, false);
        for (int i = 0; i < BUTTONS.length; i++) {
            boolean off = i == 2 && Presets.undo == null;
            flat(g, Mc.str("viento-hud.presets." + BUTTONS[i]), buttonX(i), buttonY(), buttonW(), 16, off ? 0x18FFFFFF : 0x38FFFFFF, off ? 0xFF7D828A : 0xFFFFFFFF, mouseX, mouseY);
        }
    }

    /** Self-test: a point on the server pill. */
    public int[] ownSpot() {
        return new int[] {ownX() + ownW() / 2, py() + 14};
    }

    private void tell(String key, boolean bad) {
        say("viento-hud.presets." + key, bad);
    }

    private void say(String key, boolean bad) {
        message = Mc.str(key);
        failed = bad;
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        if (inside(mx, my, px() + 6, py() + 6, 16, 16)) {
            onClose();
            return true;
        }
        int ow = ownW();
        if (Servers.available() && ow > 0 && inside(mx, my, ownX(), py() + 6, ow, 16)) {
            if (Servers.own()) Servers.turnOff();
            else Servers.turnOn();
            say(Servers.own() ? "viento-hud.server.on" : "viento-hud.server.off", false);
            return true;
        }
        for (int i = 0; i < Presets.IDS.length; i++) {
            if (!inside(mx, my, cardX(i), cardY(i), cardW(), cardH())) continue;
            Presets.apply(Presets.IDS[i]);
            tell("applied", false);
            return true;
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (!inside(mx, my, buttonX(i), buttonY(), buttonW(), 16)) continue;
            switch (i) {
                case 0:
                    minecraft.keyboardHandler.setClipboard(Config.code());
                    tell("copied", false);
                    break;
                case 1:
                    boolean ok = Config.useCode(minecraft.keyboardHandler.getClipboard());
                    tell(ok ? "applied" : "badcode", !ok);
                    break;
                case 2:
                    if (Presets.undo != null) {
                        Presets.undo();
                        tell("undone", false);
                    }
                    break;
                default:
                    if (parent instanceof EditScreen) onClose();
                    else Mc.setScreen(minecraft, new EditScreen(this));
            }
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        Mc.setScreen(minecraft, parent);
    }
}
