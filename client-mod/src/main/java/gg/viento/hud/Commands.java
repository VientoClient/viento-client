package gg.viento.hud;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import gg.viento.hud.compat.Mc;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Client-side chat commands (never sent to the server, see PacketListenerMixin):
 *   /viento                                            opens the module menu
 *   /viento timer 5m | 90s | 1h30m | 2:30 | stop | pause
 *   /viento stopwatch start | pause | reset
 *   /viento shot copy | save | folder | open <file>   (buttons of the F2 message)
 */
public final class Commands {
    private static final CommandDispatcher<Object> OWN = new CommandDispatcher<>();
    /** Set by "/viento": the menu opens on the next tick, after the chat screen has closed. */
    static boolean openMenu;

    static {
        OWN.register(Commands.<Object>tree());
    }

    private Commands() {
    }

    /** Command text without the slash. True: it was ours and must not reach the server. */
    public static boolean run(String cmd) {
        if (!cmd.equals("viento") && !cmd.startsWith("viento ")) return false;
        try {
            OWN.execute(cmd.trim(), new Object());
        } catch (CommandSyntaxException e) {
            say(Mc.lit(String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED));
        }
        return true;
    }

    /** Adds our commands to the ones the server sent, for the suggestions while typing. */
    static void suggest(Minecraft mc) {
        //? if <26.4 {
        if (mc.getConnection() != null) addTo(mc.getConnection().getCommands());
        //?}
    }

    private static <S> void addTo(CommandDispatcher<S> d) {
        if (d.getRoot().getChild("viento") == null) d.register(Commands.<S>tree());
    }

    private static int say(Component t) {
        Mc.chat(Minecraft.getInstance(), Mc.lit("[Viento] ").withStyle(ChatFormatting.AQUA).append(t));
        return 1;
    }

    private static <S> LiteralArgumentBuilder<S> lit(String s) {
        return LiteralArgumentBuilder.literal(s);
    }

    private static <S> RequiredArgumentBuilder<S, String> text(String s) {
        return RequiredArgumentBuilder.argument(s, StringArgumentType.greedyString());
    }

    private static <S> LiteralArgumentBuilder<S> tree() {
        return Commands.<S>lit("viento")
                .executes(c -> {
                    openMenu = true;
                    return 1;
                })
                .then(Commands.<S>lit("timer")
                        .executes(c -> {
                            Timers.timerToggle();
                            return say(Mc.tr(Timers.timerPaused() ? "viento-hud.timer.paused" : "viento-hud.timer.started", Timers.format(Timers.timerLeftMs())));
                        })
                        .then(Commands.<S>lit("stop").executes(c -> {
                            Timers.timerStop();
                            return say(Mc.tr("viento-hud.timer.stopped"));
                        }))
                        .then(Commands.<S>lit("pause").executes(c -> {
                            if (Timers.timerRunning()) Timers.timerToggle();
                            return say(Mc.tr("viento-hud.timer.paused", Timers.format(Timers.timerLeftMs())));
                        }))
                        .then(Commands.<S>text("time").executes(c -> {
                            int sec = Timers.parseDuration(StringArgumentType.getString(c, "time").replace(" ", ""));
                            if (sec <= 0) return say(Mc.tr("viento-hud.timer.bad").withStyle(ChatFormatting.RED));
                            Timers.timerStart(sec);
                            return say(Mc.tr("viento-hud.timer.started", Timers.format(sec * 1000L)));
                        })))
                .then(Commands.<S>lit("stopwatch")
                        .then(Commands.<S>lit("start").executes(c -> {
                            Timers.stopwatchStart();
                            return say(Mc.tr("viento-hud.stopwatch.start"));
                        }))
                        .then(Commands.<S>lit("pause").executes(c -> {
                            Timers.stopwatchPause();
                            return say(Mc.tr("viento-hud.stopwatch.pause"));
                        }))
                        .then(Commands.<S>lit("reset").executes(c -> {
                            Timers.stopwatchReset();
                            return say(Mc.tr("viento-hud.stopwatch.reset"));
                        })))
                .then(Commands.<S>lit("shot")
                        .then(Commands.<S>lit("copy").executes(c -> shot("copy")))
                        .then(Commands.<S>lit("save").executes(c -> shot("save")))
                        .then(Commands.<S>lit("folder").executes(c -> shot("folder")))
                        .then(Commands.<S>lit("open").then(Commands.<S>text("name").executes(c -> {
                            Shots.open(Minecraft.getInstance(), StringArgumentType.getString(c, "name"));
                            return 1;
                        }))));
    }

    private static int shot(String action) {
        Component err = Shots.handle(Minecraft.getInstance(), action);
        if (err != null) say(err);
        return 1;
    }
}
