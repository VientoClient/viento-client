package gg.viento.hud.mixin;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Only loaded by the developer self-test: presses "Create New World". */
@Mixin(CreateWorldScreen.class)
public interface SelfTestWorldMixin {
    @Invoker("onCreate")
    void viento$create();
}
