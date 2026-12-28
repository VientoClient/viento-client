package gg.viento.hud.screen;

import gg.viento.hud.Config;
import gg.viento.hud.HudModule;
import gg.viento.hud.Modules;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Module menu (Right Shift): glass panel, category side bar, search box and module cards
 * with a line icon, the name and an on/off bar. Gear or right-click opens style settings.
 * Look (glass / clear / dark), color tint and size are chosen in the side bar (MenuStyle).
 */
public class MenuScreen extends BaseScreen {
    private static final String DISCORD = "https://discord.gg/wqxzdGCrwm";
    private static final String[] TABS = {"all", "on", "hud", "pvp", "util"};
    private static final int GAP = 5;
    private static final int BAR_W = 3;

    private static final int LINE = 0x33FFFFFF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFB4B8BE;
    private static final int DIM = 0xFF7D828A;
    private static final int ON = 0xFF2FA35F;
    private static final int ON_HOVER = 0xFF39B96D;
    private static final int OFF = 0xFF9E3348;
    private static final int OFF_HOVER = 0xFFBE4058;
    private static final int LOCK = 0xFF55595F;
    private static final int DISCORD_COLOR = 0x905865F2;

    private static final String LOGO = "textures/gui/logo.png";

    private static String lastTab = "all";
    private static String lastQuery = "";

    private final Screen parent;
    private String tab = lastTab;
    private int scroll;
    private boolean draggingBar;
    private double dragOffset;
    /** Module under the mouse: its description takes the place of the hint. */
    private HudModule hovered;
    private EditBox search;

