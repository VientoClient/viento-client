package gg.viento.hud.mixin;

import gg.viento.hud.Shots;
import gg.viento.hud.VientoHud;
import gg.viento.hud.compat.Mc;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=26.2 {
import gg.viento.hud.Modules;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}

/** Client tick, the PrtScn fix (no pause menu while the snipping overlay has focus) and, from 26.2, F2. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void viento$tick(CallbackInfo ci) {
        VientoHud.tick((Minecraft) (Object) this);
    }

    //? if >=26 {
    @Inject(method = "pauseIfInactive", at = @At("HEAD"), cancellable = true, require = 0)
    private void viento$snip(CallbackInfo ci) {
        Shots.frame((Minecraft) (Object) this);
        if (Shots.suppressPause()) ci.cancel();
    }
    //?} else {
    /*// The game pauses itself when the window loses focus (Shots.frame runs in GameRendererMixin).
    @Inject(method = "pauseGame", at = @At("HEAD"), cancellable = true, require = 0)
    private void viento$snip(CallbackInfo ci) {
        if (Shots.suppressPause() && !Mc.focused((Minecraft) (Object) this)) ci.cancel();
    }
    *///?}

    //? if >=26.2 {
    @Inject(method = "handleGlobalKeyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Screenshot;grab(Lnet/minecraft/client/Minecraft;Z)V"), cancellable = true, require = 0)
    private void viento$f2(com.mojang.blaze3d.platform.InputConstants.Key key, boolean controlDown, CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        if (Modules.F2_SHOT.active() && mc.player != null) {
            Shots.captureF2(mc);
            cir.setReturnValue(true);
        }
    }
    //?}
}
