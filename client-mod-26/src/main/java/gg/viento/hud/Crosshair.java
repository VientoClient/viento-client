package gg.viento.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Custom crosshair: thin plus with a small gap and a center dot. */
final class Crosshair {
    private Crosshair() {
    }

    static void draw(GuiGraphicsExtractor ctx, Minecraft mc) {
        if (!mc.options.getCameraType().isFirstPerson()) return;
        int cx = ctx.guiWidth() / 2;
        int cy = ctx.guiHeight() / 2;
        Modules.CROSSHAIR.draw(ctx, cx, cy);
    }
}
