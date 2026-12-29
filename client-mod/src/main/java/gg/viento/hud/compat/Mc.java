package gg.viento.hud.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
//?} else {
/*import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
*///?}
/** Everything that Minecraft renamed or moved between versions, in one place. */
public final class Mc {
    private Mc() {
    }

    //? if >=1.21.11 {
    public static Identifier id(String namespace, String path) {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }
    //?} else if >=1.21 {
    /*public static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
    *///?} else {
    /*public static ResourceLocation id(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }
    *///?}

    // ------------------------------------------------------------------ texts

    public static MutableComponent lit(String s) {
        //? if >=1.19 {
        return Component.literal(s);
        //?} else {
        /*return new net.minecraft.network.chat.TextComponent(s);
        *///?}
    }

    /** Text from the language files. */
    public static MutableComponent tr(String key, Object... args) {
        //? if >=1.19 {
        return Component.translatable(key, args);
        //?} else {
        /*return new net.minecraft.network.chat.TranslatableComponent(key, args);
        *///?}
    }

    /** The same as a plain string; the key itself when there is no text. */
    public static String str(String key, Object... args) {
        return I18n.get(key, args);
    }

    // ------------------------------------------------------------------ screens, chat, HUD state

    /** The loading picture is still on screen (textures, texts and shaders are not ready yet). */
    public static boolean loading(Minecraft mc) {
        //? if >=26.2 {
        return mc.gui.overlay() != null;
        //?} else {
        /*return mc.getOverlay() != null;
        *///?}
    }

    public static Screen screen(Minecraft mc) {
        //? if >=26.2 {
        return mc.gui.screen();
        //?} else {
        /*return mc.screen;
        *///?}
    }

    public static void setScreen(Minecraft mc, Screen s) {
        //? if >=26.2 {
        mc.gui.setScreen(s);
        //?} else {
        /*mc.setScreen(s);
        *///?}
    }

    /** Vanilla "open this link?" question, then back to the given screen. */
    public static void confirmLink(Minecraft mc, Screen back, String url) {
        //? if >=26 {
        ConfirmLinkScreen.confirmLinkNow(back, java.net.URI.create(url), true);
        //?} else {
        /*setScreen(mc, new ConfirmLinkScreen(ok -> {
            if (ok) Util.getPlatform().openUri(url);
            setScreen(mc, back);
        }, url, true));
        *///?}
    }

