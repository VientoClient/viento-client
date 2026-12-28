package gg.viento.hud.mixin;

//? if <1.21.9 {
/*import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Order of the categories in the controls screen; a category missing here crashes that screen.
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor("CATEGORY_SORT_ORDER")
    static Map<String, Integer> viento$order() {
        throw new AssertionError();
    }
}
*///?}
