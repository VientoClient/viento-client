using System;
using System.ComponentModel;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;

// Starts a program on a second Windows desktop that is never shown, so its windows can neither
// appear nor take focus on the desktop the user is working on. OpenGL still renders there.
public static class HiddenDesktop {
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    struct StartupInfo {
        public int cb; public string reserved; public string desktop; public string title;
        public int x, y, xSize, ySize, xChars, yChars, fill, flags;
        public short showWindow, reserved2; public IntPtr reserved3, stdIn, stdOut, stdErr;
    }
    [StructLayout(LayoutKind.Sequential)]
    struct ProcessInfo { public IntPtr process, thread; public int pid, tid; }

    delegate bool WindowProc(IntPtr window, IntPtr param);

    [DllImport("user32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    static extern IntPtr CreateDesktop(string name, IntPtr device, IntPtr mode, int flags, uint access, IntPtr sa);
    [DllImport("user32.dll")] static extern bool CloseDesktop(IntPtr desktop);
    [DllImport("user32.dll")] static extern bool EnumWindows(WindowProc proc, IntPtr param);
    [DllImport("user32.dll")] static extern bool EnumDesktopWindows(IntPtr desktop, WindowProc proc, IntPtr param);
    [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr window);
    [DllImport("user32.dll")] static extern int GetWindowThreadProcessId(IntPtr window, out int pid);
    [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    static extern bool CreateProcess(string app, StringBuilder cmd, IntPtr pa, IntPtr ta, bool inherit, uint flags,
        IntPtr env, string cwd, ref StartupInfo si, out ProcessInfo pi);
    [DllImport("kernel32.dll")] static extern bool CloseHandle(IntPtr handle);
    [DllImport("kernel32.dll")] static extern bool SetHandleInformation(IntPtr handle, int mask, int flags);

    static IntPtr desktop;

    // Returns the process id. Output goes to the file.
    public static int Start(string exe, string arguments, string cwd, string output) {
        if (desktop == IntPtr.Zero) {
            desktop = CreateDesktop("viento-selftest", IntPtr.Zero, IntPtr.Zero, 0, 0x10000000, IntPtr.Zero);
            if (desktop == IntPtr.Zero) throw new Win32Exception();
        }
        using (var file = new FileStream(output, FileMode.Create, FileAccess.Write, FileShare.ReadWrite)) {
            IntPtr handle = file.SafeFileHandle.DangerousGetHandle();
            SetHandleInformation(handle, 1, 1);
            var si = new StartupInfo();
            si.cb = Marshal.SizeOf(typeof(StartupInfo));
            si.desktop = "viento-selftest";
            si.flags = 0x1 | 0x100; // use showWindow (hidden) and std handles
            si.stdOut = handle;
            si.stdErr = handle;
            ProcessInfo pi;
            var cmd = new StringBuilder("\"" + exe + "\" " + arguments);
            if (!CreateProcess(exe, cmd, IntPtr.Zero, IntPtr.Zero, true, 0x08000000, IntPtr.Zero, cwd, ref si, out pi))
                throw new Win32Exception();
            CloseHandle(pi.thread);
            CloseHandle(pi.process);
            return pi.pid;
        }
    }

    static bool Owns(IntPtr window, int pid) {
        int owner;
        GetWindowThreadProcessId(window, out owner);
        return owner == pid;
    }

    // Visible windows of the process on the user's desktop (must stay 0).
    public static int VisibleOnUserDesktop(int pid) {
        int n = 0;
        EnumWindows((w, p) => { if (Owns(w, pid) && IsWindowVisible(w)) n++; return true; }, IntPtr.Zero);
        return n;
    }

    // Windows of the process on the hidden desktop (proves the game window is there).
    public static int OnHiddenDesktop(int pid) {
        int n = 0;
        EnumDesktopWindows(desktop, (w, p) => { if (Owns(w, pid) && IsWindowVisible(w)) n++; return true; }, IntPtr.Zero);
        return n;
    }

    public static bool HasFocus(int pid) { return Owns(GetForegroundWindow(), pid); }

    public static void Close() {
        if (desktop != IntPtr.Zero) CloseDesktop(desktop);
        desktop = IntPtr.Zero;
    }
}
