package gg.viento.hud;

import com.mojang.blaze3d.platform.InputConstants;
import gg.viento.hud.compat.Mc;
import java.util.Arrays;
import net.minecraft.client.KeyMapping;

/** Viento's key bindings; OptionsMixin adds them to the game's list before the saved keys are read. */
public final class Keys {
    /** The player has a zoom mod of their own: it gets the C key, ours is not listed and has no key. */
    private static final boolean OTHER_ZOOM = Modules.Zoom.OTHER_ZOOM;
    public static final KeyMapping MENU = Mc.key("menu", Mc.KEY_RSHIFT);
    public static final KeyMapping ZOOM = Mc.key("zoom", OTHER_ZOOM ? InputConstants.UNKNOWN.getValue() : Mc.KEY_C);
    public static final KeyMapping STOPWATCH = Mc.key("stopwatch", InputConstants.UNKNOWN.getValue());
    public static final KeyMapping STOPWATCH_RESET = Mc.key("stopwatch_reset", InputConstants.UNKNOWN.getValue());
    public static final KeyMapping TIMER = Mc.key("timer", InputConstants.UNKNOWN.getValue());

    private Keys() {
    }

    public static KeyMapping[] addTo(KeyMapping[] all) {
        if (Arrays.asList(all).contains(MENU)) return all;
        KeyMapping[] ours = OTHER_ZOOM ? new KeyMapping[] {MENU, STOPWATCH, STOPWATCH_RESET, TIMER} : new KeyMapping[] {MENU, ZOOM, STOPWATCH, STOPWATCH_RESET, TIMER};
        KeyMapping[] out = Arrays.copyOf(all, all.length + ours.length);
        System.arraycopy(ours, 0, out, all.length, ours.length);
        return out;
    }
}
