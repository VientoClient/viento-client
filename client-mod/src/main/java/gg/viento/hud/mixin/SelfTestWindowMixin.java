package gg.viento.hud.mixin;

//? if >=26 {
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only loaded by the developer self-test: hides the game window (before 26 WindowMixin does it). */
@Mixin(Window.class)
public abstract class SelfTestWindowMixin {
    @Shadow
    public abstract long handle();

    //? if >=26.4 {
    /*@Inject(method = "show", at = @At("HEAD"), cancellable = true)
    private void viento$hide(CallbackInfo ci) {
        ci.cancel();
    }
    *///?} else {
    @Inject(method = "<init>*", at = @At("RETURN"))
    private void viento$hide(CallbackInfo ci) {
        //? if >=26.3 {
        org.lwjgl.sdl.SDLVideo.SDL_HideWindow(handle());
        //?} else {
        /*org.lwjgl.glfw.GLFW.glfwHideWindow(handle());
        *///?}
    }
    //?}
}
//?}
