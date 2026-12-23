using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Globalization;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Windows.Forms;

/// Starts the normal Vivado, shows the start animation, puts the colours into the running program (vivado-skin.jar) and colours the
/// Windows frames of its windows. Nothing of the Vivado installation is changed. If a step fails, Vivado simply keeps its normal look.
static class Launcher
{
    static readonly string Dir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd('\\');
    static readonly string Local = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "vivado-skin");
    static readonly string Ini = Path.Combine(Dir, "skin.ini");
    static string vivado, status, theme; static int pid; static readonly Stopwatch clock = Stopwatch.StartNew(); static bool animation, early = true;

    [STAThread]
    static int Main(string[] a)
    {
        if (a.Length == 3 && a[0] == "--splash") { Splash.Run(a[1], double.Parse(a[2], CultureInfo.InvariantCulture)); return 0; }
        Directory.CreateDirectory(Local); vivado = Setting("vivado", Path.GetDirectoryName(Dir)); theme = Setting("theme", "claude-dark");
        string bat = Path.Combine(vivado, @"bin\vivado.bat"); if (!File.Exists(bat)) { MessageBox.Show("找不到 " + bat + "\n请检查 skin.ini 里的 vivado= 这一行。", "Vivado Claude 主题"); return 1; }
        status = Path.Combine(Local, "status_" + Process.GetCurrentProcess().Id + ".txt"); Say(1, "Starting Vivado");
        animation = Setting("animation", "1") == "1"; if (animation) Process.Start(new ProcessStartInfo(Application.ExecutablePath, "--splash \"" + status + "\" " + LastStart().ToString(CultureInfo.InvariantCulture)) { UseShellExecute = false });

        // the same way the original shortcut starts it: vivado.bat, working folder %APPDATA%\Xilinx\Vivado
        var args = new StringBuilder(); foreach (string s in a) args.Append(" \"").Append(File.Exists(s) ? Path.GetFullPath(s) : s).Append('"');
        string work = Setting("workdir", Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), @"Xilinx\Vivado")); Directory.CreateDirectory(work);
        Process cmd; try { cmd = Process.Start(new ProcessStartInfo("cmd.exe", "/d /s /c \"\"" + bat + "\"" + args + "\"") { UseShellExecute = false, CreateNoWindow = true, WorkingDirectory = work }); }
        catch (Exception e) { Log("start: " + e); Say(9, ""); MessageBox.Show(e.Message, "Vivado Claude 主题"); return 1; }
        Log("---- start, theme " + theme + args);

        Application.EnableVisualStyles(); ui = new Control(); ui.CreateControl(); IntPtr force = ui.Handle;
        new Thread(() => Work(cmd)) { IsBackground = true }.Start(); Application.Run(); if (tray != null) tray.Dispose(); try { File.Delete(status); } catch (IOException) { } return 0;
    }

    // ---- the way from the start to the finished window (own thread)
    static void Work(Process cmd)
    {
        try
        {
            while (pid == 0) { pid = Win.Child(cmd.Id, "vivado.exe"); if (pid == 0 && cmd.HasExited) { Log("Vivado ended during the start"); Quit(); return; } Thread.Sleep(150); }
            Log("vivado.exe " + pid); Say(2, "Loading the design engine"); ui.BeginInvoke((Action)Frames);
            while (!Win.Loaded(pid, "awt.dll")) { if (Gone()) { Quit(); return; } Thread.Sleep(100); } // the drawing part of its Java runtime
            Log("interface library loaded"); Say(3, "Preparing the interface");
            if (theme != "original") for (int i = 0; i < 40 && !Gone(); i++) { string r = Attach(theme); if (r.StartsWith("ok") || r.StartsWith("error")) { Log("colours: " + r); break; } if (i % 5 == 0) Log("not ready yet: " + r.Split('\n')[0].Trim()); Thread.Sleep(500); }
            Say(4, "Opening the main window");
            while (!Gone() && clock.Elapsed.TotalSeconds < 600) if (Win.Top(pid) != IntPtr.Zero) { early = false; Thread.Sleep(350); Log("main window"); File.WriteAllText(Path.Combine(Local, "last_start.txt"), clock.Elapsed.TotalSeconds.ToString("0.0", CultureInfo.InvariantCulture)); break; } else Thread.Sleep(150);
            Say(9, "Ready"); ui.BeginInvoke((Action)Tray);
            while (!Gone()) { Thread.Sleep(1000); string t = Setting("theme", theme); if (t != theme && Array.IndexOf(IDS, t) >= 0) ui.BeginInvoke((Action)(() => Change(t))); } // skin.ini was changed: by hand or by the menu of another Vivado
        }
        catch (Exception e) { Log("error: " + e); }
        Quit();
    }
    static bool Gone() { return !Win.Alive(pid); }
    static void Quit() { Say(9, ""); Thread.Sleep(700); ui.BeginInvoke((Action)Application.ExitThread); }

    /// Loads vivado-skin.jar into the running Vivado (Attach function of its own Java runtime). Also used to change the theme later.
    static string Attach(string id)
    {
        try
        {
            string java = Directory.GetDirectories(Path.Combine(vivado, @"tps\win64"), "jre11*")[0] + @"\bin\java.exe", jar = Path.Combine(Dir, "vivado-skin.jar");
            var i = new ProcessStartInfo(java, "-Xmx64m -XX:+UseSerialGC -cp \"" + jar + "\" vskin.Attach " + pid + " \"" + id + "|en|" + Dir + "\"") { UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true };
            i.EnvironmentVariables.Remove("JAVA_TOOL_OPTIONS"); using (var p = Process.Start(i)) { var e = p.StandardError.ReadToEndAsync(); string o = p.StandardOutput.ReadToEnd(); p.WaitForExit(20000); return (o + e.Result).Trim(); }
        }
        catch (Exception e) { return e.Message; }
    }

    // ---- frames: title bar and border of every window of this Vivado, also of the dialogs that come later
    static Control ui; static NotifyIcon tray; static Win.Event handler; // the field keeps the callback alive
    static void Frames() { handler = (k, ev, h, obj, child, th, tm) => { if (obj != 0 || child != 0 || h == IntPtr.Zero) return; if (early && animation) Win.HideStartPicture(h); Win.Frame(h, theme); }; Win.SetWinEventHook(0x8000, 0x8002, IntPtr.Zero, handler, pid, 0, 0); Paint(); }
    static void Paint() { foreach (IntPtr h in Win.All(pid)) Win.Frame(h, theme); }

    // ---- small symbol next to the clock: change the theme while Vivado is running
    static readonly string[] IDS = { "claude-dark", "claude-light", "original" }; static ContextMenuStrip menu;
    static void Tray()
    {
        if (tray != null || Setting("tray", "1") != "1") return; menu = new ContextMenuStrip(); var m = menu; string[] names = { "Claude 深色", "Claude 浅色", "Vivado 原版配色" };
        for (int i = 0; i < 3; i++) { string id = IDS[i]; var x = new ToolStripMenuItem(names[i]) { Checked = id == theme, Tag = id }; x.Click += (s, e) => Change(id); m.Items.Add(x); }
        m.Items.Add(new ToolStripSeparator()); m.Items.Add("修改说明与还原方法", null, (s, e) => { foreach (string f in Directory.GetFiles(Dir, "*.md")) Process.Start("notepad.exe", "\"" + f + "\""); });
        tray = new NotifyIcon { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath), Text = "Vivado Claude 主题（右键切换）", ContextMenuStrip = m, Visible = true };
    }
    static void Change(string id)
    {
        if (id == theme) return; theme = id; if (Setting("theme", "") != id) Save("theme", id);
        if (menu != null) foreach (ToolStripItem x in menu.Items) { var c = x as ToolStripMenuItem; if (c != null && c.Tag != null) c.Checked = (string)c.Tag == id; }
        ThreadPool.QueueUserWorkItem(o => { string r = Attach(id); Log("theme " + id + ": " + r); ui.BeginInvoke((Action)Paint); });
    }

    // ---- small things
    static double LastStart() { double v; try { if (double.TryParse(File.ReadAllText(Path.Combine(Local, "last_start.txt")), NumberStyles.Float, CultureInfo.InvariantCulture, out v)) return Math.Min(120, v); } catch (IOException) { } return 22; }
    static void Say(int step, string text) { try { File.WriteAllText(status, step + "|" + text); } catch (IOException) { } }
    static void Log(string s) { try { string f = Path.Combine(Local, "log.txt"); if (File.Exists(f) && new FileInfo(f).Length > 200000) File.Delete(f); File.AppendAllText(f, DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + " +" + clock.Elapsed.TotalSeconds.ToString("0.0", CultureInfo.InvariantCulture) + " s  " + s + "\r\n"); } catch (IOException) { } }
    static string Setting(string key, string other) { try { foreach (string l in File.ReadAllLines(Ini)) { int i = l.IndexOf('='); if (i > 0 && l[0] != '#' && l.Substring(0, i).Trim() == key && l.Substring(i + 1).Trim() != "") return l.Substring(i + 1).Trim(); } } catch (IOException) { } return other; }
    static void Save(string key, string value) { try { var l = new List<string>(File.Exists(Ini) ? File.ReadAllLines(Ini) : new string[0]); int i = l.FindIndex(x => x.Replace(" ", "").StartsWith(key + "=")); if (i < 0) l.Add(key + "=" + value); else l[i] = key + "=" + value; File.WriteAllLines(Ini, l, new UTF8Encoding(true)); } catch (Exception e) { Log("skin.ini: " + e.Message); } }
}

