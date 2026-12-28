package gg.viento.hud;

import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Loader;
import gg.viento.hud.compat.Mc;
import gg.viento.hud.mixin.SelfTestWorldMixin;
import gg.viento.hud.screen.EditScreen;
import gg.viento.hud.screen.MenuScreen;
import gg.viento.hud.screen.ModuleSettingsScreen;
import gg.viento.hud.screen.PresetScreen;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Developer check (-Dviento.selftest=true, used by selftest.ps1; the window stays hidden).
 * Applies every mixin, creates a world, draws all HUD modules, checks zoom, keys, commands, options,
 * places and share codes, uses the menu and the editor with the mouse, opens every Viento screen,
 * saves a few pictures (selftest-*.png) and quits. Does nothing in normal play.
 */
final class SelfTest {
    static final boolean ON = Boolean.getBoolean("viento.selftest");
    private static final int STEP = 6;

    private static List<Supplier<BaseScreen>> screens;
    private static int waited;
    private static int ticks;
    static int frames;
    private static int lastFrames;
    private static int idle;
    private static int again;

    private SelfTest() {
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException("SELFTEST " + what);
    }

    static void tick(Minecraft mc) {
        if (!ON) return;
        if (mc.player == null) {
            if (Mc.loading(mc)) return; // a world opened now would start without loot tables and shaders
            if (++waited == 40) {
                org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
                VientoHud.LOG.info("SELFTEST mixins ok on {}", Loader.name());
            }
            if (waited < 40 || waited % 20 != 0) return;
            Screen s = Mc.screen(mc);
            check(waited <= 2400, "no world after 2 minutes, screen: " + s);
            // The first-start screen can still replace ours while the game finishes loading, so try again.
            if (s instanceof SelfTestWorldMixin) {
                // Not again while a slow world is still opening: the game would wait for itself forever.
                if (mc.getSingleplayerServer() == null) ((SelfTestWorldMixin) s).viento$create();
            } else if (s instanceof ConfirmScreen) { // Forge 1.19.3 asks about experimental settings
                for (GuiEventListener b : s.children()) if (b instanceof Button) { Mc.press((Button) b); break; }
            } else if (mc.level == null && waited % 100 == 0) Mc.createWorldScreen(mc);
            return;
        }
        // A busy PC runs several ticks without drawing: the checks need a frame between two of them.
        if (ticks > 42 && ticks < 60) Modules.ZOOM.update(mc, true); // the key stays down in the ticks that are skipped too
        if (frames == lastFrames && ++idle < 200) return;
        lastFrames = frames;
        idle = 0;
        ticks++;
        if (ticks == 1) {
            check(Loader.isModLoaded("viento-hud"), "mod list");
            check(Files.isDirectory(Loader.configDir()), "config folder");
            check(!Modules.byId("fps").name().getString().contains("viento"), "language file");
            for (HudModule m : Modules.ALL) m.resetAll();
            Modules.lightMode = false;
            Presets.apply("full");
            screens = new ArrayList<>();
            screens.add(() -> new MenuScreen(null));
            screens.add(() -> new EditScreen(null));
            screens.add(() -> new ModuleSettingsScreen(null, Modules.byId("coords")));
            screens.add(() -> new PresetScreen(null));
            for (HudModule m : Modules.ALL) screens.add(() -> new ModuleSettingsScreen(null, m));
        }
        if (ticks < 60) {
            Mc.setScreen(mc, null);
            if (ticks == 20) shot(mc, "hud");
            if (ticks == 24) options(mc);
            if (ticks == 26) commands(mc);
            if (ticks == 28) {
                places(mc);
                for (HudModule m : Modules.ALL) m.enabled = true;
            }
            if (ticks == 34) {
                // Turned on in the menu while something is already there.
                HudModule fps = Modules.byId("fps");
                HudModule biome = Modules.byId("biome");
                for (HudModule m : Modules.ALL) m.enabled = m == fps;
                biome.resetAll();
                fps.moveTo(biome.offX, biome.offY, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                biome.toggle();
            }
            if (ticks == 40) {
                HudModule biome = Modules.byId("biome");
                check(biome.anchorX == 0 && biome.offX == 4 && biome.offY == 4, "free spot: " + biome.offX + " " + biome.offY);
                for (HudModule m : Modules.ALL) m.enabled = true;
            }
            if (ticks > 42) Modules.ZOOM.update(mc, true);
            return;
        }
        if (ticks == 60) {
            // The transition only moves when the game asks for the field of view, so this proves the hook runs.
            double k = Modules.ZOOM.mouseScale();
            // With another zoom mod (Ok Zoomer...) ours has to stay out of the way.
            check(Modules.Zoom.OTHER_ZOOM ? k == 1 : k <= 0.5, "zoom hook not called: " + k);
            check(mc.options.keySprint.isDown(), "sprint key not held");
            VientoHud.LOG.info("SELFTEST hud ok, zoom {}x", Math.round(1 / k));
            shot(mc, "all");
            Presets.apply("survival");
        }
        int i = (ticks - 60) / STEP;
        // A world screen asked for earlier can open late and replace ours: open ours again.
        if (i < screens.size() && (ticks - 60) % STEP > 1 && !(Mc.screen(mc) instanceof BaseScreen) && ++again < 5) {
            ticks = 60 + i * STEP;
            return;
        }
        if (ticks == 60 + STEP) menuClicks(mc);
        if (i >= screens.size()) {
            VientoHud.LOG.info("SELFTEST OK ({} screens)", i);
            mc.stop();
        } else if ((ticks - 60) % STEP == 1) {
            Mc.setScreen(mc, screens.get(i).get());
        } else if ((ticks - 60) % STEP == STEP - 1 && i < 4) {
            shot(mc, new String[] {"menu", "edit", "settings", "layouts"}[i]);
            if (i == 1) drag(mc);
        }
    }

    /** Values that modules set must not reach options.txt, and come back when the module is turned off. */
    private static void options(Minecraft mc) {
        check(java.util.Arrays.asList(mc.options.keyMappings).contains(Keys.MENU), "keys not in the controls");
        double before = Mc.gamma(mc.options);
        Modules.FULLBRIGHT.enabled = Modules.TOGGLE_SNEAK.enabled = true;
        Modules.FULLBRIGHT.sync(mc);
        Modules.TOGGLE_SNEAK.sync(mc);
        check(Mc.gamma(mc.options) == 15.0 && Mc.toggleSneak(mc.options), "brightness / sneak not set");
        mc.options.save();
        check(Mc.gamma(mc.options) == 15.0, "brightness lost while saving");
        try {
            String text = new String(Files.readAllBytes(new File(mc.gameDirectory, "options.txt").toPath()), StandardCharsets.UTF_8);
            check(!text.contains("gamma:15"), "brightness written to options.txt");
            check(!text.contains("toggleCrouch:true"), "sneak mode written to options.txt");
            check(text.contains("key_key.viento-hud.menu:"), "keys not in options.txt");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        Modules.FULLBRIGHT.enabled = Modules.TOGGLE_SNEAK.enabled = false;
        Modules.FULLBRIGHT.sync(mc);
        Modules.TOGGLE_SNEAK.sync(mc);
        check(Mc.gamma(mc.options) == before && !Mc.toggleSneak(mc.options), "old brightness / sneak mode not back");
        VientoHud.LOG.info("SELFTEST options ok");
    }

    private static void commands(Minecraft mc) {
        check(Mc.sendCommand(mc, "viento timer 2:30"), "command");
        check(Timers.timerRunning() && Timers.timerSeconds == 150, "chat command did not arrive");
        Timers.timerStop();
        check(Commands.run("viento nonsense") && !Commands.run("vientox") && !Commands.run("gamemode creative"), "command names");
        VientoHud.LOG.info("SELFTEST commands ok");
    }

    /** Right side stays right in a bigger window, old files are read, a share code brings everything back. */
    private static void places(Minecraft mc) {
        HudModule m = Modules.byId("coords");
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        m.moveTo(sw - m.screenW() - 7, sh - m.screenH() - 9, sw, sh);
        m.place(sw + 300, sh + 200);
        check(m.x == sw + 300 - m.screenW() - 7 && m.y == sh + 200 - m.screenH() - 9, "place in a bigger window");
        m.place(60, 40);
        check(m.x >= 0 && m.y >= 0, "place in a small window");
        String code = Config.code();
        m.resetAll();
        m.color = 3;
        check(!Config.useCode("VHUD1-abc") && !Config.useCode(null) && Config.useCode(code), "share code");
        check(m.anchorX == 2 && m.offX == 7 && m.offY == 9 && m.color == 0, "share code values");
        com.google.gson.JsonObject old = new com.google.gson.Gson().fromJson("{\"coords\":{\"x\":4,\"y\":36,\"color\":2}}", com.google.gson.JsonObject.class);
        Config.apply(old);
        m.place(sw, sh);
        check(m.x == 4 && m.y == 36 && !m.unanchored && m.color == 2, "file of an older version");
        check(Modules.strict("mc.hypixel.net:25565") && Modules.strict("HYPIXEL.net.") && !Modules.strict("nothypixel.net"), "strict servers");
        m.resetAll();
        VientoHud.LOG.info("SELFTEST places ok");
    }

    /** On the first card of the menu (FPS): left click switches it, right click opens its settings. */
    private static void menuClicks(Minecraft mc) {
        HudModule fps = Modules.ALL.get(0);
        MenuScreen menu = (MenuScreen) Mc.screen(mc);
        int[] at = menu.firstCard();
        menu.press(at[0], at[1], Mc.LEFT_BUTTON);
        boolean off = !fps.enabled;
        menu.press(at[0], at[1], Mc.LEFT_BUTTON);
        menu.press(at[0], at[1], Mc.RIGHT_BUTTON);
        check(off && fps.enabled && Mc.screen(mc) instanceof ModuleSettingsScreen, "menu clicks: off=" + off + " on=" + fps.enabled + " screen=" + Mc.screen(mc));
        VientoHud.LOG.info("SELFTEST clicks ok");
    }

    /** Drags the first box near the right edge: it must snap to the 4 px margin and stay there. */
    private static void drag(Minecraft mc) {
        EditScreen edit = (EditScreen) Mc.screen(mc);
        HudModule fps = Modules.byId("fps");
        int sw = mc.getWindow().getGuiScaledWidth();
        for (HudModule m : Modules.ALL) m.enabled = m == fps; // nothing else to snap to
        edit.press(fps.x + 3, fps.y + 3, Mc.LEFT_BUTTON);
        edit.dragTo(sw - fps.screenW() - 4 - 2 + 3, 113);
        edit.letGo();
        check(fps.anchorX == 2 && fps.offX == 4, "editor drag: anchor " + fps.anchorX + " off " + fps.offX);
        VientoHud.LOG.info("SELFTEST editor ok");
    }

    private static void shot(Minecraft mc, String name) {
        Mc.screenshot(mc, img -> {
            try {
                img.writeToFile(new File(mc.gameDirectory, "selftest-" + name + ".png"));
                img.close();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
