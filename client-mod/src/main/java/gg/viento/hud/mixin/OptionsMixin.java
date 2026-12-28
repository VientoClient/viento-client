package gg.viento.hud.mixin;

import gg.viento.hud.Keys;
import gg.viento.hud.Modules;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds Viento's keys, and keeps values that modules changed (brightness, sneak mode) out of options.txt. */
@Mixin(Options.class)
public abstract class OptionsMixin {
    @Shadow @Final @Mutable
    public KeyMapping[] keyMappings;

    @Inject(method = "load()V", at = @At("HEAD"))
    private void viento$keys(CallbackInfo ci) {
        keyMappings = Keys.addTo(keyMappings);
    }

    @Inject(method = "save", at = @At("HEAD"))
    private void viento$beforeSave(CallbackInfo ci) {
        Modules.savingOptions((Options) (Object) this, true);
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void viento$afterSave(CallbackInfo ci) {
        Modules.savingOptions((Options) (Object) this, false);
    }
}
