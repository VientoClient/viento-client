package gg.viento.hud.mixin;

import java.util.List;
import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Skips our borderless window mixin when the player has their own borderless mod (no clash, theirs wins). */
public class VientoMixinPlugin implements IMixinConfigPlugin {
    public static final String[] BORDERLESS_MODS = {"cwb", "borderlessmining", "fullscreenwindowed", "fullscreen_windowed", "windowedfullscreen"};

    public static boolean otherBorderless() {
        for (String id : BORDERLESS_MODS) {
            if (FabricLoader.getInstance().isModLoaded(id)) return true;
        }
        return false;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".WindowMixin")) return !otherBorderless();
        return true;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
