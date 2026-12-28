package gg.viento.hud.entry;

import gg.viento.hud.VientoHud;
import net.neoforged.fml.common.Mod;

/** NeoForge starts here (META-INF/neoforge.mods.toml). */
@Mod("viento_hud")
public final class NeoForgeEntry {
    public NeoForgeEntry() {
        VientoHud.init();
    }
}
