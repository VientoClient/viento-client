package gg.viento.hud.mixin;

import gg.viento.hud.Modules;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public abstract class BossBarMixin {
    //? if >=26 {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    //?} else {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    *///?}
    private void viento$hide(CallbackInfo ci) {
        if (Modules.HIDE_BOSSBAR.active()) ci.cancel();
    }
}
