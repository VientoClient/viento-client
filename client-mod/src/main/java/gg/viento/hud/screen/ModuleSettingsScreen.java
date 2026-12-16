package gg.viento.hud.screen;

import gg.viento.hud.Config;
import gg.viento.hud.HudModule;
import gg.viento.hud.Opt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Settings of one module (right-click a card in the menu). Style rows only for modules that draw
 * something; then the module's own options (Opt). Scrolls with the mouse wheel when it does not fit.
 */
public class ModuleSettingsScreen extends Screen {
    private static final int ROW = 24;
    private static final int W = 220;

    private final Screen parent;
    private final HudModule m;
    private int scroll;
    private int contentH;
    /** Texts drawn in render(): headers and number rows. */
    private final List<Object[]> labels = new ArrayList<>();

    public ModuleSettingsScreen(Screen parent, HudModule m) {
        super(m.name());
        this.parent = parent;
        this.m = m;
    }

    private static Text onOff(String key, boolean v) {
        return Text.translatable(key).append(": ").append(Text.translatable(v ? "viento-hud.on" : "viento-hud.off"));
    }

    private static Text optText(Opt o) {
        Text value = o.valueKey() != null ? Text.translatable(o.valueKey()) : Text.literal(o.valueText());
        return Text.translatable(o.labelKey()).append(": ").append(value);
    }

    private Text zoneText() {
        return Text.translatable("viento-hud.set.zone").append(": ")
                .append(m.zone.isEmpty() ? Text.translatable("viento-hud.set.zone.local") : Text.literal(gg.viento.hud.Zones.city(m.zone)));
    }

    private int top() {
        return 40;
    }

    private int bottom() {
        return height - 34;
    }

    private boolean visible(int y) {
        return y >= top() && y + 20 <= bottom();
    }

    private interface RowBuilder {
        void build(int x, int y);
    }

    @Override
    protected void init() {
        labels.clear();
        List<RowBuilder> rows = new ArrayList<>();
        List<Boolean> headers = new ArrayList<>();
        int cx = width / 2 - W / 2;

        if (m.hasHud()) {
            rows.add((x, y) -> labels.add(new Object[] {Text.translatable("viento-hud.set.look"), y + 6, true}));
            rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(Text.translatable("viento-hud.set.color"), b -> m.color = (m.color + 1) % HudModule.COLORS.length)
                    .dimensions(x, y, W, 20).build()));
            rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(onOff("viento-hud.set.chroma", m.chroma), b -> {
                m.chroma = !m.chroma;
                b.setMessage(onOff("viento-hud.set.chroma", m.chroma));
            }).dimensions(x, y, W, 20).build()));
            rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(onOff("viento-hud.set.shadow", m.shadow), b -> {
                m.shadow = !m.shadow;
                b.setMessage(onOff("viento-hud.set.shadow", m.shadow));
            }).dimensions(x, y, W, 20).build()));
            rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(onOff("viento-hud.set.background", m.background), b -> {
                m.background = !m.background;
                b.setMessage(onOff("viento-hud.set.background", m.background));
            }).dimensions(x, y, W, 20).build()));
            if (m.textBox()) {
                rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(onOff("viento-hud.set.brackets", m.brackets), b -> {
                    m.brackets = !m.brackets;
                    b.setMessage(onOff("viento-hud.set.brackets", m.brackets));
                }).dimensions(x, y, W, 20).build()));
            }
            rows.add((x, y) -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> m.scale = Math.max(0.5f, Math.round((m.scale - 0.1f) * 10) / 10f))
                        .dimensions(x, y, 30, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> m.scale = Math.min(2.0f, Math.round((m.scale + 0.1f) * 10) / 10f))
                        .dimensions(x + W - 30, y, 30, 20).build());
                labels.add(new Object[] {null, y + 6, false, "scale"});
            });
        }
        if (m.zone != null) {
            rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(zoneText(), b -> {
                m.zone = gg.viento.hud.Zones.next(m.zone);
                b.setMessage(zoneText());
            }).dimensions(x, y, W, 20).build()));
        }
        if (!m.opts.isEmpty()) {
            rows.add((x, y) -> labels.add(new Object[] {Text.translatable("viento-hud.set.options"), y + 6, true}));
            for (Opt o : m.opts) {
                if (o instanceof Opt.Bool bo) {
                    rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(optText(bo), b -> {
                        bo.toggle();
                        b.setMessage(optText(bo));
                    }).dimensions(x, y, W, 20).build()));
                } else if (o instanceof Opt.Choice co) {
                    rows.add((x, y) -> addDrawableChild(ButtonWidget.builder(optText(co), b -> {
                        co.next();
                        b.setMessage(optText(co));
                    }).dimensions(x, y, W, 20).build()));
                } else if (o instanceof Opt.Num no) {
                    rows.add((x, y) -> {
                        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> no.add(-1)).dimensions(x, y, 30, 20).build());
                        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> no.add(1)).dimensions(x + W - 30, y, 30, 20).build());
                        labels.add(new Object[] {null, y + 6, false, no});
                    });
                }
            }
        } else if (!m.hasHud() && m.zone == null) {
            rows.add((x, y) -> labels.add(new Object[] {Text.translatable("viento-hud.set.none"), y + 6, false}));
        }

        contentH = rows.size() * ROW;
        int maxScroll = Math.max(0, contentH - (bottom() - top()));
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        for (int i = 0; i < rows.size(); i++) {
            int y = top() + i * ROW - scroll;
            if (visible(y)) rows.get(i).build(cx, y);
        }
        addDrawableChild(ButtonWidget.builder(Text.translatable("viento-hud.set.done"), b -> close())
                .dimensions(width / 2 - 100, height - 28, 200, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (contentH > bottom() - top()) {
            scroll -= (int) Math.signum(verticalAmount) * ROW;
            clearAndInit();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, m.name(), cx, 16, HudModule.ACCENT);
        for (Object[] l : labels) {
            int y = (int) l[1];
            if (l.length > 3) {
                Text t = l[3] instanceof Opt.Num no ? optText(no)
                        : Text.translatable("viento-hud.set.scale").append(": " + Math.round(m.scale * 100) + "%");
                ctx.drawCenteredTextWithShadow(textRenderer, t, cx, y, HudModule.TEXT);
            } else if ((boolean) l[2]) {
                ctx.drawTextWithShadow(textRenderer, (Text) l[0], cx - W / 2, y, HudModule.MUTED);
                ctx.fill(cx - W / 2, y + 11, cx + W / 2, y + 12, 0x403EC5E8);
            } else {
                ctx.drawCenteredTextWithShadow(textRenderer, (Text) l[0], cx, y, HudModule.MUTED);
            }
        }
        // color swatch next to the color button (first look row)
        if (m.hasHud()) {
            int sy = top() + ROW - scroll;
            if (visible(sy)) ctx.fill(cx + W / 2 + 6, sy + 4, cx + W / 2 + 18, sy + 16, m.textColor());
        }
        if (contentH > bottom() - top()) {
            int track = bottom() - top();
            int bar = Math.max(20, track * track / contentH);
            int by = top() + (track - bar) * scroll / Math.max(1, contentH - track);
            ctx.fill(cx + W / 2 + 24, by, cx + W / 2 + 27, by + bar, 0x803EC5E8);
        }
        // live preview at the right
        if (m.hasHud() && client != null && client.player != null && width > W + 260) {
            int ox = m.x, oy = m.y;
            m.x = cx + W / 2 + 40;
            m.y = top();
            m.renderScaled(ctx, client);
            m.x = ox;
            m.y = oy;
        }
    }

    @Override
    public void close() {
        Config.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
