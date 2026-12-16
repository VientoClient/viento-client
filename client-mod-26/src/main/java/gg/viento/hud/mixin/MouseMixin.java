package gg.viento.hud.mixin;

import gg.viento.hud.Clicks;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds raw mouse presses to the CPS counter (works at any frame rate). */
@Mixin(MouseHandler.class)
public abstract class MouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    /** Zoom: the mouse wheel changes the zoom while the zoom key is held. */
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void viento$zoomWheel(long handle, double xoffset, double yoffset, CallbackInfo ci) {
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() == null && gg.viento.hud.Modules.ZOOM.onWheel(yoffset)) ci.cancel();
    }

    /** Zoom: slower mouse while zoomed in. */
    @Inject(method = "turnPlayer", at = @At("HEAD"), require = 0)
    private void viento$zoomMouse(double mousea, CallbackInfo ci) {
        double k = gg.viento.hud.Modules.ZOOM.mouseScale();
        if (k != 1.0) {
            accumulatedDX *= k;
            accumulatedDY *= k;
        }
    }

    @Inject(method = "onButton", at = @At("HEAD"))
    private void viento$click(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (action == 1) {
            // 26.x uses SDL numbering (left = 1, right = 3); Clicks expects 0 = left, 1 = right.
            int b = info.button();
            if (b == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) Clicks.press(0);
            else if (b == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) Clicks.press(1);
        }
    }
}
