package gg.viento.hud;

import com.sun.jna.Native;
import com.sun.jna.win32.StdCallLibrary;
import gg.viento.hud.compat.Mc;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

/**
 * Screenshot helpers.
 * PrtScn / Win+Shift+S: no pause menu while the snipping overlay has focus.
 * F2: the shot is kept in memory and the chat offers [Copy] / [Save].
 */
public final class Shots {
    private static final int VK_SHIFT = 0x10;
    private static final int VK_SNAPSHOT = 0x2C;
    private static final int VK_LWIN = 0x5B;
    private static final int VK_RWIN = 0x5C;
    private static final int VK_S = 0x53;

    /** The one Windows call needed to see the snipping keys while the game has no focus. */
    private interface User32 extends StdCallLibrary {
        short GetAsyncKeyState(int key);
    }

    private static boolean windows = System.getProperty("os.name", "").startsWith("Windows");
    private static User32 user32;
    private static long lastSnipKey;
    private static boolean suppress;

    private static BufferedImage pending;
    private static long pendingTime;

    private Shots() {
    }

    private static boolean down(int vk) {
        return (user32.GetAsyncKeyState(vk) & 0x8001) != 0;
    }

    /** Called every frame. */
    static void frame() {
        if (!windows || !Modules.SNIP_FIX.active()) {
            suppress = false;
            return;
        }
        try {
            if (user32 == null) user32 = (User32) Native.loadLibrary("user32", User32.class);
            boolean snap = down(VK_SNAPSHOT);
            boolean win = down(VK_LWIN) || down(VK_RWIN);
            boolean winShiftS = win && down(VK_SHIFT) && down(VK_S);
            if (snap || winShiftS) lastSnipKey = System.currentTimeMillis();
        } catch (Throwable t) {
            VientoHud.LOG.warn("PrtScn fix is not available", t);
            windows = false;
            return;
        }
        if (Display.isActive()) {
            suppress = false;
        } else if (System.currentTimeMillis() - lastSnipKey < 2000) {
            suppress = true;
        }
    }

    /** The game wants to open the pause menu: true = not now. */
    public static boolean suppressPause() {
        return suppress && !Display.isActive();
    }

    /** True when this screenshot comes from the screenshot key and the module takes it over. */
    public static boolean takesF2() {
        int key = Mc.settings().keyBindScreenshot.getKeyCode();
        return Modules.F2_SHOT.active() && Mc.player() != null && key > 0 && Keyboard.isKeyDown(key);
    }

    /** Keeps the picture; returns the chat message with the buttons (parts for Mc.chat). */
    public static String[][] captured(BufferedImage image) {
        pending = image;
        pendingTime = System.currentTimeMillis();
        return new String[][] {
            {"\u00a7b[Viento] \u00a7f" + Mc.str("viento-hud.shot.taken") + " "},
            button("\u00a7a", "viento-hud.shot.copy", "copy"),
            {" "},
            button("\u00a7e", "viento-hud.shot.save", "save"),
            {" "},
            button("\u00a76", "viento-hud.shot.folder", "folder"),
        };
    }

    /** Sent after the buttons. */
    public static String tip() {
        return "\u00a77\u00a7o" + Mc.str("viento-hud.shot.tip");
    }

    private static String[] button(String color, String key, String action) {
        return new String[] {color + "\u00a7l[" + Mc.str(key) + "]", "/viento shot " + action, Mc.str(key + ".hover")};
    }

    static void handle(String action) {
        if (pending == null) {
            Mc.chat("\u00a7b[Viento] \u00a7c" + Mc.str("viento-hud.shot.none"));
            return;
        }
        BufferedImage img = pending;
        pending = null;
        boolean folder = action.equals("folder");
        boolean save = action.equals("save") || folder;
        boolean copy = action.equals("copy");
        File game = Mc.gameDir();
        new Thread(() -> {
            try {
                File dir = new File(game, "screenshots");
                dir.mkdirs();
                File target;
                if (save) {
                    target = uniqueName(dir);
                } else {
                    File tmp = new File(game, ".viento-tmp");
                    tmp.mkdirs();
                    target = File.createTempFile("clip", ".png", tmp);
                }
                ImageIO.write(img, "png", target);
                try {
                    if (copy) copyToClipboard(target);
                } finally {
                    if (!save) target.delete();
                }
                if (folder) showInFolder(target);
                File shown = target;
                Mc.later(() -> {
                    String head = "\u00a7b[Viento] ";
                    if (copy) Mc.chat(head + "\u00a7a" + Mc.str("viento-hud.shot.copied"));
                    if (save) {
                        Mc.chat(new String[][] {
                            {head + "\u00a7f" + Mc.str("viento-hud.shot.saved") + " "},
                            {"\u00a7n" + shown.getName(), "/viento shot open " + shown.getName(), Mc.str("viento-hud.shot.folder.hover")},
                        });
                    }
                });
            } catch (Exception e) {
                VientoHud.LOG.warn("Screenshot failed", e);
                Mc.later(() -> Mc.chat("\u00a7b[Viento] \u00a7c" + Mc.str("viento-hud.shot.failed", String.valueOf(e.getMessage()))));
            }
        }, "Viento screenshot").start();
    }

    /** Opens Explorer with the file selected (other systems: nothing). */
    private static void showInFolder(File f) {
        try {
            if (windows) new ProcessBuilder("explorer.exe", "/select,", f.getAbsolutePath()).start();
        } catch (Exception e) {
            VientoHud.LOG.warn("Could not open folder", e);
        }
    }

    /** "/viento shot open <name>": show an already saved shot. */
    static void open(String name) {
        File f = new File(new File(Mc.gameDir(), "screenshots"), name);
        if (name.matches("[A-Za-z0-9._-]+\\.png") && f.exists()) showInFolder(f);
    }

    private static File uniqueName(File dir) {
        String base = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss"));
        File f = new File(dir, base + ".png");
        for (int i = 1; f.exists(); i++) f = new File(dir, base + "_" + i + ".png");
        return f;
    }

    private static void copyToClipboard(File png) throws Exception {
        if (!windows) throw new IllegalStateException("clipboard copy is Windows only");
        String script = "Add-Type -AssemblyName System.Windows.Forms,System.Drawing;"
                + "$i=[System.Drawing.Image]::FromFile($env:VIENTO_SHOT);"
                + "[System.Windows.Forms.Clipboard]::SetImage($i);$i.Dispose()";
        String enc = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder b = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-WindowStyle", "Hidden",
                "-EncodedCommand", enc).redirectErrorStream(true);
        b.environment().put("VIENTO_SHOT", png.getAbsolutePath()); // never part of the script text
        Process p = b.start();
        java.io.InputStream in = p.getInputStream();
        while (in.read() >= 0) { }
        if (p.waitFor() != 0) throw new IllegalStateException("powershell exit " + p.exitValue());
    }

    static void tick() {
        if (pending != null && System.currentTimeMillis() - pendingTime > 5 * 60_000) pending = null;
    }
}
