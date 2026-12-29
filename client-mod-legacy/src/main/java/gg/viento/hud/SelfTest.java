package gg.viento.hud;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import gg.viento.hud.compat.BaseScreen;
import gg.viento.hud.compat.Mc;
import gg.viento.hud.screen.EditScreen;
import gg.viento.hud.screen.MenuScreen;
import gg.viento.hud.screen.ModuleSettingsScreen;
import gg.viento.hud.screen.PresetScreen;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.resources.Language;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.GuiIngameForge;

/**
 * Developer check (-Dviento.selftest=true, used by selftest.ps1; the window is never visible).
 * Creates a temporary world, draws the HUD, checks zoom, keys, commands, options, places and share
 * codes, uses the menu and the editor with the mouse, opens every Viento screen, saves pictures
 * (screenshots/selftest-*.png, also in Turkish) and quits. Does nothing in normal play.
 */
final class SelfTest {
    static final boolean ON = Boolean.getBoolean("viento.selftest");
    private static final int STEP = 6;
    private static final float OWN_GAMMA = 0.37f;

    /** Holds the zoom without the key. */
    static boolean zoom;
    static float lastFov;

    private static final List<String> NAMES = new ArrayList<>();
    private static final List<Supplier<BaseScreen>> SCREENS = new ArrayList<>();
    private static final List<String> SHOTS = new ArrayList<>();
    private static float gammaInFrame;
    private static int frameWait;
    private static float sensitivityInFrame;
    private static float normalFov;
    private static float ownSensitivity;
    private static String wantShot;
    private static boolean done;
    private static int waited;
    private static int ticks;
    private static int turkish;

    private SelfTest() {
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException("SELFTEST " + what);
    }

    static void tick() {
        if (done) return;
        try {
            step();
        } catch (Throwable t) {
            fail(t);
        }
    }

    static void frameEnd() {
        if (done) return;
        // Still the values of the frame: VientoHud puts them back after this.
        gammaInFrame = Mc.settings().gammaSetting;
        sensitivityInFrame = Mc.settings().mouseSensitivity;
        if (wantShot == null) return;
        String name = "selftest-" + wantShot + ".png";
        wantShot = null;
        try {
            Mc.screenshot(name);
            SHOTS.add(name);
        } catch (Throwable t) {
            fail(t);
        }
    }

    private static void fail(Throwable t) {
        done = true;
        VientoHud.LOG.error("SELFTEST FAIL", t);
        Mc.quit();
    }

    private static void shot(String name) {
        wantShot = name;
    }

    private static void screen(String name, Supplier<BaseScreen> s) {
        NAMES.add(name);
        SCREENS.add(s);
    }

    private static int width() {
        return new gg.viento.hud.compat.Gfx().screenWidth();
    }

    private static int height() {
        return new gg.viento.hud.compat.Gfx().screenHeight();
    }

    private static void step() throws Exception {
        if (!Mc.inWorld()) {
            check(++waited < 2400, "no world after 2 minutes, screen: " + Mc.screen());
            if (waited == 40) Mc.createWorld("selftest" + System.currentTimeMillis());
            return;
        }
        ticks++;
        if (turkish > 0) {
            turkishPictures();
            return;
        }
        if (ticks == 1) start();
        if (ticks < 60) {
            early();
            return;
        }
        if (ticks == 60) {
            check(lastFov < normalFov / 2, "zoom: " + normalFov + " -> " + lastFov);
            check(sensitivityInFrame < ownSensitivity && Mc.settings().mouseSensitivity == ownSensitivity,
                    "slow mouse while zoomed: " + ownSensitivity + " frame " + sensitivityInFrame + " now " + Mc.settings().mouseSensitivity);
            check(Mc.settings().keyBindSprint.isKeyDown(), "sprint key not held");
            check(!GuiIngameForge.renderObjective, "scoreboard not hidden");
            VientoHud.LOG.info("SELFTEST hud ok, zoom {} -> {}", normalFov, lastFov);
            shot("all");
            return;
        }
        if (ticks == 61) Presets.apply("survival");
        int t = ticks - 62;
        if (t < 0) return;
        int i = t / STEP;
        int phase = t % STEP;
        if (i == 0 && phase == STEP - 1) {
            shot("menu");
            return;
        }
        if (t == STEP) menuClicks();
        if (t == STEP * 2) drag();
        if (i >= SCREENS.size() && Modules.HIDE_SCOREBOARD.enabled) {
            zoom = false;
            Modules.HIDE_SCOREBOARD.enabled = false;
            Mc.setScreen(null);
        } else if (i >= SCREENS.size()) {
            check(GuiIngameForge.renderObjective, "scoreboard not back");
            language("tr_tr");
            turkish = 1;
        } else if (phase == 0 && t > 0) {
            Mc.setScreen(SCREENS.get(i).get());
        } else if (t == 0) {
            Mc.setScreen(SCREENS.get(0).get());
        } else if (phase == STEP - 2 && i > 0) {
            shot(NAMES.get(i));
        } else if (phase == STEP - 3 && "layouts".equals(NAMES.get(i))) {
            pill();
        } else if (phase == STEP - 1 && "layouts".equals(NAMES.get(i))) {
            Servers.clear();
            Config.save();
        }
    }

