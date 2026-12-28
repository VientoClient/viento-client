package gg.viento.hud.compat;

import gg.viento.hud.Modules;
import gg.viento.hud.Shots;
import gg.viento.hud.VientoHud;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ScreenshotEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Mouse;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.TextComponentString;

/** Minecraft 1.12.2: forwards Forge events to VientoHud. */
public final class ForgeEvents {
    /** The next field-of-view question is about the held item, which keeps its size while zooming. */
    private boolean hand;

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new ForgeEvents());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END) VientoHud.tick();
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent e) {
        hand = false;
        if (e.phase == TickEvent.Phase.START) VientoHud.frameStart();
        else VientoHud.frameEnd();
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post e) {
        if (e.getType() == RenderGameOverlayEvent.ElementType.ALL) VientoHud.drawHud();
    }

    @SubscribeEvent
    public void hide(RenderGameOverlayEvent.Pre e) {
        RenderGameOverlayEvent.ElementType type = e.getType();
        if (type == RenderGameOverlayEvent.ElementType.BOSSHEALTH && Modules.HIDE_BOSSBAR.active()
                || type == RenderGameOverlayEvent.ElementType.CROSSHAIRS && Modules.CROSSHAIR.active() && Modules.CROSSHAIR.replacesVanilla()
                || type == RenderGameOverlayEvent.ElementType.POTION_ICONS && Modules.HIDE_EFFECTS.active()
                ) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void hand(RenderHandEvent e) {
        hand = true;
    }

    @SubscribeEvent
    public void fov(EntityViewRenderEvent.FOVModifier e) {
        if (hand) hand = false;
        else e.setFOV(VientoHud.fov(e.getFOV()));
    }

    @SubscribeEvent
    public void mouse(MouseEvent e) {
        int button = e.getButton();
        if (button >= 0 && e.isButtonstate()) VientoHud.click(button);
        int wheel = e.getDwheel();
        if (wheel != 0 && VientoHud.wheel(wheel)) e.setCanceled(true);
    }

    /** Clicks inside menus count too. */
    @SubscribeEvent
    public void screenMouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        if (Mouse.getEventButton() >= 0 && Mouse.getEventButtonState()) VientoHud.click(Mouse.getEventButton());
    }

    @SubscribeEvent
    public void key(InputEvent.KeyInputEvent e) {
        VientoHud.keyInput();
    }

    @SubscribeEvent
    public void attack(AttackEntityEvent e) {
        VientoHud.onAttack(e.getEntityPlayer(), e.getTarget());
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void chat(ClientChatReceivedEvent e) {
        String stamp = VientoHud.chatStamp();
        // Not the short line above the hotbar.
        if (stamp == null || e.getType() == ChatType.GAME_INFO) return;
        e.setMessage(new TextComponentString(stamp).appendSibling(e.getMessage()));
    }

    @SubscribeEvent
    public void open(GuiOpenEvent e) {
        if (e.getGui() instanceof GuiIngameMenu && Shots.suppressPause()) e.setCanceled(true);
    }

    @SubscribeEvent
    public void screenshot(ScreenshotEvent e) {
        if (!Shots.takesF2()) return;
        // Not saved now; the game shows our message with the buttons instead of its own.
        e.setResultMessage(Mc.line(Shots.captured(e.getImage())));
        e.setCanceled(true);
        Mc.later(() -> Mc.chat(Shots.tip()));
    }
}
