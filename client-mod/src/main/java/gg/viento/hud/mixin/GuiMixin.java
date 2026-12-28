package gg.viento.hud.mixin;

import gg.viento.hud.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=26.2 {
import net.minecraft.client.gui.Hud;
//?} else {
/*import net.minecraft.client.gui.Gui;
*///?}

/** Draws our HUD after the game's one (RETURN: Forge 1.21.6+ leaves the method early), and hides the parts that modules hide or replace. */
//? if >=26.2 {
@Mixin(Hud.class)
//?} else {
/*@Mixin(Gui.class)
*///?}
public abstract class GuiMixin {
    //? if >=26.4 {
    /*@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("RETURN"))
    private void viento$draw(net.minecraft.client.gui.GuiGraphicsExtractor g, CallbackInfo ci) {
        gg.viento.hud.VientoHud.drawHud(new gg.viento.hud.compat.Gfx(g));
    }
    *///?} else if >=26 {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("RETURN"))
    private void viento$draw(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
        gg.viento.hud.VientoHud.drawHud(new gg.viento.hud.compat.Gfx(g));
    }
    //?} else if >=1.21 {
    /*@Inject(method = "render", at = @At("RETURN"))
    private void viento$draw(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
        gg.viento.hud.VientoHud.drawHud(new gg.viento.hud.compat.Gfx(g));
    }
    *///?} else if >=1.20.5 {
    /*@Inject(method = "render", at = @At("RETURN"))
    private void viento$draw(net.minecraft.client.gui.GuiGraphics g, float delta, CallbackInfo ci) {
        gg.viento.hud.VientoHud.drawHud(new gg.viento.hud.compat.Gfx(g));
    }
    *///?}
    // Before 1.20.5 Forge replaces Gui.render, so GameRendererMixin draws right after it instead.

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true, require = 0)
    private void viento$hideScoreboard(CallbackInfo ci) {
        if (Modules.HIDE_SCOREBOARD.active()) ci.cancel();
    }

    //? if >=26 {
    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    //?} else {
    /*@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    *///?}
    private void viento$crosshair(CallbackInfo ci) {
        if (Modules.CROSSHAIR.active() && Modules.CROSSHAIR.replacesVanilla()) ci.cancel();
    }

    //? if >=26 {
    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true, require = 0)
    //?} else {
    /*@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true, require = 0)
    *///?}
    private void viento$hideEffects(CallbackInfo ci) {
        if (Modules.HIDE_EFFECTS.active()) ci.cancel();
    }
}