/// Windows functions
static class Win
{
    public delegate void Event(IntPtr hook, uint ev, IntPtr h, int obj, int child, uint thread, uint time); delegate bool Each(IntPtr h, IntPtr p);
    [DllImport("user32")] public static extern IntPtr SetWinEventHook(uint a, uint b, IntPtr m, Event f, int pid, int thread, uint flags);
    [DllImport("user32")] static extern bool EnumWindows(Each f, IntPtr p); [DllImport("user32")] static extern int GetWindowThreadProcessId(IntPtr h, out int pid); [DllImport("user32")] static extern bool IsWindowVisible(IntPtr h);
    [DllImport("user32")] static extern IntPtr GetAncestor(IntPtr h, int k); [DllImport("user32")] static extern int GetWindowLong(IntPtr h, int i); [DllImport("user32", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
    [DllImport("dwmapi")] static extern int DwmSetWindowAttribute(IntPtr h, int a, ref int v, int size);
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)] struct Proc { public int size, usage, pid; public IntPtr heap; public int module, threads, parent, prio, flags; [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 260)] public string exe; }
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)] struct Mod { public int size, id, pid, g, p; public IntPtr adr; public int len; public IntPtr h; [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 256)] public string name; [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 260)] public string path; }
    [DllImport("kernel32")] static extern IntPtr CreateToolhelp32Snapshot(int what, int pid); [DllImport("kernel32")] static extern bool CloseHandle(IntPtr h);
    [DllImport("kernel32", CharSet = CharSet.Unicode)] static extern bool Process32FirstW(IntPtr s, ref Proc p); [DllImport("kernel32", CharSet = CharSet.Unicode)] static extern bool Process32NextW(IntPtr s, ref Proc p);
    [DllImport("kernel32", CharSet = CharSet.Unicode)] static extern bool Module32FirstW(IntPtr s, ref Mod p); [DllImport("kernel32", CharSet = CharSet.Unicode)] static extern bool Module32NextW(IntPtr s, ref Mod p);

    /// the process "name" below the process "root"
    public static int Child(int root, string name)
    {
        IntPtr s = CreateToolhelp32Snapshot(2, 0); var all = new List<Proc>(); var p = new Proc(); p.size = Marshal.SizeOf(p); for (bool k = Process32FirstW(s, ref p); k; k = Process32NextW(s, ref p)) all.Add(p); CloseHandle(s);
        var tree = new HashSet<int> { root }; for (bool more = true; more;) { more = false; foreach (var q in all) if (tree.Contains(q.parent) && tree.Add(q.pid)) { more = true; if (q.exe.ToLower() == name) return q.pid; } } return 0;
    }
    public static bool Loaded(int pid, string dll) { IntPtr s = CreateToolhelp32Snapshot(8, pid); if (s == new IntPtr(-1)) return false; var m = new Mod(); m.size = Marshal.SizeOf(m); bool f = false; for (bool k = Module32FirstW(s, ref m); k && !f; k = Module32NextW(s, ref m)) f = m.name.ToLower() == dll; CloseHandle(s); return f; }
    static Process watched; public static bool Alive(int pid) { try { if (watched == null) watched = Process.GetProcessById(pid); return !watched.HasExited; } catch (ArgumentException) { return false; } }

    public static List<IntPtr> All(int pid) { var l = new List<IntPtr>(); EnumWindows((h, x) => { int p; GetWindowThreadProcessId(h, out p); if (p == pid) l.Add(h); return true; }, IntPtr.Zero); return l; }
    /// the big window with menus: visible, title bar, title contains "Vivado"
    public static IntPtr Top(int pid) { foreach (IntPtr h in All(pid)) { if (!IsWindowVisible(h) || (GetWindowLong(h, -16) & 0xC40000) != 0xC40000) continue; var s = new StringBuilder(500); GetWindowText(h, s, 500); if (s.ToString().Contains("Vivado")) return h; } return IntPtr.Zero; }

    [StructLayout(LayoutKind.Sequential)] struct Box { public int l, t, r, b; } [DllImport("user32")] static extern bool GetWindowRect(IntPtr h, out Box b); [DllImport("user32")] static extern bool ShowWindowAsync(IntPtr h, int k);
    /// the original start picture (397 x 299, no title bar) would stand next to the animation, on another screen
    public static void HideStartPicture(IntPtr h) { Box b; if (!IsWindowVisible(h) || (GetWindowLong(h, -16) & 0xC00000) == 0xC00000 || !GetWindowRect(h, out b)) return; int w = b.r - b.l, k = b.b - b.t; if (w > 300 && w < 900 && k > 200 && k < 700) ShowWindowAsync(h, 0); }

    static int Bgr(int c) { return (c & 255) << 16 | c & 0xff00 | c >> 16; }
    public static void Frame(IntPtr h, string theme)
    {
        if (GetAncestor(h, 2) != h || (GetWindowLong(h, -16) & 0xC00000) != 0xC00000) return; bool dark = theme == "claude-dark", none = theme == "original"; int on = dark ? 1 : 0, usual = -1; // -1 = the colour of Windows
        int cap = none ? usual : Bgr(dark ? 0x262523 : 0xE8E6DC), text = none ? usual : Bgr(dark ? 0xFAF9F5 : 0x141413), edge = none ? usual : Bgr(dark ? 0x4A4743 : 0xC9C6BA);
        DwmSetWindowAttribute(h, 20, ref on, 4); DwmSetWindowAttribute(h, 35, ref cap, 4); DwmSetWindowAttribute(h, 36, ref text, 4); DwmSetWindowAttribute(h, 34, ref edge, 4);
    }
}
