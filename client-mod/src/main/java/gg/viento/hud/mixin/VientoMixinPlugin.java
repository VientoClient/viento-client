package gg.viento.hud.mixin;

import java.util.List;
import java.util.Set;

import gg.viento.hud.compat.Loader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Picks the mixins of this Minecraft version and skips our borderless window mixin when the player has their own borderless mod (no clash, theirs wins).
 */
public class VientoMixinPlugin implements IMixinConfigPlugin {
    public static final String[] BORDERLESS_MODS = {"cwb", "borderlessmining", "fullscreenwindowed", "fullscreen_windowed", "windowedfullscreen"};

    public static boolean otherBorderless() {
        for (String id : BORDERLESS_MODS) {
            if (Loader.isModLoaded(id)) return true;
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
    
    /** Added to the ones in viento-hud.mixins.json. */
    @Override
    public List<String> getMixins() {
        List<String> names = new java.util.ArrayList<>(forVersion());
        if (Boolean.getBoolean("viento.selftest")) {
            names.add("SelfTestWorldMixin");
            //? if >=26
            names.add("SelfTestWindowMixin");
        }
        return names;
    }

    private static List<String> forVersion() {
        List<String> n = new java.util.ArrayList<>();
        //? if >=26 {
        n.add("CameraMixin");
        //?} else {
        /*n.add("WindowMixin");
        *///?}
        //? if <26.2
        /*n.add("KeyboardMixin");*/
        //? if <1.21.9
        /*n.add("KeyMappingAccessor");*/
        //? if >=1.19
        n.add("SimpleOptionAccessor");
        return n;
    }

    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
