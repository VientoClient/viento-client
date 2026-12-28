package gg.viento.hud.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
//? if >=26 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else if >=1.20 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?} else {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
*///?}

/** The few 2D drawing calls Viento needs, the same on every Minecraft version. */
public final class Gfx {
    private static final int OPAQUE = 0xFF000000;

    //? if >=26 {
    private final GuiGraphicsExtractor g;

    public Gfx(GuiGraphicsExtractor g) {
        this.g = g;
    }
    //?} else if >=1.20 {
    /*private final GuiGraphics g;

    public Gfx(GuiGraphics g) {
        this.g = g;
    }
    *///?} else {
    /*private final PoseStack g;
    // Items ignored the pose before 1.19.4, so the scale is kept here too.
    private float sx, sy, scale = 1f;

    public Gfx(PoseStack g) {
        this.g = g;
    }
    *///?}

    public int width() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    public int height() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    public void fill(int x1, int y1, int x2, int y2, int argb) {
        //? if >=1.20 {
        g.fill(x1, y1, x2, y2, argb);
        //?} else {
        /*GuiComponent.fill(g, x1, y1, x2, y2, argb);
        *///?}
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

    public void text(Font f, String s, int x, int y, int argb, boolean shadow) {
        //? if >=26 {
        g.text(f, s, x, y, argb, shadow);
        //?} else if >=1.20 {
        /*g.drawString(f, s, x, y, argb, shadow);
        *///?} else {
        /*if (shadow) f.drawShadow(g, s, (float) x, (float) y, argb);
        else f.draw(g, s, (float) x, (float) y, argb);
        *///?}
    }

    public void text(Font f, Component s, int x, int y, int argb, boolean shadow) {
        //? if >=26 {
        g.text(f, s, x, y, argb, shadow);
        //?} else if >=1.20 {
        /*g.drawString(f, s, x, y, argb, shadow);
        *///?} else {
        /*if (shadow) f.drawShadow(g, s, (float) x, (float) y, argb);
        else f.draw(g, s, (float) x, (float) y, argb);
        *///?}
    }

    public void centeredText(Font f, String s, int cx, int y, int argb) {
        text(f, s, cx - f.width(s) / 2, y, argb, false);
    }

    public void item(ItemStack st, int x, int y) {
        //? if >=26 {
        g.item(st, x, y);
        //?} else if >=1.20 {
        /*g.renderItem(st, x, y);
        *///?} else if >=1.19.4 {
        /*Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(g, st, x, y);
        *///?} else if >=1.17 {
        /*PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.translate(sx, sy, 0);
        mv.scale(scale, scale, 1f);
        RenderSystem.applyModelViewMatrix();
        Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(st, x, y);
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
        *///?} else {
        /*RenderSystem.pushMatrix();
        RenderSystem.translatef(sx, sy, 0f);
        RenderSystem.scalef(scale, scale, 1f);
        Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(st, x, y);
        RenderSystem.popMatrix();
        *///?}
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        //? if >=1.20 {
        g.enableScissor(x1, y1, x2, y2);
        //?} else {
        /*com.mojang.blaze3d.platform.Window w = Minecraft.getInstance().getWindow();
        double k = w.getGuiScale();
        // Not RenderSystem.enableScissor: 1.16.2 has it with other parameters than 1.16.5.
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
        org.lwjgl.opengl.GL11.glScissor((int) (x1 * k), (int) (w.getHeight() - y2 * k), (int) Math.max(0, (x2 - x1) * k), (int) Math.max(0, (y2 - y1) * k));
        *///?}
    }

    public void disableScissor() {
        //? if >=1.20 {
        g.disableScissor();
        //?} else {
        /*org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
        *///?}
    }

    /** Draws a part (u, v, uw, vh) of one of our own textures, tinted. */
    public void texture(String path, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW, int texH, int argb) {
        texture("viento-hud", path, x, y, w, h, u, v, uw, vh, texW, texH, argb);
    }

    /** The 18x18 picture of a status effect ("minecraft", "speed"); effects of other mods work too. */
    public void effect(String namespace, String effect, int x, int y, int size) {
        texture(namespace, "textures/mob_effect/" + effect + ".png", x, y, size, size, 0, 0, 18, 18, 18, 18, 0xFFFFFFFF);
    }

    private void texture(String namespace, String path, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW, int texH, int argb) {
        //? if >=1.21.11 {
        net.minecraft.resources.Identifier id = Mc.id(namespace, path);
        //?} else {
        /*net.minecraft.resources.ResourceLocation id = Mc.id(namespace, path);
        *///?}
        //? if >=26.4 {
        /*g.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, id, x, y, (float) u, (float) v, w, h, uw, vh, texW, texH, argb);
        *///?} else if >=1.21.6 {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, w, h, uw, vh, texW, texH, argb);
        //?} else if >=1.21.2 {
        /*g.blit(net.minecraft.client.renderer.RenderType::guiTextured, id, x, y, (float) u, (float) v, w, h, uw, vh, texW, texH, argb);
        *///?} else if >=1.20 {
        /*com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        g.blit(id, x, y, w, h, (float) u, (float) v, uw, vh, texW, texH);
        g.setColor(1f, 1f, 1f, 1f);
        *///?} else if >=1.17 {
        /*RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, id);
        RenderSystem.setShaderColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        GuiComponent.blit(g, x, y, w, h, (float) u, (float) v, uw, vh, texW, texH);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        *///?} else {
        /*RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Minecraft.getInstance().getTextureManager().bind(id);
        RenderSystem.color4f((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        GuiComponent.blit(g, x, y, w, h, (float) u, (float) v, uw, vh, texW, texH);
        RenderSystem.color4f(1f, 1f, 1f, 1f);
        *///?}
    }

    /** Scales everything until pop() around the point (x, y). */
    public void pushScaled(int x, int y, float k) {
        //? if >=1.21.6 {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(k, k);
        g.pose().translate(-x, -y);
        //?} else if >=1.20 {
        /*g.pose().pushPose();
        g.pose().translate((float) x, (float) y, 0f);
        g.pose().scale(k, k, 1f);
        g.pose().translate((float) -x, (float) -y, 0f);
        *///?} else {
        /*g.pushPose();
        g.translate((float) x, (float) y, 0f);
        g.scale(k, k, 1f);
        g.translate((float) -x, (float) -y, 0f);
        scale = k;
        sx = x - x * k;
        sy = y - y * k;
        *///?}
    }

    public void pop() {
        //? if >=1.21.6 {
        g.pose().popMatrix();
        //?} else if >=1.20 {
        /*g.pose().popPose();
        *///?} else {
        /*g.popPose();
        scale = 1f;
        sx = sy = 0f;
        *///?}
    }

    /** "argb" with the alpha replaced (0..255). */
    public static int alpha(int argb, int a) {
        return (argb & ~OPAQUE) | (a << 24);
    }
}
