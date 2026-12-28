package gg.viento.hud.entry;

import gg.viento.hud.VientoHud;
import net.minecraftforge.fml.common.Mod;

/** Forge starts here (META-INF/mods.toml). */
@Mod("viento_hud")
public final class ForgeEntry {
    public ForgeEntry() {
        VientoHud.init();
    }
}
