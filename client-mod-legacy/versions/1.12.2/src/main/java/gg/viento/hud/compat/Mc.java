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
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.world.GameType;
import net.minecraftforge.client.settings.KeyConflictContext;

/** Minecraft 1.12.2: everything whose name or type differs between versions. */
public final class Mc {
    public static final boolean HAS_OFFHAND = true;
    public static final boolean HAS_COOLDOWNS = true;
    /** The game draws effect icons on the HUD itself (from 1.9). */
    public static final boolean HAS_EFFECT_ICONS = true;

    /** Forge can hold back an F2 picture (ScreenshotEvent, from 1.9). */
    public static final boolean HAS_SCREENSHOT_EVENT = true;

    private Mc() {
    }

    public static Minecraft mc() {
        return Minecraft.getMinecraft();
    }

    public static GameSettings settings() {
        return mc().gameSettings;
    }

    public static EntityPlayerSP player() {
        return mc().player;
    }

    public static WorldClient world() {
        return mc().world;
    }

    public static boolean inWorld() {
        return player() != null && world() != null;
    }

    public static NetHandlerPlayClient connection() {
        return mc().getConnection();
    }

    public static FontRenderer font() {
        return mc().fontRenderer;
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
        return mc().gameDir;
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
        // "Save hotbar" of creative mode is on C too; this one only counts while playing.
        if (inGameOnly) key.setKeyConflictContext(KeyConflictContext.IN_GAME);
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
        if (player() != null) add(new TextComponentString(text));
    }

    /** A line of parts: {text} or {text, command run on click, hover text}. */
    public static void chat(String[][] parts) {
        if (player() != null) add(line(parts));
    }

    private static void add(ITextComponent c) {
        mc().ingameGUI.getChatGUI().printChatMessage(c);
    }

    static ITextComponent line(String[][] parts) {
        ITextComponent all = new TextComponentString("");
        for (String[] p : parts) {
            ITextComponent c = new TextComponentString(p[0]);
            if (p.length > 1) {
                c.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, p[1]));
                c.getStyle().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentString(p[2])));
            }
            all.appendSibling(c);
        }
        return all;
    }

    // ------------------------------------------------------------------ items

    public static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.isEmpty();
    }

    public static int count(ItemStack stack) {
        return stack.getCount();
    }

    /** 0 boots, 1 leggings, 2 chestplate, 3 helmet. */
    public static ItemStack armor(int slot) {
        return player().inventory.armorInventory.get(slot);
    }

    public static ItemStack held(EntityPlayer p) {
        return p.getHeldItemMainhand();
    }

    public static ItemStack offhand(EntityPlayer p) {
        return p.getHeldItemOffhand();
    }

    /** Remaining cooldown, 0..1. */
    public static float cooldown(ItemStack stack) {
        return player().getCooldownTracker().getCooldown(stack.getItem(), 0f);
    }

    // ------------------------------------------------------------------ effects

    public static boolean infinite(PotionEffect e) {
        return e.getIsPotionDurationMax() || e.getDuration() >= 32767;
    }

    public static int effectIcon(PotionEffect e) {
        Potion p = e.getPotion();
        return p != null && p.hasStatusIcon() ? p.getStatusIconIndex() : -1;
    }

    /** Icon of "speed" or "strength", for the editor's example. */
    public static int sampleIcon(String name) {
        return (name.equals("speed") ? MobEffects.SPEED : MobEffects.STRENGTH).getStatusIconIndex();
    }

    // ------------------------------------------------------------------ world

    public static int light(boolean sky) {
        EntityPlayerSP p = player();
        BlockPos pos = new BlockPos(p.posX, p.getEntityBoundingBox().minY, p.posZ);
        return world().getLightFor(sky ? EnumSkyBlock.SKY : EnumSkyBlock.BLOCK, pos);
    }

    public static String biome() {
        BlockPos pos = new BlockPos(player());
        return world().getBiome(pos).getBiomeName();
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
        for (EntityTNTPrimed e : world().getEntitiesWithinAABB(EntityTNTPrimed.class, player().getEntityBoundingBox().grow(radius, radius, radius))) {
            int f = e.getFuse();
            if (fuse < 0 || f < fuse) fuse = f;
        }
        return fuse;
    }

    public static void bell(float volume, float pitch) {
        player().playSound(SoundEvents.BLOCK_NOTE_BELL, volume, pitch);
    }

    /** The player's and the server's resource packs, the one on top last. */
    public static List<String> packNames() {
        List<String> out = new ArrayList<>();
        ResourcePackRepository packs = mc().getResourcePackRepository();
        for (ResourcePackRepository.Entry e : packs.getRepositoryEntries()) out.add(e.getResourcePackName());
        if (packs.getServerResourcePack() != null) out.add(packs.getServerResourcePack().getPackName());
        return out;
    }

    // ------------------------------------------------------------------ self-test

    /** "speed" or "strength" on this side only, so the pictures show real effects. */
    public static void addEffect(String name, int ticks, int amplifier) {
        player().addPotionEffect(new PotionEffect(name.equals("speed") ? MobEffects.SPEED : MobEffects.STRENGTH, ticks, amplifier));
    }

    /** Saves the game picture to screenshots/name. */
    public static void screenshot(String name) {
        ScreenShotHelper.saveScreenshot(gameDir(), name, mc().displayWidth, mc().displayHeight, mc().getFramebuffer());
    }

    /** New flat creative world. */
    public static void createWorld(String folder) {
        mc().launchIntegratedServer(folder, folder,
                new WorldSettings(1L, GameType.CREATIVE, false, false, WorldType.FLAT));
    }
}