    public MenuScreen(Screen parent) {
        super(Mc.tr("viento-hud.menu.title"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ sizes (compact / large)

    private int sideW() {
        return MenuStyle.large ? 104 : 92;
    }

    private int cardMinW() {
        return MenuStyle.large ? 104 : 82;
    }

    private int cardH() {
        return MenuStyle.large ? 82 : 64;
    }

    private int iconSize() {
        return MenuStyle.large ? 24 : 18;
    }

    private int pw() {
        return Math.min(width - 20, MenuStyle.large ? 540 : 440);
    }

    private int ph() {
        return Math.min(height - 20, MenuStyle.large ? 310 : 256);
    }

    private int px() {
        return (width - pw()) / 2;
    }

    private int py() {
        return (height - ph()) / 2;
    }

    private int contentX() {
        return px() + sideW() + 8;
    }

    /** Card area width (leaves room for the scroll bar). */
    private int contentW() {
        return pw() - sideW() - 16 - BAR_W - 4;
    }

    private int gridTop() {
        return py() + 30;
    }

    private int gridBottom() {
        return py() + ph() - 18;
    }

    private int barX() {
        return contentX() + contentW() + 4;
    }

    private int cols() {
        return Math.max(1, (contentW() + GAP) / (cardMinW() + GAP));
    }

    private int cardW() {
        return (contentW() - (cols() - 1) * GAP) / cols();
    }

    /** Self-test: middle of the first card. */
    public int[] firstCard() {
        return new int[] {contentX() + cardW() / 2, gridTop() + cardH() / 2};
    }

    private List<HudModule> visible() {
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        return Modules.ALL.stream()
                .filter(m -> inTab(m, tab))
                .filter(m -> q.isEmpty()
                        || m.name().getString().toLowerCase(Locale.ROOT).contains(q)
                        || m.id.contains(q)
                        || m.about().toLowerCase(Locale.ROOT).contains(q))
                .collect(Collectors.toList());
    }

    private int maxScroll() {
        int rows = (visible().size() + cols() - 1) / cols();
        return Math.max(0, rows * (cardH() + GAP) - GAP - (gridBottom() - gridTop()));
    }

    /** Scroll bar thumb: {y, height}. */
    private int[] thumb() {
        int trackH = gridBottom() - gridTop();
        int max = maxScroll();
        int barH = Math.max(18, trackH * trackH / (trackH + max));
        int barY = gridTop() + (max == 0 ? 0 : (trackH - barH) * scroll / max);
        return new int[] {barY, barH};
    }

    private boolean locked(HudModule m) {
        return (m.normalOnly && Modules.lightMode) || m.blockedHere();
    }

    private int tabY(int i) {
        return py() + 38 + i * 18;
    }

    /** Side bar buttons from the bottom: 0 = Edit HUD, 1 = ready-made layouts, 2 = Discord, 3 = color tone. */
    private int sideBtnY(int i) {
        return py() + ph() - 24 - i * 18;
    }

    @Override
    protected void init() {
        search = new EditBox(font, contentX() + 14, py() + 9, contentW() - 18, 12, Mc.tr("viento-hud.search"));
        search.setBordered(false);
        search.setTextColor(WHITE);
        search.setMaxLength(32);
        search.setValue(lastQuery);
        search.setResponder(s -> {
            lastQuery = s;
            scroll = 0;
        });
        addField(search); // type right away to search
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void drawBehind(Gfx g, int mouseX, int mouseY) {
        int px = px(), py = py(), pw = pw(), ph = ph(), sw = sideW();
        scroll = Math.max(0, Math.min(scroll, maxScroll()));

        // panel + side bar
        g.panel(px, py, pw, ph, MenuStyle.panel());
        g.frame(px, py, pw, ph, LINE);
        g.fill(px + 1, py + 1, px + sw, py + ph - 1, MenuStyle.side());
        g.fill(px + sw, py + 1, px + sw + 1, py + ph - 1, LINE);

        // brand
        g.texture(LOGO, px + 7, py + 9, 15, 15, 0, 0, 64, 64, 64, 64, WHITE);
        g.text(font, Mc.lit("Viento").withStyle(net.minecraft.ChatFormatting.BOLD), px + 28, py + 8, WHITE, false);
        g.text(font, Mc.tr(Modules.lightMode ? "viento-hud.mode.light.short" : "viento-hud.mode.normal.short"),
                px + 28, py + 18, DIM, false);

        // categories
        for (int i = 0; i < TABS.length; i++) {
            int ty = tabY(i);
            boolean active = TABS[i].equals(tab);
            boolean hover = inside(mouseX, mouseY, px + 5, ty, sw - 10, 16);
            if (active) {
                g.panel(px + 5, ty, sw - 10, 16, 0x403EC5E8);
                g.fill(px + 5, ty + 3, px + 7, ty + 13, HudModule.ACCENT);
            } else if (hover) {
                g.panel(px + 5, ty, sw - 10, 16, 0x1AFFFFFF);
            }
            g.text(font, Mc.tr("viento-hud.tab." + TABS[i]), px + 10, ty + 4, active ? WHITE : GREY, false);
            String count = String.valueOf(countIn(TABS[i]));
            g.text(font, count, px + sw - 10 - font.width(count), ty + 4, active ? HudModule.ACCENT : DIM, false);
        }

        // side bar buttons (bottom up)
        sideButton(g, 3, tintLabel(), 0x22FFFFFF, WHITE, mouseX, mouseY);
        sideButton(g, 2, Mc.str("viento-hud.menu.discord"), DISCORD_COLOR, WHITE, mouseX, mouseY);
        sideButton(g, 1, Mc.str("viento-hud.presets"), 0x33FFFFFF, WHITE, mouseX, mouseY);
        sideButton(g, 0, Mc.str("viento-hud.menu.edit"), HudModule.ACCENT, 0xFF0A0E13, mouseX, mouseY);

        // search field
        int cx = contentX(), cw = contentW();
        int sx2 = cx + cw + BAR_W + 4;
        boolean typed = !search.getValue().isEmpty();
        g.panel(cx, py + 6, sx2 - cx, 16, 0x70000000);
        g.frame(cx, py + 6, sx2 - cx, 16, typed ? HudModule.ACCENT : LINE);
        Icons.draw(g, "_search", cx + 4, py + 9, 10, typed ? HudModule.ACCENT : GREY);
        if (!typed) g.text(font, Mc.str("viento-hud.search"), cx + 22, py + 9, DIM, false);

        // cards
        List<HudModule> list = visible();
        int cols = cols(), cardW = cardW(), cardH = cardH();
        int top = gridTop(), bottom = gridBottom();
        hovered = null;
        g.enableScissor(cx - 1, top, cx + cw + 1, bottom);
        for (int i = 0; i < list.size(); i++) {
            int x = cx + (i % cols) * (cardW + GAP);
            int y = top + (i / cols) * (cardH + GAP) - scroll;
            if (y + cardH < top || y > bottom) continue;
            drawCard(g, list.get(i), x, y, cardW, cardH, mouseX, mouseY, mouseY >= top && mouseY < bottom);
        }
        g.disableScissor();

        if (list.isEmpty()) {
            net.minecraft.network.chat.Component none = Mc.tr("viento-hud.search.none");
            g.text(font, none, cx + (cw - font.width(none)) / 2, top + 30, GREY, false);
        }

        // scroll bar (draggable)
        if (maxScroll() > 0) {
            int[] t = thumb();
            int bx = barX();
            g.fill(bx, top, bx + BAR_W, bottom, 0x22FFFFFF);
            boolean th = draggingBar || inside(mouseX, mouseY, bx - 3, t[0], BAR_W + 6, t[1]);
            g.fill(bx, t[0], bx + BAR_W, t[0] + t[1], th ? 0xFFFFFFFF : 0xAAFFFFFF);
        }

        g.fill(cx, bottom + 2, sx2, bottom + 3, 0x22FFFFFF);
        // what the module under the mouse does, otherwise how the menu works
        String hint = hovered != null ? hovered.about() : Mc.str(Modules.lightMode ? "viento-hud.menu.hint.light" : "viento-hud.menu.hint");
        g.text(font, fit(hint, cw + BAR_W + 4), cx, py + ph - 12, hovered != null ? WHITE : DIM, false);
    }

    private void sideButton(Gfx g, int i, String label, int bg, int fg, int mouseX, int mouseY) {
        int px = px(), sw = sideW(), y = sideBtnY(i);
        boolean h = inside(mouseX, mouseY, px + 5, y, sw - 10, 16);
        g.panel(px + 5, y, sw - 10, 16, bg);
        if (h) g.panel(px + 5, y, sw - 10, 16, 0x26FFFFFF);
        String s = fit(label, sw - 14);
        g.text(font, s, px + (sw - font.width(s)) / 2, y + 4, fg, false);
    }

    private String tintLabel() {
        return Mc.str("viento-hud.tint." + MenuStyle.TINT_KEYS[MenuStyle.tint]);
    }

    private void drawCard(Gfx g, HudModule m, int x, int y, int w, int h, int mouseX, int mouseY, boolean inGrid) {
        boolean lock = locked(m);
        boolean on = m.enabled && !lock;
        boolean hover = inGrid && inside(mouseX, mouseY, x, y, w, h);
        if (hover) hovered = m;
        g.panel(x, y, w, h, hover ? MenuStyle.cardHover() : MenuStyle.card());
        g.frame(x, y, w, h, hover ? HudModule.ACCENT : on ? 0x3CFFFFFF : 0x1EFFFFFF);

        // centered line icon
        int is = iconSize();
        Icons.draw(g, m.id, x + (w - is) / 2, y + 7, is, lock ? 0xFF6A6E75 : on ? HudModule.ACCENT : 0xFF9AA0A8);

        // name (wrapped to two lines when long)
        String[] lines = twoLines(m.name().getString(), w - 8);
        int ny = y + is + (lines.length > 1 ? 9 : 12);
        for (String line : lines) {
            g.text(font, line, x + (w - font.width(line)) / 2, ny, lock ? DIM : on ? WHITE : 0xFFC9CDD2, false);
            ny += 9;
        }

        // "Normal" tag top-left, gear top-right
        boolean gh = inGrid && inside(mouseX, mouseY, x + w - 13, y + 1, 12, 12);
        Icons.draw(g, "_gear", x + w - 12, y + 2, 10, gh ? HudModule.ACCENT : GREY);

        // status bar
        int barH = MenuStyle.large ? 14 : 12;
        int by = y + h - barH - 4;
        boolean bh = inGrid && !lock && inside(mouseX, mouseY, x + 4, by, w - 8, barH);
        int col = lock ? LOCK : on ? (bh ? ON_HOVER : ON) : (bh ? OFF_HOVER : OFF);
        g.panel(x + 4, by, w - 8, barH, col);
        String key = m.blockedHere() ? "viento-hud.server_blocked" : lock ? "viento-hud.locked" : on ? "viento-hud.on" : "viento-hud.off";
        String st = font.plainSubstrByWidth(Mc.tr(key).getString().toUpperCase(Locale.ROOT), w - 12);
        g.text(font, st, x + (w - font.width(st)) / 2, by + (barH - 8) / 2, WHITE, false);
    }

    /** Splits a name into at most two lines that fit maxW (the second line is cut if still too long). */
    private String[] twoLines(String s, int maxW) {
        if (font.width(s) <= maxW) return new String[] {s};
        int cut = -1;
        for (int i = s.length() - 1; i > 0; i--) {
            if (s.charAt(i) == ' ' && font.width(s.substring(0, i)) <= maxW) {
                cut = i;
                break;
            }
        }
        if (cut < 0) return new String[] {font.plainSubstrByWidth(s, maxW)};
        return new String[] {s.substring(0, cut), font.plainSubstrByWidth(s.substring(cut + 1), maxW)};
    }

    private boolean inTab(HudModule m, String t) {
        return t.equals("all") || (t.equals("on") ? m.enabled && !locked(m) : m.category.equals(t));
    }

    private int countIn(String t) {
        return (int) Modules.ALL.stream().filter(m -> inTab(m, t)).count();
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean onScroll(double mx, double my, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (vertical * 20)));
        return true;
    }

    private void scrollToThumb(double my) {
        int[] t = thumb();
        int trackH = gridBottom() - gridTop() - t[1];
        if (trackH <= 0) return;
        double pos = (my - dragOffset - gridTop()) / trackH;
        scroll = (int) Math.round(Math.max(0, Math.min(1, pos)) * maxScroll());
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button > 1) return false;
        int px = px(), sw = sideW();

        // scroll bar: grab the thumb, or click the track to jump
        if (button == 0 && maxScroll() > 0 && inside(mx, my, barX() - 3, gridTop(), BAR_W + 6, gridBottom() - gridTop())) {
            int[] t = thumb();
            dragOffset = (my >= t[0] && my < t[0] + t[1]) ? my - t[0] : t[1] / 2.0;
            draggingBar = true;
            scrollToThumb(my);
            return true;
        }

        for (int i = 0; button == 0 && i < TABS.length; i++) {
            if (inside(mx, my, px + 5, tabY(i), sw - 10, 16)) {
                tab = lastTab = TABS[i];
                scroll = 0;
                return true;
            }
        }
        for (int i = 0; button == 0 && i <= 3; i++) {
            if (!inside(mx, my, px + 5, sideBtnY(i), sw - 10, 16)) continue;
            if (i == 0) Mc.setScreen(minecraft, new EditScreen(this));
            else if (i == 1) Mc.setScreen(minecraft, new PresetScreen(this));
            else if (i == 2) Mc.confirmLink(minecraft, this, DISCORD);
            else MenuStyle.tint = (MenuStyle.tint + 1) % MenuStyle.TINT_KEYS.length;
            Config.save();
            return true;
        }

        int top = gridTop(), bottom = gridBottom();
        if (my >= top && my < bottom) {
            List<HudModule> list = visible();
            int cols = cols(), cardW = cardW(), cardH = cardH(), cx = contentX();
            for (int i = 0; i < list.size(); i++) {
                int x = cx + (i % cols) * (cardW + GAP);
                int y = top + (i / cols) * (cardH + GAP) - scroll;
                if (!inside(mx, my, x, y, cardW, cardH)) continue;
                HudModule m = list.get(i);
                if (button == 1 || inside(mx, my, x + cardW - 13, y + 1, 12, 12)) {
                    Mc.setScreen(minecraft, new ModuleSettingsScreen(this, m));
                    return true;
                }
                if (locked(m)) return true;
                m.toggle();
                Config.save();
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean onDrag(double mx, double my) {
        if (draggingBar) {
            scrollToThumb(my);
            return true;
        }
        return false;
    }

    @Override
    protected boolean onRelease() {
        draggingBar = false;
        return false;
    }

    @Override
    public void onClose() {
        Config.save();
        Mc.setScreen(minecraft, parent);
    }

}