    private static void start() {
        check(Mc.isModLoaded("vientohud"), "mod list");
        check(!Modules.byId("fps").name().contains("viento"), "language file");
        for (HudModule m : Modules.ALL) m.resetAll();
        Modules.lightMode = false;
        Presets.apply("full");
        screen("menu", () -> new MenuScreen(null));
        screen("edit", () -> new EditScreen(null));
        screen("settings", () -> new ModuleSettingsScreen(null, Modules.byId("coords")));
        screen("layouts", () -> new PresetScreen(null));
        screen("menu2", () -> new MenuScreen(null) {
            @Override
            public void initGui() {
                super.initGui();
                wheel(0, 0, -5);
            }
        });
        screen("menu3", () -> new MenuScreen(null) {
            @Override
            public void initGui() {
                super.initGui();
                wheel(0, 0, -100);
            }
        });
        for (HudModule m : Modules.ALL) screen("set-" + m.id, () -> new ModuleSettingsScreen(null, m));
        ownSensitivity = Mc.settings().mouseSensitivity;
    }

    /** Something to show: armor, a held stack and two effects (after the server has sent the inventory). */
    private static void gear() {
        String[] armor = {"diamond_boots", "diamond_leggings", "diamond_chestplate", "diamond_helmet"};
        for (int i = 0; i < armor.length; i++) {
            Mc.player().inventory.setInventorySlotContents(36 + i, new ItemStack(Item.getByNameOrId("minecraft:" + armor[i])));
        }
        Mc.player().inventory.setInventorySlotContents(0, new ItemStack(Item.getByNameOrId("minecraft:arrow"), 32));
        Mc.addEffect("speed", 1800, 1);
        Mc.addEffect("strength", 900, 0);
    }

    /** Ticks without a Viento screen. */
    private static void early() throws Exception {
        if (ticks == 27) {
            check(Mc.screen() instanceof MenuScreen, "/viento did not open the menu: " + Mc.screen());
            VientoHud.LOG.info("SELFTEST commands ok");
        }
        Mc.setScreen(null);
        if (ticks == 10) gear();
        if (ticks == 20) {
            check(!Mc.isEmpty(Mc.armor(3)) && Modules.byId("armor").w > 0, "armor not shown");
            shot("hud");
        }
        if (ticks == 22) {
            check(java.util.Arrays.asList(Mc.settings().keyBindings).contains(Keys.MENU), "keys not in the controls");
            Mc.settings().gammaSetting = OWN_GAMMA;
            Modules.FULLBRIGHT.enabled = true;
            gammaInFrame = -1;
        }
        if (ticks == 24 && gammaInFrame < 0 && ++frameWait < 200) { // a busy PC runs several ticks without a frame
            ticks--;
            return;
        }
        if (ticks == 24) options();
        if (ticks == 26) commands();
        if (ticks == 28) {
            places();
            servers();
            for (HudModule m : Modules.ALL) m.enabled = m == Modules.TOGGLE_SNEAK;
            Modules.TOGGLE_SNEAK.pressed();
        }
        if (ticks == 30) {
            check(Mc.settings().keyBindSneak.isKeyDown(), "sneak not latched");
            Modules.TOGGLE_SNEAK.pressed();
        }
        if (ticks == 31) {
            check(!Mc.settings().keyBindSneak.isKeyDown(), "sneak not released");
            VientoHud.LOG.info("SELFTEST sneak ok");
        }
        if (ticks == 33) {
            // Turned on in the menu while something is already there.
            HudModule fps = Modules.byId("fps");
            HudModule biome = Modules.byId("biome");
            for (HudModule m : Modules.ALL) m.enabled = m == fps;
            biome.resetAll();
            fps.moveTo(biome.offX, biome.offY, width(), height());
            biome.toggle();
        }
        if (ticks == 39) {
            HudModule biome = Modules.byId("biome");
            check(biome.anchorX == 0 && biome.offX == 4 && biome.offY == 4, "free spot: " + biome.offX + " " + biome.offY);
            for (HudModule m : Modules.ALL) m.enabled = true;
            normalFov = lastFov;
            check(normalFov > 0, "FOV event never fired");
        }
        if (ticks == 40) attack();
        if (ticks == 41) {
            Mc.player().sendChatMessage("Viento HUD self-test");
            if (Mc.HAS_SCREENSHOT_EVENT) f2();
        }
        if (ticks > 42) zoom = true;
        if (ticks == 55 && Mc.HAS_SCREENSHOT_EVENT) {
            File[] saved = new File(Mc.gameDir(), "screenshots").listFiles((d, n) -> n.startsWith("20"));
            check(saved != null && saved.length == 1 && saved[0].length() > 0, "F2 save");
            VientoHud.LOG.info("SELFTEST screenshot save ok");
        }
    }

