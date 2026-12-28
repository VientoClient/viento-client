package gg.viento.hud.mixin;

//? if <26.2 {
/*import gg.viento.hud.Modules;
import gg.viento.hud.Shots;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// F2: keep the shot in memory and offer Copy / Save in chat (see Shots).
@Mixin(KeyboardHandler.class)
public abstract class KeyboardMixin {
    //? if >=1.17 {
    @Inject(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Screenshot;grab(Ljava/io/File;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V"),
            cancellable = true, require = 0)
    //?} else {
    /^@Inject(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Screenshot;grab(Ljava/io/File;IILcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V"),
            cancellable = true, require = 0)
    ^///?}
    private void viento$f2(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (Modules.F2_SHOT.active() && mc.player != null) {
            Shots.captureF2(mc);
            ci.cancel();
        }
    }
}
*///?}
