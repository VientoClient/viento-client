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
                servers();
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
            if (!emotes(mc, ticks - 60 - screens.size() * STEP)) return;
            VientoHud.LOG.info("SELFTEST OK ({} screens)", screens.size());
            mc.stop();
        } else if ((ticks - 60) % STEP == 1) {
            Mc.setScreen(mc, screens.get(i).get());
        } else if ((ticks - 60) % STEP == STEP - 1 && i < 4) {
            shot(mc, new String[] {"menu", "edit", "settings", "layouts"}[i]);
            if (i == 1) drag(mc);
            if (i == 3) {
                Servers.clear();
                Config.save();
            }
        } else if ((ticks - 60) % STEP == STEP - 2 && i == 3) {
            pill(mc);
        }
    }

    /** Own layout per server: names, leaving and joining, the file, a broken file. */
    private static void servers() {
        check("play.example.net".equals(Servers.key(" Play.Example.NET.:25565 ")) && "a.example:25566".equals(Servers.key("a.example:25566")), "server key");
        check(Servers.key(null) == null && Servers.key("  ") == null && Servers.key(new String(new char[256]).replace('\0', 'a')) == null, "no server key");
        Servers.clear();
        HudModule fps = Modules.byId("fps");
        fps.color = 1;
        Servers.turnOn();
        check(!Servers.available() && !Servers.own(), "own layout without a server");
        Servers.join("a.example");
        check(Servers.available() && !Servers.own(), "join");
        Servers.turnOn();
        check(Servers.own(), "turn on");
        fps.color = 2;
        check(!Config.toJson().has("_servers"), "servers in a share code");
        Servers.join(null);
        check(fps.color == 1 && !Servers.own(), "leave: " + fps.color);
        Servers.join("A.example:25565");
        check(fps.color == 2 && Servers.own(), "rejoin: " + fps.color);
        // As after a restart, with the file saved while on the server.
        Config.save();
        Servers.clear();
        fps.color = 5;
        Config.load();
        check(fps.color == 1, "general HUD in the file: " + fps.color);
        Servers.join("a.example");
        check(fps.color == 2, "server HUD in the file: " + fps.color);
        Servers.turnOff();
        check(fps.color == 1 && !Servers.own() && Presets.undo != null, "turn off");
        Presets.undo();
        check(Servers.own() && fps.color == 2, "undo turn off: " + fps.color);
        Presets.undo();
        check(!Servers.own() && fps.color == 1, "undo again: " + fps.color);
        Presets.undo();
        Servers.join(null);
        check(!Servers.own() && fps.color == 1, "leave after undo: " + fps.color);
        Servers.join("a.example");
        check(Servers.own() && fps.color == 2, "rejoin after undo: " + fps.color);
        Servers.clear();
        try {
            java.nio.file.Path file = Loader.configDir().resolve("viento-hud.json");
            Files.write(file, "{\"_servers\":[1]}".getBytes(StandardCharsets.UTF_8));
            Config.load();
            Files.write(file, ("{\"fps\":{\"color\":3},\"_servers\":{\"bad\":5,\"b.example\":{\"fps\":\"x\",\"coords\":{\"color\":\"zz\"}},"
                    + "\"c.example\":{\"fps\":{\"color\":4}}}}").getBytes(StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        Config.load();
        check(fps.color == 3, "general HUD next to broken entries: " + fps.color);
        Servers.join("c.example");
        check(fps.color == 4, "good entry: " + fps.color);
        Servers.join("b.example");
        check(Servers.own() && fps.color == 3, "broken entry: " + fps.color);
        Servers.clear();
        fps.color = 0;
        Modules.byId("coords").color = 0;
        Presets.undo = null;
        Config.save();
        VientoHud.LOG.info("SELFTEST servers ok");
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
        group(mc, edit);
    }

    /** A rectangle around two boxes, then both dragged far out: same step, both still on the screen. */
    private static void group(Minecraft mc, EditScreen edit) {
        HudModule a = Modules.byId("fps");
        HudModule b = Modules.byId("coords");
        boolean was = b.enabled;
        b.enabled = true;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        a.moveTo(40, 40, sw, sh);
        b.moveTo(60, 80, sw, sh);
        int ax = a.x;
        int ay = a.y;
        int bx = b.x;
        int by = b.y;
        edit.press(20, 20, Mc.LEFT_BUTTON);
        edit.dragTo(100, 90);
        edit.letGo();
        edit.press(a.x + 3, a.y + 3, Mc.LEFT_BUTTON);
        edit.dragTo(sw * 3, sh * 3);
        edit.letGo();
        int dx = a.x - ax;
        int dy = a.y - ay;
        check(dx > 0 && dy > 0 && b.x - bx == dx && b.y - by == dy, "group drag: " + dx + " " + dy + " / " + (b.x - bx) + " " + (b.y - by));
        check(a.x + a.screenW() <= sw && b.x + b.screenW() <= sw && a.y + a.screenH() <= sh && b.y + b.screenH() <= sh, "group off the screen");
        a.resetPlace();
        b.resetPlace();
        b.enabled = was;
        VientoHud.LOG.info("SELFTEST group ok");
    }

    /** Clicks the server pill of the layouts screen. */
    private static void pill(Minecraft mc) {
        Servers.join("play.example.net");
        PresetScreen s = (PresetScreen) Mc.screen(mc);
        int[] at = s.ownSpot();
        s.press(at[0], at[1], Mc.LEFT_BUTTON);
        check(Servers.own(), "server pill");
        VientoHud.LOG.info("SELFTEST server pill ok");
    }

    // ------------------------------------------------------------------ Emotecraft, only when it and our emotes are there

    private static final String[] PLAY = {"viento-sit", "viento-cheer", "viento-cartwheel"};
    /** A hidden window can run with 4 FPS and one tick of this test per frame, so the pictures go by the clock. */
    private static final long EMOTE_MS = 1000;
    private static int emoteNo;
    private static long emoteStart;

    private static Class<?> modClass(String name) {
        try {
            return Class.forName(name, false, SelfTest.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private static File[] emoteFiles(Minecraft mc) {
        File[] files = new File(mc.gameDirectory, "emotes").listFiles((d, n) -> n.startsWith("viento-") && n.endsWith(".json"));
        return files == null ? new File[0] : files;
    }

    /** The loaded emote of emotes/<name>.json, null when Emotecraft does not have it. */
    private static Object emote(Minecraft mc, Class<?> holder, File file) throws Exception {
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        String uuid = new com.google.gson.Gson().fromJson(text, com.google.gson.JsonObject.class).get("uuid").getAsString();
        return holder.getMethod("getEmoteFromUuid", java.util.UUID.class).invoke(null, java.util.UUID.fromString(uuid));
    }

    /** One tick of the emote check, "t" counts from 0; true when there is nothing left to do. */
    private static boolean emotes(Minecraft mc, int t) {
        Class<?> holder = modClass("io.github.kosmx.emotes.main.EmoteHolder");
        File[] files = emoteFiles(mc);
        if (holder == null || files.length == 0) return true;
        Mc.setScreen(mc, null);
        try {
            if (t == 0) {
                StringBuilder missing = new StringBuilder();
                for (File f : files) if (emote(mc, holder, f) == null) missing.append(' ').append(f.getName());
                // Emotecraft fills its list twice at the start, on two threads: rarely some are missing.
                check(missing.length() == 0, "emotes not loaded:" + missing);
                VientoHud.LOG.info("SELFTEST emotes ok, {}", files.length);
                for (HudModule m : Modules.ALL) m.enabled = false;
                Mc.frontCamera(mc);
                return false;
            }
            if (emoteNo >= PLAY.length) return true;
            Class<?> play = modClass("io.github.kosmx.emotes.main.network.ClientEmotePlay");
            check(play != null, "no ClientEmotePlay");
            if (emoteStart == 0) {
                Object e = emote(mc, holder, new File(mc.gameDirectory, "emotes/" + PLAY[emoteNo] + ".json"));
                check(e != null, "emote not loaded: " + PLAY[emoteNo]);
                play.getMethod("clientStartLocalEmote", holder).invoke(null, e);
                emoteStart = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - emoteStart >= EMOTE_MS) {
                shot(mc, "emote-" + PLAY[emoteNo].substring("viento-".length()));
                play.getMethod("clientStopLocalEmote").invoke(null);
                emoteNo++;
                emoteStart = 0;
            }
            return false;
        } catch (Exception e) {
            VientoHud.LOG.error("SELFTEST emote", e);
            check(false, "emotes: " + e);
            return true;
        }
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