    private static String optionsText() throws IOException {
        return new String(Files.readAllBytes(new File(Mc.gameDir(), "options.txt").toPath()), StandardCharsets.UTF_8);
    }

    /** Brightness is only raised while a frame is drawn, so options.txt always gets the player's value. */
    private static void options() throws Exception {
        check(gammaInFrame == Modules.Fullbright.MAX, "brightness not raised in the frame: " + gammaInFrame);
        check(Mc.settings().gammaSetting == OWN_GAMMA, "brightness left raised: " + Mc.settings().gammaSetting);
        Mc.settings().saveOptions();
        String text = optionsText();
        check(text.contains("gamma:" + OWN_GAMMA), "brightness written to options.txt");
        check(text.contains("key_key.viento-hud.zoom:"), "keys not in options.txt");
        Modules.FULLBRIGHT.enabled = false;
        VientoHud.LOG.info("SELFTEST options ok");
    }

    private static void commands() {
        check(ClientCommandHandler.instance.executeCommand(Mc.player(), "/viento timer 2:30") != 0, "command not known");
        check(Timers.timerRunning() && Timers.timerSeconds == 150, "chat command did not arrive");
        Timers.timerStop();
        ClientCommandHandler.instance.executeCommand(Mc.player(), "/viento stopwatch reset");
        ClientCommandHandler.instance.executeCommand(Mc.player(), "/viento nonsense");
        ClientCommandHandler.instance.executeCommand(Mc.player(), "/viento");
    }

    /** Right side stays right in a bigger window, old files are read, a share code brings everything back. */
    private static void places() {
        HudModule m = Modules.byId("coords");
        int sw = width();
        int sh = height();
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
        check(new File(Mc.configDir(), "viento-hud.json").length() > 0, "config file");
        Config.apply(new Gson().fromJson("{\"coords\":{\"x\":4,\"y\":36,\"color\":2},\"nothing\":{}}", JsonObject.class));
        m.place(sw, sh);
        check(m.x == 4 && m.y == 36 && !m.unanchored && m.color == 2, "file of an older version");
        check(Modules.strict("mc.hypixel.net:25565") && Modules.strict("HYPIXEL.net.") && !Modules.strict("nothypixel.net"), "strict servers");
        Modules.onStrictServer = true;
        Modules.TOGGLE_SPRINT.enabled = Modules.REACH.enabled = true;
        check(!Modules.TOGGLE_SPRINT.active() && !Modules.REACH.active(), "not blocked on a strict server");
        Modules.onStrictServer = false;
        m.resetAll();
        VientoHud.LOG.info("SELFTEST places ok ({} modules)", Modules.ALL.size());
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
            java.nio.file.Path file = Mc.configDir().toPath().resolve("viento-hud.json");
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

    /** A hit on a stand that only this side knows: Combo and Reach must hear of it. */
    private static void attack() {
        EntityArmorStand stand = new EntityArmorStand(Mc.world());
        stand.setPosition(Mc.player().posX + 2, Mc.player().posY, Mc.player().posZ);
        Mc.mc().playerController.attackEntity(Mc.player(), stand);
        check(Modules.COMBO.count() == 1 && Modules.REACH.last() > 0, "hit not seen: " + Modules.COMBO.count() + " " + Modules.REACH.last());
        VientoHud.LOG.info("SELFTEST hit ok, reach {}", String.format("%.2f", Modules.REACH.last()));
    }

    /** What F2 does after the game took the picture (the key itself cannot be pressed here). */
    private static void f2() {
        String[][] message = Shots.captured(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB));
        Mc.chat(message);
        Commands.run(new String[] {"shot", "save"});
    }

