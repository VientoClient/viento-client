package gg.viento.hud;

import gg.viento.hud.compat.Mc;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/** Viento's key bindings (registered with Forge, so the game loads and saves them). */
public final class Keys {
    public static final KeyBinding MENU = Mc.key("menu", Keyboard.KEY_RSHIFT, false);
    public static final KeyBinding ZOOM = Mc.key("zoom", Keyboard.KEY_C, true);
    public static final KeyBinding STOPWATCH = Mc.key("stopwatch", Keyboard.KEY_NONE, false);
    public static final KeyBinding STOPWATCH_RESET = Mc.key("stopwatch_reset", Keyboard.KEY_NONE, false);
    public static final KeyBinding TIMER = Mc.key("timer", Keyboard.KEY_NONE, false);

    private Keys() {
    }

    static KeyBinding[] all() {
        if (Modules.Zoom.OTHER_ZOOM) return new KeyBinding[] {MENU, STOPWATCH, STOPWATCH_RESET, TIMER};
        return new KeyBinding[] {MENU, ZOOM, STOPWATCH, STOPWATCH_RESET, TIMER};
    }
}
