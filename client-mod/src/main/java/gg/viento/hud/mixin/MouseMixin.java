package gg.viento.hud.mixin;

import gg.viento.hud.Clicks;
import gg.viento.hud.Modules;
import gg.viento.hud.compat.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** CPS counter (raw presses), zoom: mouse wheel changes the zoom, slower mouse while zoomed. */
@Mixin(MouseHandler.class)
public abstract class MouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void viento$zoomWheel(long handle, double xoffset, double yoffset, CallbackInfo ci) {
        if (Mc.screen(Minecraft.getInstance()) == null && Modules.ZOOM.onWheel(yoffset)) ci.cancel();
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"), require = 0)
    private void viento$zoomMouse(CallbackInfo ci) {
        double k = Modules.ZOOM.mouseScale();
        if (k != 1.0) {
            accumulatedDX *= k;
            accumulatedDY *= k;
        }
    }

    //? if >=1.21.9 {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void viento$click(long handle, net.minecraft.client.input.MouseButtonInfo info, int action, CallbackInfo ci) {
        if (action == 1) Clicks.press(Mc.button(info.button()));
    }
    //?} else {
    /*@Inject(method = "onPress", at = @At("HEAD"))
    private void viento$click(long handle, int button, int action, int mods, CallbackInfo ci) {
        if (action == 1) Clicks.press(button);
    }
    *///?}
}