    /** On the first card of the menu (FPS): left click switches it, right click opens its settings. */
    private static void menuClicks() {
        HudModule fps = Modules.ALL.get(0);
        MenuScreen menu = (MenuScreen) Mc.screen();
        int[] at = menu.firstCard();
        menu.press(at[0], at[1], 0);
        boolean off = !fps.enabled;
        menu.press(at[0], at[1], 0);
        menu.press(at[0], at[1], 1);
        check(off && fps.enabled && Mc.screen() instanceof ModuleSettingsScreen, "menu clicks: off=" + off + " on=" + fps.enabled + " screen=" + Mc.screen());
        VientoHud.LOG.info("SELFTEST clicks ok");
    }

    /** Drags the first box near the right edge: it must snap to the 4 px margin and stay there. */
    private static void drag() {
        EditScreen edit = (EditScreen) Mc.screen();
        HudModule fps = Modules.byId("fps");
        int sw = width();
        List<HudModule> on = new ArrayList<>();
        for (HudModule m : Modules.ALL) {
            if (m.enabled) on.add(m);
            m.enabled = m == fps; // nothing else to snap to
        }
        edit.press(fps.x + 3, fps.y + 3, 0);
        edit.dragTo(sw - fps.screenW() - 4 - 2 + 3, 113);
        edit.letGo();
        check(fps.anchorX == 2 && fps.offX == 4, "editor drag: anchor " + fps.anchorX + " off " + fps.offX);
        fps.resetPlace();
        for (HudModule m : on) m.enabled = true;
        VientoHud.LOG.info("SELFTEST editor ok");
        for (HudModule m : Modules.ALL) m.enabled = m == fps;
        group(edit);
        for (HudModule m : Modules.ALL) m.enabled = on.contains(m);
    }

    /** A rectangle around two boxes, then both dragged far out: same step, both still on the screen. */
    private static void group(EditScreen edit) {
        HudModule a = Modules.byId("fps");
        HudModule b = Modules.byId("coords");
        boolean was = b.enabled;
        b.enabled = true;
        int sw = width();
        int sh = height();
        a.moveTo(40, 40, sw, sh);
        b.moveTo(60, 80, sw, sh);
        int ax = a.x;
        int ay = a.y;
        int bx = b.x;
        int by = b.y;
        edit.press(20, 20, 0);
        edit.dragTo(100, 90);
        edit.letGo();
        edit.press(a.x + 3, a.y + 3, 0);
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
    private static void pill() {
        Servers.join("play.example.net");
        PresetScreen s = (PresetScreen) Mc.screen();
        int[] at = s.ownSpot();
        s.press(at[0], at[1], 0);
        check(Servers.own(), "server pill");
        VientoHud.LOG.info("SELFTEST server pill ok");
    }

    private static void language(String code) {
        for (Language l : Mc.mc().getLanguageManager().getLanguages()) {
            if (!l.getLanguageCode().equalsIgnoreCase(code)) continue;
            Mc.mc().getLanguageManager().setCurrentLanguage(l);
            Mc.settings().language = l.getLanguageCode();
            Mc.mc().refreshResources();
            return;
        }
        check(false, "no language " + code);
    }

    private static void turkishPictures() {
        int t = turkish++;
        if (t == 1) {
            check(Modules.byId("coords").name().equals("Koordinatlar"), "Turkish file: " + Modules.byId("coords").name());
            for (HudModule m : Modules.ALL) m.resetAll();
            Presets.apply("full");
            Mc.setScreen(null);
        } else if (t == 30) {
            shot("tr-hud");
        } else if (t == 34) {
            Mc.setScreen(new MenuScreen(null));
        } else if (t == 40) {
            shot("tr-menu");
        } else if (t == 44) {
            Mc.setScreen(new ModuleSettingsScreen(null, Modules.byId("zoom")));
        } else if (t == 50) {
            shot("tr-settings");
        } else if (t == 54) {
            Mc.setScreen(new PresetScreen(null));
        } else if (t == 60) {
            shot("tr-layouts");
        } else if (t == 64) {
            for (String name : SHOTS) check(new File(Mc.gameDir(), "screenshots/" + name).length() > 0, "no picture " + name);
            done = true;
            VientoHud.LOG.info("SELFTEST OK ({} screens, {} pictures)", SCREENS.size(), SHOTS.size());
            Mc.quit();
        }
    }
}
