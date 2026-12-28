package gg.viento.hud.compat;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Screen with the drawing and mouse hooks of the newer HUD (GuiScreen is the same in both versions). */
public abstract class BaseScreen extends GuiScreen {
    private GuiTextField field;
    private String link;

    /** Over the vanilla background. */
    protected void drawBehind(Gfx g, int mouseX, int mouseY) {
    }

    /** False: the world stays clear behind the screen (no dimming). */
    protected boolean dimmed() {
        return true;
    }

    protected boolean onClick(double mx, double my, int button) {
        return false;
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

    /** A key, as a Keyboard.KEY_... number. */
    protected boolean onKey(int key) {
        return false;
    }

    /** The text field changed. */
    protected void onText() {
    }

    /** Escape, or the back button. */
    public void onClose() {
        Mc.setScreen(null);
    }

    // ------------------------------------------------------------------ used by the self-test

    public final boolean press(double mx, double my, int button) {
        return onClick(mx, my, button);
    }

    public final void dragTo(double mx, double my) {
        onDrag(mx, my);
    }

    public final void letGo() {
        onRelease();
    }

    public final void wheel(double mx, double my, double vertical) {
        onScroll(mx, my, vertical);
    }

    // ------------------------------------------------------------------ helpers

    /** A text field without a frame that has the keyboard at once. */
    protected GuiTextField field(int x, int y, int w, int h, int max, String text) {
        field = new GuiTextField(0, Mc.font(), x, y, w, h);
        field.setEnableBackgroundDrawing(false);
        field.setMaxStringLength(max);
        field.setText(text);
        field.setFocused(true);
        Keyboard.enableRepeatEvents(true);
        return field;
    }

    protected static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Text cut to a width, with dots when something is missing. */
    protected String fit(String s, int max) {
        return Gfx.textWidth(s) <= max ? s : Gfx.cut(s, max - 6) + "...";
    }

    /** Splits a text at the spaces into lines of at most this width. */
    protected List<String> wrap(String s, int max) {
        List<String> out = new ArrayList<>();
        String line = "";
        for (String word : s.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && Gfx.textWidth(longer) > max) {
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
        g.centeredText(fit(label, w - 6), x + w / 2, y + (h - 8) / 2, fg);
    }

    /** The game's "open this link?" question, then back to this screen. */
    protected void confirmLink(String url) {
        link = url;
        Mc.setScreen(new GuiConfirmOpenLink(this, url, 0, true));
    }

    @Override
    public void confirmClicked(boolean yes, int id) {
        if (yes && link != null) {
            try {
                java.awt.Desktop.getDesktop().browse(URI.create(link));
            } catch (Exception e) {
                gg.viento.hud.VientoHud.LOG.warn("Could not open the link", e);
            }
        }
        link = null;
        Mc.setScreen(this);
    }

    // ------------------------------------------------------------------ the game's calls

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (dimmed()) drawDefaultBackground();
        Gfx g = new Gfx();
        g.begin();
        drawBehind(g, mouseX, mouseY);
        if (field != null) field.drawTextBox();
        super.drawScreen(mouseX, mouseY, partialTicks);
        g.end();
    }

    @Override
    public void updateScreen() {
        if (field != null) field.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        if (field != null) Keyboard.enableRepeatEvents(false);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (field != null) field.mouseClicked(mouseX, mouseY, button);
        if (!onClick(mouseX, mouseY, button)) super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long sinceClick) {
        onDrag(mouseX, mouseY);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        onRelease();
        super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            double mx = Mouse.getEventX() * width / (double) mc.displayWidth;
            double my = height - Mouse.getEventY() * height / (double) mc.displayHeight - 1;
            onScroll(mx, my, wheel > 0 ? 1 : -1);
        }
    }

    @Override
    protected void keyTyped(char typed, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            onClose();
        } else if (!onKey(key) && field != null) {
            String before = field.getText();
            field.textboxKeyTyped(typed, key);
            if (!field.getText().equals(before)) onText();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
