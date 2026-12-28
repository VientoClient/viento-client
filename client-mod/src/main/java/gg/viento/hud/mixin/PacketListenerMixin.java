package gg.viento.hud.mixin;

import gg.viento.hud.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.19.3 {
import net.minecraft.client.multiplayer.ClientPacketListener;
//?} else {
/*import net.minecraft.client.player.LocalPlayer;
*///?}
//? if >=1.19.1 && <1.21.6
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;*/

/** "/viento ..." is handled here and never reaches the server (typed in chat or clicked in a message). */
//? if >=1.19.3 {
@Mixin(ClientPacketListener.class)
//?} else {
/*@Mixin(LocalPlayer.class)
*///?}
public abstract class PacketListenerMixin {
    //? if >=1.19.3 {
    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void viento$command(String cmd, CallbackInfo ci) {
        if (Commands.run(cmd)) ci.cancel();
    }
    //?}

    //? if >=1.21.6 {
    @Inject(method = "sendUnattendedCommand", at = @At("HEAD"), cancellable = true)
    private void viento$clicked(String cmd, net.minecraft.client.gui.screens.Screen screen, CallbackInfo ci) {
        if (Commands.run(cmd)) ci.cancel();
    }
    //?} else if >=1.19.3 {
    /*@Inject(method = "sendUnsignedCommand", at = @At("HEAD"), cancellable = true)
    private void viento$clicked(String cmd, CallbackInfoReturnable<Boolean> cir) {
        if (Commands.run(cmd)) cir.setReturnValue(true);
    }
    *///?} else if >=1.19.1 {
    /*@Inject(method = "commandSigned", at = @At("HEAD"), cancellable = true)
    private void viento$command(String cmd, net.minecraft.network.chat.Component preview, CallbackInfo ci) {
        if (Commands.run(cmd)) ci.cancel();
    }

    @Inject(method = "commandUnsigned", at = @At("HEAD"), cancellable = true)
    private void viento$clicked(String cmd, CallbackInfoReturnable<Boolean> cir) {
        if (Commands.run(cmd)) cir.setReturnValue(true);
    }
    *///?} else if >=1.19 {
    /*@Inject(method = "command(Ljava/lang/String;Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void viento$command(String cmd, net.minecraft.network.chat.Component preview, CallbackInfo ci) {
        if (Commands.run(cmd)) ci.cancel();
    }
    *///?} else {
    /*@Inject(method = "chat", at = @At("HEAD"), cancellable = true)
    private void viento$command(String text, CallbackInfo ci) {
        if (text.startsWith("/") && Commands.run(text.substring(1))) ci.cancel();
    }
    *///?}
}
