package gg.viento.hud;

import com.mojang.blaze3d.platform.NativeImage;
import gg.viento.hud.compat.Mc;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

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

    private static boolean windows = Mc.windows();
    private static long lastSnipKey;
    private static boolean suppress;

    private static NativeImage pending;
    private static long pendingTime;

    private Shots() {
    }

    private static boolean down(int vk) {
        //? if >=1.19 {
        return (org.lwjgl.system.windows.User32.GetAsyncKeyState(vk) & 0x8001) != 0;
        //?} else {
        /*return (com.sun.jna.platform.win32.User32.INSTANCE.GetAsyncKeyState(vk) & 0x8001) != 0;
        *///?}
    }

    /** Called every frame. */
    public static void frame(Minecraft mc) {
        if (!windows || !Modules.SNIP_FIX.active()) {
            suppress = false;
            return;
        }
        try {
            boolean snap = down(VK_SNAPSHOT);
            boolean win = down(VK_LWIN) || down(VK_RWIN);
            boolean winShiftS = win && down(VK_SHIFT) && down(VK_S);
            if (snap || winShiftS) lastSnipKey = System.currentTimeMillis();
        } catch (Throwable t) {
            windows = false;
            return;
        }
        if (Mc.focused(mc)) {
            suppress = false;
        } else if (System.currentTimeMillis() - lastSnipKey < 2000) {
            suppress = true;
        }
    }

    public static boolean suppressPause() {
        return suppress;
    }

    private static void chat(Minecraft mc, Component c) {
        Mc.chat(mc, c);
    }

    public static void captureF2(Minecraft mc) {
        Mc.screenshot(mc, img -> {
            if (pending != null) pending.close();
            pending = img;
            pendingTime = System.currentTimeMillis();
            MutableComponent msg = Mc.lit("[Viento] ").withStyle(ChatFormatting.AQUA)
                    .append(Mc.tr("viento-hud.shot.taken").withStyle(ChatFormatting.WHITE))
                    .append(" ")
                    .append(button("viento-hud.shot.copy", "viento shot copy", ChatFormatting.GREEN))
                    .append(" ")
                    .append(button("viento-hud.shot.save", "viento shot save", ChatFormatting.YELLOW))
                    .append(" ")
                    .append(button("viento-hud.shot.folder", "viento shot folder", ChatFormatting.GOLD));
            chat(mc, msg);
            chat(mc, Mc.tr("viento-hud.shot.tip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        });
    }

    private static Component button(String key, String cmd, ChatFormatting color) {
        return Mc.lit("[").append(Mc.tr(key)).append("]")
                .withStyle(s -> s.withColor(color).withBold(true)
                        .withClickEvent(Mc.runCommand(cmd))
                        .withHoverEvent(Mc.hoverText(Mc.tr(key + ".hover"))));
    }

    public static Component handle(Minecraft mc, String action) {
        if (pending == null) return Mc.tr("viento-hud.shot.none").withStyle(ChatFormatting.RED);
        NativeImage img = pending;
        pending = null;
        boolean folder = action.equals("folder");
        boolean save = action.equals("save") || folder;
        boolean copy = action.equals("copy");
        Mc.io().execute(() -> {
            try (NativeImage image = img) {
                File dir = new File(mc.gameDirectory, "screenshots");
                dir.mkdirs();
                File target;
                if (save) {
                    target = uniqueName(dir);
                } else {
                    File tmp = new File(mc.gameDirectory, ".viento-tmp");
                    tmp.mkdirs();
                    target = File.createTempFile("clip", ".png", tmp);
                }
                image.writeToFile(target);
                try {
                    if (copy) copyToClipboard(target);
                } finally {
                    if (!save) target.delete();
                }
                if (folder) showInFolder(target);
                File shown = target;
                mc.execute(() -> {
                    MutableComponent t = Mc.lit("[Viento] ").withStyle(ChatFormatting.AQUA);
                    if (copy) t.append(Mc.tr("viento-hud.shot.copied").withStyle(ChatFormatting.GREEN)).append(" ");
                    if (save) t.append(Mc.tr("viento-hud.shot.saved").withStyle(ChatFormatting.WHITE)).append(" ")
                            .append(Mc.lit(shown.getName()).withStyle(s -> s.withUnderlined(true)
                                    .withClickEvent(Mc.openFile(shown))))
                            .append(" ").append(button("viento-hud.shot.folder", "viento shot open " + shown.getName(), ChatFormatting.GOLD));
                    chat(mc, t);
                });
            } catch (Exception e) {
                VientoHud.LOG.warn("Screenshot failed", e);
                mc.execute(() -> chat(mc, Mc.tr("viento-hud.shot.failed", String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED)));
            }
        });
        return null;
    }

    /** Opens Explorer with the file selected (other systems: the folder). */
    static void showInFolder(File f) {
        try {
            if (windows) new ProcessBuilder("explorer.exe", "/select,", f.getAbsolutePath()).start();
            else openDir(f.getParentFile());
        } catch (Exception e) {
            VientoHud.LOG.warn("Could not open folder", e);
        }
    }

    private static void openDir(File dir) {
        Mc.openFolder(dir);
    }

    /** "/viento shot open <name>": show an already saved shot. */
    public static void open(Minecraft mc, String name) {
        File dir = new File(mc.gameDirectory, "screenshots");
        File f = new File(dir, name);
        try {
            if (name.matches("[A-Za-z0-9._-]+\\.png") && f.exists()) showInFolder(f);
            else openDir(dir);
        } catch (Exception e) {
            VientoHud.LOG.warn("Could not open folder", e);
        }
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

    public static void tick() {
        if (pending != null && System.currentTimeMillis() - pendingTime > 5 * 60_000) {
            pending.close();
            pending = null;
        }
    }
}
