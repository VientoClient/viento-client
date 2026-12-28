package gg.viento.hud;

import gg.viento.hud.compat.Mc;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Client-side chat commands (Forge's ClientCommandHandler, never sent to the server):
 *   /viento                                            opens the module menu
 *   /viento timer 5m | 90s | 1h30m | 2:30 | stop | pause
 *   /viento stopwatch start | pause | reset
 *   /viento shot copy | save | folder | open <file>   (buttons of the F2 message)
 */
public final class Commands {
    /** Set by "/viento": the menu opens on the next tick, after the chat screen has closed. */
    static boolean openMenu;

    private Commands() {
    }

    /** The words after "/viento". */
    public static void run(String[] args) {
        String first = args.length == 0 ? "" : args[0];
        String second = args.length < 2 ? "" : args[1];
        if (args.length == 0) {
            openMenu = true;
        } else if (first.equals("timer")) {
            timer(args);
        } else if (first.equals("stopwatch") && second.equals("start")) {
            Timers.stopwatchStart();
            say(Mc.str("viento-hud.stopwatch.start"));
        } else if (first.equals("stopwatch") && second.equals("pause")) {
            Timers.stopwatchPause();
            say(Mc.str("viento-hud.stopwatch.pause"));
        } else if (first.equals("stopwatch") && second.equals("reset")) {
            Timers.stopwatchReset();
            say(Mc.str("viento-hud.stopwatch.reset"));
        } else if (first.equals("shot") && (second.equals("copy") || second.equals("save") || second.equals("folder"))) {
            Shots.handle(second);
        } else if (first.equals("shot") && second.equals("open") && args.length > 2) {
            Shots.open(String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
        } else {
            usage();
        }
    }

    private static void timer(String[] args) {
        String second = args.length < 2 ? "" : args[1];
        if (args.length == 1) {
            Timers.timerToggle();
            say(Mc.str(Timers.timerPaused() ? "viento-hud.timer.paused" : "viento-hud.timer.started", Timers.format(Timers.timerLeftMs())));
        } else if (second.equals("stop")) {
            Timers.timerStop();
            say(Mc.str("viento-hud.timer.stopped"));
        } else if (second.equals("pause")) {
            if (Timers.timerRunning()) Timers.timerToggle();
            say(Mc.str("viento-hud.timer.paused", Timers.format(Timers.timerLeftMs())));
        } else {
            int sec = Timers.parseDuration(String.join("", Arrays.copyOfRange(args, 1, args.length)));
            if (sec <= 0) {
                say("\u00a7c" + Mc.str("viento-hud.timer.bad"));
                return;
            }
            Timers.timerStart(sec);
            say(Mc.str("viento-hud.timer.started", Timers.format(sec * 1000L)));
        }
    }

    private static void usage() {
        say("\u00a7c/viento [timer <5m|stop|pause> | stopwatch <start|pause|reset>]");
    }

    private static void say(String text) {
        Mc.chat("\u00a7b[Viento] \u00a7r" + text);
    }

    /** Words offered by the Tab key. */
    public static List<String> options(String[] args) {
        if (args.length <= 1) return Arrays.asList("timer", "stopwatch");
        if (args.length == 2 && args[0].equals("timer")) return Arrays.asList("stop", "pause", "5m");
        if (args.length == 2 && args[0].equals("stopwatch")) return Arrays.asList("start", "pause", "reset");
        return Collections.emptyList();
    }
}
