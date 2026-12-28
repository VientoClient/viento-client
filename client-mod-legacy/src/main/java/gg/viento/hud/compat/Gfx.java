package gg.viento.hud.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * The 2D drawing calls Viento needs. These have the same names in 1.8.9 and 1.12.2;
 * what differs goes through Mc.
 */
public final class Gfx {
    /** Height of a line of the game's font. */
    public static final int LINE = 9;
    private static final int OPAQUE = 0xFF000000;
    private static final ResourceLocation EFFECTS = new ResourceLocation("textures/gui/container/inventory.png");

    private final Minecraft mc = Minecraft.getMinecraft();
    private final ScaledResolution res = new ScaledResolution(mc);

    public int screenWidth() {
        return res.getScaledWidth();
    }

    public int screenHeight() {
        return res.getScaledHeight();
    }

    public static int textWidth(String text) {
        return Mc.font().getStringWidth(text);
    }

    /** The start of a text that fits this width. */
    public static String cut(String text, int width) {
        return Mc.font().trimStringToWidth(text, Math.max(0, width));
    }

    public int width(String text) {
        return textWidth(text);
    }

    /** Puts the drawing state in order before the HUD. */
    public void begin() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.enableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public void end() {
        GlStateManager.enableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.enableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public void text(String text, int x, int y, int argb, boolean shadow) {
        GlStateManager.enableBlend();
        Mc.font().drawString(text, x, y, argb, shadow);
    }

    public void centeredText(String text, int cx, int y, int argb) {
        text(text, cx - textWidth(text) / 2, y, argb, false);
    }

    public void fill(int x1, int y1, int x2, int y2, int argb) {
        Gui.drawRect(x1, y1, x2, y2, argb);
    }

    /** 1 px frame inside (x, y, w, h). */
    public void outline(int x, int y, int w, int h, int argb) {
        fill(x, y, x + w, y + 1, argb);
        fill(x, y + h - 1, x + w, y + h, argb);
        fill(x, y + 1, x + 1, y + h - 1, argb);
        fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }

    /** Rectangle with the four corner pixels left out (looks slightly rounded). */
    /** Outline of a panel (soft corners). */
    public void frame(int x, int y, int w, int h, int argb) {
        fill(x + 1, y, x + w - 1, y + 1, argb);
        fill(x + 1, y + h - 1, x + w - 1, y + h, argb);
        fill(x, y + 1, x + 1, y + h - 1, argb);
        fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }

    public void panel(int x, int y, int w, int h, int argb) {
        fill(x + 1, y, x + w - 1, y + 1, argb);
        fill(x, y + 1, x + w, y + h - 1, argb);
        fill(x + 1, y + h - 1, x + w - 1, y + h, argb);
    }

    /** Item icon. */
    public void item(ItemStack stack, int x, int y) {
        if (Mc.isEmpty(stack)) return;
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableDepth();
        RenderHelper.enableGUIStandardItemLighting();
        mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** The 18x18 picture of a status effect (its number in the inventory picture, -1 = none). */
    public void effect(int icon, int x, int y, int size) {
        if (icon < 0) return;
        draw(EFFECTS, x, y, size, size, icon % 8 * 18, 198 + icon / 8 * 18, 18, 18, 256, 256, 0xFFFFFFFF);
    }

    /** Draws a part (u, v, uw, vh) of one of our own textures, tinted. */
    public void texture(String path, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW, int texH, int argb) {
        draw(new ResourceLocation("viento-hud", path), x, y, w, h, u, v, uw, vh, texW, texH, argb);
    }

    private void draw(ResourceLocation id, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW, int texH, int argb) {
        mc.getTextureManager().bindTexture(id);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.color((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        Gui.drawScaledCustomSizeModalRect(x, y, u, v, uw, vh, w, h, texW, texH);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        int k = res.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x1 * k, mc.displayHeight - y2 * k, Math.max(0, x2 - x1) * k, Math.max(0, y2 - y1) * k);
    }

    public void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    /** Scales everything until pop() around the point (x, y). */
    public void pushScaled(int x, int y, float scale) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        GlStateManager.scale(scale, scale, 1f);
        GlStateManager.translate(-x, -y, 0f);
    }

    public void pop() {
        GlStateManager.popMatrix();
    }

    /** "argb" with the alpha replaced (0..255). */
    public static int alpha(int argb, int a) {
        return (argb & ~OPAQUE) | (a << 24);
    }
}
