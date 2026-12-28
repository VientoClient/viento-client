package gg.viento.hud;

import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.ForgeEvents;
import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Mc;
import gg.viento.hud.screen.MenuScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/** The mod itself: the Forge entry point, and what ForgeEvents forwards to. No version-specific code. */
@Mod(modid = "vientohud", name = "Viento HUD", version = "0.4.0", clientSideOnly = true, acceptableRemoteVersions = "*")
public final class VientoHud {
    public static final Logger LOG = LogManager.getLogger("viento-hud");

    private static boolean hidScoreboard;
    /** Values that are only changed while a frame is drawn, with what the player had. */
    private static float ownSensitivity;
    private static float setSensitivity;
    private static boolean slowed;
    private static int hurtTime;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        for (KeyBinding key : Keys.all()) ClientRegistry.registerKeyBinding(key);
        Config.loadLauncherMode();
        Config.load();
        Mc.registerCommand();
        ForgeEvents.register();
        LOG.info("Viento HUD loaded ({} modules, {} mode)", Modules.ALL.size(), Modules.lightMode ? "light" : "normal");
    }

    /** End of every client tick. */
    public static void tick() {
        while (Keys.MENU.isPressed()) Commands.openMenu = true;
        if (Commands.openMenu) {
            Commands.openMenu = false;
            Mc.setScreen(new MenuScreen(Mc.screen()));
        }
        while (Keys.STOPWATCH.isPressed()) Timers.stopwatchToggle();
        while (Keys.STOPWATCH_RESET.isPressed()) Timers.stopwatchReset();
        while (Keys.TIMER.isPressed()) Timers.timerToggle();
        Timers.tick();
        Shots.tick();
        Modules.updateServer();
        // The keyboard is read directly: another binding on the same key must not block the zoom.
        Modules.ZOOM.update(Modules.ZOOM.active() && Mc.screen() == null && (SelfTest.zoom || Modules.held(Keys.ZOOM.getKeyCode())));
        Modules.TOGGLE_SNEAK.sync();
        Modules.TOGGLE_SPRINT.sync();
        boolean hide = Modules.HIDE_SCOREBOARD.active();
        if (hide) GuiIngameForge.renderObjective = false;
        else if (hidScoreboard) GuiIngameForge.renderObjective = true;
        hidScoreboard = hide;
        for (HudModule m : Modules.ALL) {
            if (m.active()) m.tick();
        }
        if (SelfTest.ON) SelfTest.tick();
    }

    /** Before the world of a frame is drawn. */
    public static void frameStart() {
        Shots.frame();
        Modules.FULLBRIGHT.frameStart();
        Modules.ZOOM.frameStart();
        double k = Modules.ZOOM.mouseScale();
        if (k != 1.0) {
            // The game turns with (s * 0.6 + 0.2)^3, so the sensitivity is scaled through the cube root.
            ownSensitivity = Mc.settings().mouseSensitivity;
            setSensitivity = (float) (((ownSensitivity * 0.6 + 0.2) * Math.cbrt(k) - 0.2) / 0.6);
            Mc.settings().mouseSensitivity = setSensitivity;
            slowed = true;
        }
        hurtTime = 0;
        if (Modules.NO_HURTCAM.active() && Mc.player() != null) {
            // The camera shake is worked out from this timer; it gets its value back after the frame.
            hurtTime = Mc.player().hurtTime;
            Mc.player().hurtTime = 0;
        }
    }

    /** End of every frame, the game's framebuffer holds the finished picture. */
    public static void frameEnd() {
        if (SelfTest.ON) SelfTest.frameEnd();
        Modules.FULLBRIGHT.frameEnd();
        Modules.ZOOM.frameEnd();
        if (slowed) {
            slowed = false;
            if (Mc.settings().mouseSensitivity == setSensitivity) Mc.settings().mouseSensitivity = ownSensitivity;
        }
        if (hurtTime != 0 && Mc.player() != null) Mc.player().hurtTime = hurtTime;
        hurtTime = 0;
    }

    /** Draws all active HUD modules, after the game's own HUD. */
    public static void drawHud() {
        // Our own screens draw what they need; anything behind them would only make them hard to read.
        if (!Mc.inWorld() || Mc.settings().hideGUI || Mc.settings().showDebugInfo || Mc.screen() instanceof BaseScreen) return;
        Gfx g = new Gfx();
        g.begin();
        if (Modules.CROSSHAIR.active()) Modules.CROSSHAIR.drawInGame(g);
        for (HudModule m : Modules.ALL) {
            if (m.active() && m.hasHud()) m.show(g);
        }
        g.end();
    }

    /** The field of view of the world (not of the held item). */
    public static float fov(float fov) {
        float z = Modules.ZOOM.factor();
        float out = z == 1f ? fov : fov / z;
        if (SelfTest.ON) SelfTest.lastFov = out;
        return out;
    }

    /** Mouse wheel while playing: true = used by the zoom (the hotbar does not scroll). */
    public static boolean wheel(int delta) {
        return Modules.ZOOM.onWheel(delta);
    }

    public static void click(int button) {
        Clicks.press(button);
        if (Mc.screen() == null && Mc.settings().keyBindSneak.getKeyCode() == button - 100) {
            Modules.TOGGLE_SNEAK.pressed();
            Modules.TOGGLE_SNEAK.sync();
        }
    }

    /** After a key event while playing. */
    public static void keyInput() {
        int sneak = Mc.settings().keyBindSneak.getKeyCode();
        if (sneak > 0 && Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent() && Keyboard.getEventKey() == sneak) {
            Modules.TOGGLE_SNEAK.pressed();
        }
        Modules.TOGGLE_SNEAK.sync();
    }

    /** The player hit something. Only read for the Combo / Reach displays. */
    public static void onAttack(EntityPlayer player, Entity target) {
        if (player != Mc.player()) return;
        if (Modules.COMBO.active()) Modules.COMBO.onHit();
        if (Modules.REACH.active()) Modules.REACH.onHit(player, target);
    }

    /** "[14:05] " in front of an arriving chat message, or null. */
    public static String chatStamp() {
        return Modules.CHAT_TIME.active() ? "\u00a77[" + Modules.CHAT_TIME.stamp() + "] \u00a7r" : null;
    }
}
