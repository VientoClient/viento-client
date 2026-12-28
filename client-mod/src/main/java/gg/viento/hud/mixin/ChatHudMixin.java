package gg.viento.hud.mixin;

import gg.viento.hud.Modules;
import gg.viento.hud.compat.Mc;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Chat timestamps: "[14:05] message". */
@Mixin(ChatComponent.class)
public abstract class ChatHudMixin {
    //? if >=26 {
    @ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    //?} else if >=1.19.1 {
    /*// Player chat calls this one directly, everything else ends up here too.
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    *///?} else if >=1.19 {
    /*@ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    *///?} else {
    /*@ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;I)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    *///?}
    private Component viento$timestamp(Component message) {
        if (!Modules.CHAT_TIME.active()) return message;
        return Mc.lit("[" + Modules.CHAT_TIME.stamp() + "] ").withStyle(ChatFormatting.GRAY).append(message);
    }
}
