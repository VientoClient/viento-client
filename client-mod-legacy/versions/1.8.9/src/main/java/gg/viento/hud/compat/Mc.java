package gg.viento.hud.compat;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

/** Minecraft 1.8.9: everything whose name or type differs between versions. */
public final class Mc {
    public static final boolean HAS_OFFHAND = false;
    public static final boolean HAS_COOLDOWNS = false;
    /** The game draws effect icons on the HUD itself (from 1.9). */
    public static final boolean HAS_EFFECT_ICONS = false;

    /** Forge can hold back an F2 picture (ScreenshotEvent, from 1.9). */
    public static final boolean HAS_SCREENSHOT_EVENT = false;

    private Mc() {
    }

    public static Minecraft mc() {
        return Minecraft.getMinecraft();
    }

    public static GameSettings settings() {
        return mc().gameSettings;
    }

    public static EntityPlayerSP player() {
        return mc().thePlayer;
    }

    public static WorldClient world() {
        return mc().theWorld;
    }

    public static boolean inWorld() {
        return player() != null && world() != null;
    }

    public static NetHandlerPlayClient connection() {
        return mc().getNetHandler();
    }

    public static FontRenderer font() {
        return mc().fontRendererObj;
    }

    public static int fps() {
        return Minecraft.getDebugFPS();
    }

    public static GuiScreen screen() {
        return mc().currentScreen;
    }

    public static void setScreen(GuiScreen screen) {
        mc().displayGuiScreen(screen);
    }

    public static File gameDir() {
        return mc().mcDataDir;
    }

    public static File configDir() {
        return new File(gameDir(), "config");
    }

    public static void quit() {
        mc().shutdown();
    }

    /** Runs on the game thread. */
    public static void later(Runnable task) {
        mc().addScheduledTask(task);
    }

    // ------------------------------------------------------------------ texts, keys, mods

    /** Text from the language files; the key itself when there is no text. */
    public static String str(String key, Object... args) {
        return net.minecraft.client.resources.I18n.format(key, args);
    }

    public static KeyBinding key(String name, int code, boolean inGameOnly) {
        KeyBinding key = new KeyBinding("key.viento-hud." + name, code, "category.viento-hud");
        return key;
    }

    public static boolean isModLoaded(String id) {
        return Loader.isModLoaded(id);
    }

    public static boolean hasOptiFine() {
        return FMLClientHandler.instance().hasOptifine();
    }

    public static void registerCommand() {
        ClientCommandHandler.instance.registerCommand(new VientoCommand());
    }

    // ------------------------------------------------------------------ chat

    /** A chat line only the player sees. */
    public static void chat(String text) {
        if (player() != null) add(new ChatComponentText(text));
    }

    /** A line of parts: {text} or {text, command run on click, hover text}. */
    public static void chat(String[][] parts) {
        if (player() != null) add(line(parts));
    }

    private static void add(IChatComponent c) {
        mc().ingameGUI.getChatGUI().printChatMessage(c);
    }

    static IChatComponent line(String[][] parts) {
        IChatComponent all = new ChatComponentText("");
        for (String[] p : parts) {
            IChatComponent c = new ChatComponentText(p[0]);
            if (p.length > 1) {
                c.getChatStyle().setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, p[1]));
                c.getChatStyle().setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(p[2])));
            }
            all.appendSibling(c);
        }
        return all;
    }

    // ------------------------------------------------------------------ items

    public static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.getItem() == null;
    }

    public static int count(ItemStack stack) {
        return stack.stackSize;
    }

    /** 0 boots, 1 leggings, 2 chestplate, 3 helmet. */
    public static ItemStack armor(int slot) {
        return player().inventory.armorInventory[slot];
    }

    public static ItemStack held(EntityPlayer p) {
        return p.getHeldItem();
    }

    public static ItemStack offhand(EntityPlayer p) {
        return null;
    }

    /** Remaining cooldown, 0..1. */
    public static float cooldown(ItemStack stack) {
        return 0f;
    }

    // ------------------------------------------------------------------ effects

    public static boolean infinite(PotionEffect e) {
        return e.getIsPotionDurationMax() || e.getDuration() >= 32767;
    }

    public static int effectIcon(PotionEffect e) {
        int id = e.getPotionID();
        Potion p = id >= 0 && id < Potion.potionTypes.length ? Potion.potionTypes[id] : null;
        return p != null && p.hasStatusIcon() ? p.getStatusIconIndex() : -1;
    }

    /** Icon of "speed" or "strength", for the editor's example. */
    public static int sampleIcon(String name) {
        return (name.equals("speed") ? Potion.moveSpeed : Potion.damageBoost).getStatusIconIndex();
    }

    // ------------------------------------------------------------------ world

    public static int light(boolean sky) {
        EntityPlayerSP p = player();
        BlockPos pos = new BlockPos(p.posX, p.getEntityBoundingBox().minY, p.posZ);
        return world().getLightFor(sky ? EnumSkyBlock.SKY : EnumSkyBlock.BLOCK, pos);
    }

    public static String biome() {
        BlockPos pos = new BlockPos(player());
        return world().getBiomeGenForCoords(pos).biomeName;
    }

    /** Distance from the eyes to the hit box. */
    public static double reach(EntityPlayer p, Entity target) {
        AxisAlignedBB b = target.getEntityBoundingBox();
        double y = p.posY + p.getEyeHeight();
        double dx = Math.max(Math.max(b.minX - p.posX, 0), p.posX - b.maxX);
        double dy = Math.max(Math.max(b.minY - y, 0), y - b.maxY);
        double dz = Math.max(Math.max(b.minZ - p.posZ, 0), p.posZ - b.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Ticks left on the nearest-to-exploding primed TNT around the player, -1 = none. */
    public static int tntFuse(double radius) {
        int fuse = -1;
        for (EntityTNTPrimed e : world().getEntitiesWithinAABB(EntityTNTPrimed.class, player().getEntityBoundingBox().expand(radius, radius, radius))) {
            int f = e.fuse;
            if (fuse < 0 || f < fuse) fuse = f;
        }
        return fuse;
    }

    public static void bell(float volume, float pitch) {
        player().playSound("note.pling", volume, pitch);
    }

    /** The player's and the server's resource packs, the one on top last. */
    public static List<String> packNames() {
        List<String> out = new ArrayList<>();
        ResourcePackRepository packs = mc().getResourcePackRepository();
        for (ResourcePackRepository.Entry e : packs.getRepositoryEntries()) out.add(e.getResourcePackName());
        if (packs.getResourcePackInstance() != null) out.add(packs.getResourcePackInstance().getPackName());
        return out;
    }

    // ------------------------------------------------------------------ self-test

    /** "speed" or "strength" on this side only, so the pictures show real effects. */
    public static void addEffect(String name, int ticks, int amplifier) {
        player().addPotionEffect(new PotionEffect(name.equals("speed") ? Potion.moveSpeed.id : Potion.damageBoost.id, ticks, amplifier));
    }

    /** Saves the game picture to screenshots/name. */
    public static void screenshot(String name) {
        ScreenShotHelper.saveScreenshot(gameDir(), name, mc().displayWidth, mc().displayHeight, mc().getFramebuffer());
    }

    /** New flat creative world. */
    public static void createWorld(String folder) {
        mc().launchIntegratedServer(folder, folder,
                new WorldSettings(1L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
    }
}
