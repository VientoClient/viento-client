package gg.viento.hud.mixin;

//? if <26 {
/*import gg.viento.hud.Config;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

// Borderless fullscreen: F11 makes a borderless window the size of the monitor instead of an exclusive
// fullscreen window. An exclusive fullscreen window minimizes itself when focus moves elsewhere
// (for example a click on a second screen, Spacedesk, an overlay); a borderless one stays on screen.
// Opt out with {"_window": {"exclusive": true}} in config/viento-hud.json.
@Mixin(Window.class)
public abstract class WindowMixin {
    @Shadow private int x;
    @Shadow private int y;
    @Shadow private int width;
    @Shadow private int height;

    @Unique private boolean viento$borderless;

    // Never create the window in exclusive fullscreen; setMode() makes it borderless right after.
    // Forge and NeoForge can hand over their own loading window instead, then this one does not run.
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"), index = 3, require = 0)
    private long viento$createWindowed(long monitor) {
        if (Boolean.getBoolean("viento.selftest")) GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        return Config.exclusiveFullscreen() ? monitor : 0L;
    }

    // While borderless, report "on a monitor" so the windowed size is not overwritten with the fullscreen one.
    @Redirect(method = "setMode", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwGetWindowMonitor(J)J"))
    private long viento$monitor(long window) {
        long m = GLFW.glfwGetWindowMonitor(window);
        return m == 0L && viento$borderless ? 1L : m;
    }

    @Redirect(method = "setMode", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSetWindowMonitor(JJIIIII)V", ordinal = 0))
    private void viento$fullscreen(long window, long monitor, int px, int py, int w, int h, int refresh) {
        if (Config.exclusiveFullscreen()) {
            viento$borderless = false;
            GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
            GLFW.glfwSetWindowMonitor(window, monitor, px, py, w, h, refresh);
            return;
        }
        int[] mx = new int[1];
        int[] my = new int[1];
        GLFW.glfwGetMonitorPos(monitor, mx, my);
        GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
        int mw = mode != null ? mode.width() : w;
        int mh = mode != null ? mode.height() : h;
        viento$borderless = true;
        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowMonitor(window, 0L, mx[0], my[0], mw, mh, GLFW.GLFW_DONT_CARE);
        this.x = mx[0];
        this.y = my[0];
        this.width = mw;
        this.height = mh;
    }

    @Redirect(method = "setMode", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSetWindowMonitor(JJIIIII)V", ordinal = 1))
    private void viento$windowed(long window, long monitor, int px, int py, int w, int h, int refresh) {
        if (viento$borderless) {
            viento$borderless = false;
            GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
        }
        GLFW.glfwSetWindowMonitor(window, monitor, px, py, w, h, refresh);
    }
}
*///?}