    /** Self-test only: opens "Create New World". */
    public static void createWorldScreen(Minecraft mc) {
        //? if >=1.21.9 {
        net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> { });
        //?} else if >=1.19 {
        /*net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, mc.screen);
        *///?} else if >=1.18.2 {
        /*mc.setScreen(net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.createFresh(mc.screen));
        *///?} else {
        /*mc.setScreen(net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.create(mc.screen));
        *///?}
    }

    /** Self-test only: clicks a button of a game screen (needed on 1.19.3). */
    public static void press(net.minecraft.client.gui.components.Button b) {
        //? if <1.21.9 {
        /*b.onPress();
        *///?}
    }

    public static void chat(Minecraft mc, Component c) {
        //? if >=26.2 {
        mc.gui.hud.getChat().addClientSystemMessage(c);
        //?} else if >=26 {
        /*mc.gui.getChat().addClientSystemMessage(c);
        *///?} else {
        /*mc.gui.getChat().addMessage(c);
        *///?}
    }

    /** Self-test only: what the chat screen does with "/cmd". */
    public static boolean sendCommand(Minecraft mc, String cmd) {
        //? if >=1.19.3 {
        mc.player.connection.sendCommand(cmd);
        //?} else if >=1.19.1 {
        /*mc.player.commandSigned(cmd, null);
        *///?} else if >=1.19 {
        /*mc.player.command(cmd);
        *///?} else {
        /*mc.player.chat("/" + cmd);
        *///?}
        return true;
    }

    /** True while the HUD must not be drawn (F1, F3). */
    public static boolean hudHidden(Minecraft mc) {
        //? if >=26.2 {
        return mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen();
        //?} else if >=1.20.2 {
        /*return mc.options.hideGui || mc.getDebugOverlay().showDebugScreen();
        *///?} else {
        /*return mc.options.hideGui || mc.options.renderDebug;
        *///?}
    }

    public static boolean focused(Minecraft mc) {
        //? if >=26 {
        return mc.getWindow().isFocused();
        //?} else {
        /*return mc.isWindowActive();
        *///?}
    }

    public static boolean realm(Minecraft mc, ServerData s) {
        //? if >=1.20.2 {
        return s != null && s.isRealm();
        //?} else {
        /*return mc.isConnectedToRealms();
        *///?}
    }

    // ------------------------------------------------------------------ input

    /** Mouse button as 0 = left, 1 = right (26.3 and newer use SDL numbers: 1 = left, 3 = right). */
    public static int button(int b) {
        if (b == LEFT_BUTTON) return 0;
        if (b == RIGHT_BUTTON) return 1;
        return b + 2;
    }

    /** A key binding in the Viento category (Keys lists them, OptionsMixin adds them to the game). */
    public static KeyMapping key(String name, int code) {
        String id = "key.viento-hud." + name;
        //? if >=26.3 {
        return new KeyMapping(id, InputConstants.Type.KEYBOARD, code, category());
        //?} else if >=1.21.9 {
        /*return new KeyMapping(id, InputConstants.Type.KEYSYM, code, category());
        *///?} else {
        /*gg.viento.hud.mixin.KeyMappingAccessor.viento$order().putIfAbsent("category.viento-hud", 100);
        return new KeyMapping(id, InputConstants.Type.KEYSYM, code, "category.viento-hud");
        *///?}
    }

    //? if >=1.21.9 {
    private static KeyMapping.Category category;

    private static KeyMapping.Category category() {
        if (category == null) category = KeyMapping.Category.register(id("viento-hud", "main"));
        return category;
    }
    //?}

    //? if >=26 {
    public static final int LEFT_BUTTON = InputConstants.MOUSE_BUTTON_LEFT;
    public static final int RIGHT_BUTTON = InputConstants.MOUSE_BUTTON_RIGHT;
    public static final int KEY_LEFT = InputConstants.KEY_LEFT;
    public static final int KEY_RIGHT = InputConstants.KEY_RIGHT;
    public static final int KEY_UP = InputConstants.KEY_UP;
    public static final int KEY_DOWN = InputConstants.KEY_DOWN;
    public static final int KEY_RSHIFT = InputConstants.KEY_RSHIFT;
    public static final int KEY_C = InputConstants.KEY_C;
    //?} else {
    /*public static final int LEFT_BUTTON = 0;
    public static final int RIGHT_BUTTON = 1;
    public static final int KEY_LEFT = 263;
    public static final int KEY_RIGHT = 262;
    public static final int KEY_UP = 265;
    public static final int KEY_DOWN = 264;
    public static final int KEY_RSHIFT = 344;
    public static final int KEY_C = 67;
    *///?}

    public static boolean shift(Minecraft mc) {
        //? if >=1.21.9 {
        return mc.hasShiftDown();
        //?} else {
        /*return Screen.hasShiftDown();
        *///?}
    }

    public static boolean ctrl(Minecraft mc) {
        //? if >=1.21.9 {
        return mc.hasControlDown();
        //?} else {
        /*return Screen.hasControlDown();
        *///?}
    }

    /** Self-test: third person, looking at the player's face. */
    public static void frontCamera(Minecraft mc) {
        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
    }

    // ------------------------------------------------------------------ options

    public static double gamma(Options o) {
        //? if >=1.19 {
        return o.gamma().get();
        //?} else {
        /*return o.gamma;
        *///?}
    }

    public static void gamma(Options o, double v) {
        //? if >=1.19 {
        ((gg.viento.hud.mixin.SimpleOptionAccessor) (Object) o.gamma()).viento$setValue(v);
        //?} else {
        /*o.gamma = v;
        *///?}
    }

    public static boolean toggleSneak(Options o) {
        //? if >=1.19 {
        return o.toggleCrouch().get();
        //?} else {
        /*return o.toggleCrouch;
        *///?}
    }

    public static void toggleSneak(Options o, boolean v) {
        //? if >=1.19 {
        if (o.toggleCrouch().get() != v) ((gg.viento.hud.mixin.SimpleOptionAccessor) (Object) o.toggleCrouch()).viento$setValue(v);
        //?} else {
        /*o.toggleCrouch = v;
        *///?}
    }

    // ------------------------------------------------------------------ game data

    /** Highest block light at which monsters still spawn. */
    //? if >=1.18 {
    public static final int SPAWN_LIGHT = 0;
    //?} else {
    /*public static final int SPAWN_LIGHT = 7;
    *///?}

    public static int fps(Minecraft mc) {
        //? if >=1.20 {
        return mc.getFps();
        //?} else {
        /*String s = mc.fpsString; // "143 fps T: ..."
        int end = s.indexOf(' ');
        try {
            return Integer.parseInt(end < 0 ? s : s.substring(0, end));
        } catch (NumberFormatException e) {
            return 0;
        }
        *///?}
    }

    public static Inventory inventory(Player p) {
        //? if >=1.17 {
        return p.getInventory();
        //?} else {
        /*return p.inventory;
        *///?}
    }

    public static float yaw(Player p) {
        //? if >=1.17 {
        return p.getYRot();
        //?} else {
        /*return p.yRot;
        *///?}
    }

    public static float pitch(Player p) {
        //? if >=1.17 {
        return p.getXRot();
        //?} else {
        /*return p.xRot;
        *///?}
    }

    public static Vec3 eye(Player p) {
        //? if >=1.17 {
        return p.getEyePosition();
        //?} else {
        /*return p.getEyePosition(1f);
        *///?}
    }

    public static int fuse(PrimedTnt e) {
        //? if >=1.17 {
        return e.getFuse();
        //?} else {
        /*return e.getLife();
        *///?}
    }

    public static net.minecraft.sounds.SoundEvent bell() {
        //? if >=1.19.3 {
        return net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value();
        //?} else {
        /*return net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL;
        *///?}
    }

    /** "minecraft:dark_forest", "" when unknown. */
    public static String biome(Level level, BlockPos pos) {
        //? if >=1.21.11 {
        return level.getBiome(pos).unwrapKey().map(k -> k.identifier().toString()).orElse("");
        //?} else if >=1.18.2 {
        /*return level.getBiome(pos).unwrapKey().map(k -> k.location().toString()).orElse("");
        *///?} else {
        /*ResourceLocation k = level.registryAccess().registryOrThrow(net.minecraft.core.Registry.BIOME_REGISTRY).getKey(level.getBiome(pos));
        return k == null ? "" : k.toString();
        *///?}
    }

    public static String effectName(MobEffectInstance e) {
        //? if >=1.20.5 {
        return e.getEffect().value().getDisplayName().getString();
        //?} else {
        /*return e.getEffect().getDisplayName().getString();
        *///?}
    }

    /** "minecraft:speed" */
    public static String effectId(MobEffectInstance e) {
        //? if >=1.21.11 {
        return e.getEffect().unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:luck");
        //?} else if >=1.20.5 {
        /*return e.getEffect().unwrapKey().map(k -> k.location().toString()).orElse("minecraft:luck");
        *///?} else if >=1.19.3 {
        /*return String.valueOf(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect()));
        *///?} else {
        /*return String.valueOf(net.minecraft.core.Registry.MOB_EFFECT.getKey(e.getEffect()));
        *///?}
    }

    public static boolean infinite(MobEffectInstance e) {
        //? if >=1.19.4 {
        return e.isInfiniteDuration();
        //?} else {
        /*return e.getDuration() >= 32767; // what the game itself showed as "**:**"
        *///?}
    }

    public static long dayTime(Level level) {
        //? if >=26 {
        return level.getDefaultClockTime();
        //?} else {
        /*return level.getDayTime();
        *///?}
    }

    /** Remaining cooldown, 0..1. */
    public static float cooldown(ItemCooldowns cd, ItemStack st) {
        //? if >=1.21.2 {
        return cd.getCooldownPercent(st, 0f);
        //?} else {
        /*return cd.getCooldownPercent(st.getItem(), 0f);
        *///?}
    }

    // ------------------------------------------------------------------ system, screenshots, chat buttons

    public static boolean windows() {
        return Util.getPlatform() == Util.OS.WINDOWS;
    }

    public static void openFolder(File dir) {
        //? if >=26 {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        String cmd = windows() ? "explorer.exe" : os.contains("mac") ? "open" : "xdg-open";
        try {
            new ProcessBuilder(cmd, dir.getAbsolutePath()).start();
        } catch (java.io.IOException e) {
            gg.viento.hud.VientoHud.LOG.warn("Could not open folder", e);
        }
        //?} else {
        /*Util.getPlatform().openFile(dir);
        *///?}
    }

    public static Executor io() {
        return Util.ioPool();
    }

    public static void screenshot(Minecraft mc, Consumer<NativeImage> then) {
        //? if >=26.2 {
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), img -> mc.execute(() -> then.accept(img)));
        //?} else if >=1.21.5 {
        /*Screenshot.takeScreenshot(mc.getMainRenderTarget(), img -> mc.execute(() -> then.accept(img)));
        *///?} else {
        /*then.accept(shoot(mc));
        *///?}
    }

    //? if <1.21.5 {
    /*private static NativeImage shoot(Minecraft mc) {
        //? if >=1.18 {
        return Screenshot.takeScreenshot(mc.getMainRenderTarget());
        //?} else if >=1.17 {
        /^// Written out: the game's own method has other parameters in 1.17 than in 1.17.1.
        com.mojang.blaze3d.pipeline.RenderTarget screen = mc.getMainRenderTarget();
        NativeImage img = new NativeImage(screen.width, screen.height, false);
        com.mojang.blaze3d.systems.RenderSystem.bindTexture(screen.getColorTextureId());
        img.downloadTexture(0, true);
        img.flipY();
        return img;
        ^///?} else {
        /^return Screenshot.takeScreenshot(mc.getMainRenderTarget().width, mc.getMainRenderTarget().height, mc.getMainRenderTarget());
        ^///?}
    }
    *///?}

    /** Chat button that runs a command (given without the slash). */
    public static ClickEvent runCommand(String cmd) {
        //? if >=1.21.6 {
        return new ClickEvent.RunCommand(cmd);
        //?} else if >=1.21.5 {
        /*return new ClickEvent.RunCommand("/" + cmd);
        *///?} else {
        /*return new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/" + cmd);
        *///?}
    }

    public static ClickEvent openFile(File f) {
        //? if >=1.21.5 {
        return new ClickEvent.OpenFile(f.getAbsolutePath());
        //?} else {
        /*return new ClickEvent(ClickEvent.Action.OPEN_FILE, f.getAbsolutePath());
        *///?}
    }

    public static HoverEvent hoverText(Component c) {
        //? if >=1.21.5 {
        return new HoverEvent.ShowText(c);
        //?} else {
        /*return new HoverEvent(HoverEvent.Action.SHOW_TEXT, c);
        *///?}
    }
}
