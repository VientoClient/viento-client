package gg.viento.hud.mixin;

import gg.viento.hud.Clicks;
import gg.viento.hud.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** CPS counter (raw presses), zoom: mouse wheel changes the zoom, slower mouse while zoomed. */
@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Shadow private double cursorDeltaX;
    @Shadow private double cursorDeltaY;

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void viento$click(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action == 1) {
            Clicks.press(button);
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void viento$zoomWheel(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (MinecraftClient.getInstance().currentScreen == null && Modules.ZOOM.onWheel(vertical)) ci.cancel();
    }

    @Inject(method = "updateMouse", at = @At("HEAD"), require = 0)
    private void viento$zoomMouse(double timeDelta, CallbackInfo ci) {
        double k = Modules.ZOOM.mouseScale();
        if (k != 1.0) {
            cursorDeltaX *= k;
            cursorDeltaY *= k;
        }
    }
}
