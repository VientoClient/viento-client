package gg.viento.hud.compat;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//? if >=26 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else if >=1.20 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
*///?}
//? if >=1.21.9 {
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}

/** Screen with one set of drawing and mouse hooks for every Minecraft version. */
public abstract class BaseScreen extends Screen {
    protected BaseScreen(Component title) {
        super(title);
    }

    /** Over the vanilla background, under the widgets. */
    protected void drawBehind(Gfx g, int mouseX, int mouseY) {
    }

    /** Over the widgets. */
    protected void drawFront(Gfx g, int mouseX, int mouseY) {
    }

    /** False: the world stays clear behind the screen (no blur, no dimming). */
    protected boolean dimmed() {
        return true;
    }

    protected boolean onClick(double mx, double my, int button) {
        return false;
    }

    /** A click with the button number of this Minecraft version (used by the self-test). */
    public final boolean press(double mx, double my, int rawButton) {
        return onClick(mx, my, Mc.button(rawButton));
    }

    /** Self-test: moves the mouse with the button held, and lets go. */
    public final void dragTo(double mx, double my) {
        onDrag(mx, my);
    }

    public final void letGo() {
        onRelease();
    }

    protected boolean onDrag(double mx, double my) {
        return false;
    }

    protected boolean onRelease() {
        return false;
    }

    protected boolean onScroll(double mx, double my, double vertical) {
        return false;
    }

    /** A key, as an InputConstants.KEY_... number. */
    protected boolean onKey(int key) {
        return false;
    }

    /** Adds a text field: drawn, focused and closed by the game. */
    protected void addField(net.minecraft.client.gui.components.EditBox box) {
        //? if >=1.17 {
        addRenderableWidget(box);
        //?} else {
        /*addButton(box);
        *///?}
        setInitialFocus(box);
    }

    protected static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Text cut to a width, with dots when something is missing. */
    protected String fit(String s, int max) {
        return font.width(s) <= max ? s : font.plainSubstrByWidth(s, Math.max(0, max - 6)) + "...";
    }

    /** Splits a text at the spaces into lines of at most this width. */
    protected java.util.List<String> wrap(String s, int max) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String line = "";
        for (String word : s.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.width(longer) > max) {
                out.add(line);
                longer = word;
            }
            line = longer;
        }
        out.add(line);
        return out;
    }

    /** A flat button in Viento's style. */
    protected void flat(Gfx g, String label, int x, int y, int w, int h, int bg, int fg, int mouseX, int mouseY) {
        g.panel(x, y, w, h, bg);
        if (inside(mouseX, mouseY, x, y, w, h)) g.panel(x, y, w, h, 0x26FFFFFF);
        g.centeredText(font, fit(label, w - 6), x + w / 2, y + (h - 8) / 2, fg);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ drawing

    //? if >=26.4 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor g) {
        if (dimmed()) super.extractBackground(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        drawBehind(new Gfx(g), g.mouseX(), g.mouseY());
        super.extractRenderState(g);
        drawFront(new Gfx(g), g.mouseX(), g.mouseY());
    }
    *///?} else if >=26 {
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (dimmed()) super.extractBackground(g, mouseX, mouseY, delta);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        drawBehind(new Gfx(g), mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
        drawFront(new Gfx(g), mouseX, mouseY);
    }
    //?} else if >=1.21.6 {
    /*@Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (dimmed()) super.renderBackground(g, mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        drawBehind(new Gfx(g), mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);
        drawFront(new Gfx(g), mouseX, mouseY);
    }
    *///?} else if >=1.20.2 {
    /*// Screen.render draws the background first, then the widgets.
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (dimmed()) super.renderBackground(g, mouseX, mouseY, delta);
        drawBehind(new Gfx(g), mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        drawFront(new Gfx(g), mouseX, mouseY);
    }
    *///?} else if >=1.20 {
    /*@Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (dimmed()) renderBackground(g);
        drawBehind(new Gfx(g), mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);
        drawFront(new Gfx(g), mouseX, mouseY);
    }
    *///?} else {
    /*@Override
    public void render(PoseStack g, int mouseX, int mouseY, float delta) {
        if (dimmed()) renderBackground(g);
        drawBehind(new Gfx(g), mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);
        drawFront(new Gfx(g), mouseX, mouseY);
    }
    *///?}

    // ------------------------------------------------------------------ mouse (0 = left, 1 = right) and keys

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean doubleClick) {
        return onClick(ev.x(), ev.y(), Mc.button(ev.button())) || super.mouseClicked(ev, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
        return onDrag(ev.x(), ev.y()) || super.mouseDragged(ev, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent ev) {
        return onRelease() || super.mouseReleased(ev);
    }

    @Override
    public boolean keyPressed(KeyEvent ev) {
        return onKey(ev.key()) || super.keyPressed(ev);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mx, double my, int button) {
        return onClick(mx, my, button) || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return onDrag(mx, my) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return onRelease() || super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return onKey(key) || super.keyPressed(key, scan, mods);
    }
    *///?}

    //? if >=1.20.2 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return onScroll(mouseX, mouseY, vertical) || super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double vertical) {
        return onScroll(mouseX, mouseY, vertical) || super.mouseScrolled(mouseX, mouseY, vertical);
    }
    *///?}
}
