package gg.viento.hud;

import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Gfx;
import gg.viento.hud.compat.Loader;
import gg.viento.hud.compat.Mc;
import gg.viento.hud.screen.MenuScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** The mod itself. Loader-specific starts are in "entry"; the game calls in through the mixins. */
public final class VientoHud {
    public static final Logger LOG = LogManager.getLogger("viento-hud");
    private static boolean started;

    private VientoHud() {
    }

    public static void init() {
        if (started) return;
        started = true;
        Config.loadLauncherMode();
        Config.load();
        LOG.info("Viento HUD loaded ({} modules, {} mode, {})", Modules.ALL.size(), Modules.lightMode ? "light" : "normal", Loader.name());
    }

    /** End of every client tick (MinecraftMixin). */
    public static void tick(Minecraft mc) {
        if (!started) return;
        while (Keys.MENU.consumeClick()) Commands.openMenu = true;
        if (Commands.openMenu) {
            Commands.openMenu = false;
            Mc.setScreen(mc, new MenuScreen(Mc.screen(mc)));
        }
        while (Keys.STOPWATCH.consumeClick()) Timers.stopwatchToggle();
        while (Keys.STOPWATCH_RESET.consumeClick()) Timers.stopwatchReset();
        while (Keys.TIMER.consumeClick()) Timers.timerToggle();
        Commands.suggest(mc);
        Timers.tick(mc);
        Shots.tick();
        Modules.updateServer(mc);
        Modules.ZOOM.update(mc, Modules.ZOOM.active() && Keys.ZOOM.isDown() && Mc.screen(mc) == null);
        Modules.FULLBRIGHT.sync(mc);
        Modules.TOGGLE_SNEAK.sync(mc);
        Modules.TOGGLE_SPRINT.sync(mc);
        for (HudModule m : Modules.ALL) {
            if (m.active()) m.tick(mc);
        }
        SelfTest.tick(mc);
    }

    /** The player hit something (GameModeMixin). Only read for the Combo / Reach displays. */
    public static void onAttack(Player player, Entity target) {
        if (Modules.COMBO.active()) Modules.COMBO.onHit();
        if (Modules.REACH.active()) Modules.REACH.onHit(player, target);
    }

    /** Draws all active HUD modules, after the game's own HUD (GuiMixin, GameRendererMixin). */
    public static void drawHud(Gfx g) {
        if (SelfTest.ON) SelfTest.frames++;
        Minecraft mc = Minecraft.getInstance();
        // Our own screens draw what they need; anything behind them would only make them hard to read.
        if (!started || mc.player == null || mc.level == null || Mc.hudHidden(mc) || Mc.screen(mc) instanceof BaseScreen) return;
        if (Modules.CROSSHAIR.active()) Modules.CROSSHAIR.drawInGame(g, mc);
        for (HudModule m : Modules.ALL) {
            if (m.active() && m.hasHud()) m.show(g, mc);
        }
    }
}
