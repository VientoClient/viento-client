package gg.viento.hud.mixin;

import gg.viento.hud.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if <26 {
/*import gg.viento.hud.Shots;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** "No hurt cam"; before 26.x also zoom (26.x: CameraMixin), before 1.20.5 the HUD (later: GuiMixin). */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void viento$noHurtCam(CallbackInfo ci) {
        if (Modules.NO_HURTCAM.active()) ci.cancel();
    }

    //? if <26 {
    /*// PrtScn fix: watch the snipping keys every frame.
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void viento$snipPoll(CallbackInfo ci) {
        Shots.frame(Minecraft.getInstance());
    }
    *///?}

    //? if <26 && >=1.21.2 {
    /*@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void viento$zoom(Camera camera, float delta, boolean world, CallbackInfoReturnable<Float> cir) {
        if (!world) return; // the held item keeps its size
        float z = Modules.ZOOM.factor();
        if (z != 1f) cir.setReturnValue(cir.getReturnValueF() / z);
    }
    *///?}
    //? if <1.21.2 {
    /*@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void viento$zoom(Camera camera, float delta, boolean world, CallbackInfoReturnable<Double> cir) {
        if (!world) return; // the held item keeps its size
        float z = Modules.ZOOM.factor();
        if (z != 1f) cir.setReturnValue(cir.getReturnValueD() / z);
    }
    *///?}

    //? if >=1.20 && <1.20.5 {
    /*@org.spongepowered.asm.mixin.Unique private net.minecraft.client.gui.GuiGraphics viento$g;

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "render", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;F)V"))
    private net.minecraft.client.gui.GuiGraphics viento$keep(net.minecraft.client.gui.GuiGraphics g) {
        return viento$g = g;
    }

    @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;F)V"))
    private void viento$hud(CallbackInfo ci) {
        gg.viento.hud.VientoHud.drawHud(new gg.viento.hud.compat.Gfx(viento$g));
        viento$g = null;
    }
    *///?}
    //? if <1.20 {
    /*@org.spongepowered.asm.mixin.Unique private com.mojang.blaze3d.vertex.PoseStack viento$g;

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "render", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"))
    private com.mojang.blaze3d.vertex.PoseStack viento$keep(com.mojang.blaze3d.vertex.PoseStack g) {
        return viento$g = g;
    }

    @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/gui/Gui;render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"))
    private void viento$hud(CallbackInfo ci) {
        gg.viento.hud.VientoHud.drawHud(new gg.viento.hud.compat.Gfx(viento$g));
        viento$g = null;
    }
    *///?}
}
