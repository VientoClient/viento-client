package gg.viento.hud.mixin;

//? if >=26 {
import gg.viento.hud.Modules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: divides the field of view while the zoom key is held (before 26.x: GameRendererMixin). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void viento$zoom(CallbackInfoReturnable<Float> cir) {
        float z = Modules.ZOOM.factor();
        if (z != 1f) cir.setReturnValue(cir.getReturnValueF() / z);
    }
}
//?}
