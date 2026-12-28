package gg.viento.hud.entry;

import gg.viento.hud.VientoHud;
import net.fabricmc.api.ClientModInitializer;

/** Fabric and Quilt start here (fabric.mod.json). */
public final class FabricEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        VientoHud.init();
    }
}
