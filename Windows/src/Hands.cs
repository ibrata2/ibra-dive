using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using UIAutomationClient;
using static IbraDive.Store;

namespace IbraDive {
/// One control in front, as Windows names it.
class Item { public int Id; public Rectangle Box; public string Kind, Label; public Point Middle => new Point(Box.X + Box.Width / 2, Box.Y + Box.Height / 2); }
class Look {
    public string App = ""; public IntPtr Window; public int Pid; public bool Above; public List<Item> Items = new List<Item>(); public byte[] Jpeg; public double Width = 1000, Height = 1000; public Rectangle Frame;
    public string Sign => Window + string.Join("|", Items.Select(i => i.Label + i.Box.X + "," + i.Box.Y));
    /// What the model reads beside the picture. Positions are in its own units.
    public string List => string.Join("\n", Items.Select(i => $"[{i.Id}] {i.Kind} \"{i.Label.Replace('"', '\'')}\" at {(int)((i.Middle.X - Frame.X) / (double)Frame.Width * Width)},{(int)((i.Middle.Y - Frame.Y) / (double)Frame.Height * Height)}"));
}

/// Eyes and hands: reads what is in front and does one step at a time, only during a call.
static class Hands {
    static readonly int me = Process.GetCurrentProcess().Id;

    // Looking

    public static bool Mine(IntPtr h) => Native.Pid(h) == me;
    public static async Task<Look> See() {
        var look = new Look { Window = Native.GetForegroundWindow() };
        if (look.Window != IntPtr.Zero) { look.Pid = Native.Pid(look.Window); look.App = Name(look.Pid, look.Window); look.Above = look.Pid != me && Native.Above(look.Pid); }
        var info = new Native.MONITORINFO { cbSize = Marshal.SizeOf(typeof(Native.MONITORINFO)) };
        Native.GetMonitorInfo(Native.MonitorFromWindow(look.Window, 1), ref info);
        look.Frame = Rectangle.FromLTRB(info.rcMonitor.Left, info.rcMonitor.Top, info.rcMonitor.Right, info.rcMonitor.Bottom);
        // An app that hangs must not hang this one. The picture is still there.
        var names = Task.Run(() => { try { return Read(look); } catch (Exception) { return new List<Item>(); } });
        await Task.Run(() => { try { Picture(look); } catch (Exception) { look.Jpeg = null; } });
        if (await Task.WhenAny(names, Task.Delay(4000)) == names) look.Items = names.Result;
        return look;
    }
    static string Name(int pid, IntPtr h) {
        var title = Native.Title(h); string app = "";
        try { using (var p = Process.GetProcessById(pid)) app = p.ProcessName; } catch (Exception) { }
        return title == "" ? app : app + ", window \"" + (title.Length > 90 ? title.Substring(0, 90) : title) + "\"";
    }
    static void Picture(Look look) {
        var f = look.Frame; var scale = Math.Min(1, 1440.0 / Math.Max(f.Width, f.Height));
        using (var full = new Bitmap(f.Width, f.Height, PixelFormat.Format24bppRgb)) {
            using (var g = Graphics.FromImage(full)) g.CopyFromScreen(f.Location, Point.Empty, f.Size);
            int w = (int)Math.Round(f.Width * scale), h = (int)Math.Round(f.Height * scale);
            using (var small = new Bitmap(w, h, PixelFormat.Format24bppRgb)) using (var o = new MemoryStream()) {
                using (var g = Graphics.FromImage(small)) { g.InterpolationMode = System.Drawing.Drawing2D.InterpolationMode.HighQualityBicubic; g.DrawImage(full, new Rectangle(0, 0, w, h)); }
                var jpeg = ImageCodecInfo.GetImageEncoders().First(e => e.FormatID == ImageFormat.Jpeg.Guid);
                using (var q = new EncoderParameters(1)) { q.Param[0] = new EncoderParameter(Encoder.Quality, 72L); small.Save(o, jpeg, q); }
                look.Jpeg = o.ToArray();
                if (Brain.Pixels) { look.Width = w; look.Height = h; }
            }
        }
    }
    static readonly Dictionary<int, string> kinds = new Dictionary<int, string> {
        [50000] = "button", [50002] = "checkbox", [50003] = "combobox", [50004] = "field", [50005] = "link", [50006] = "image", [50007] = "item", [50009] = "menu", [50011] = "menu", [50013] = "radio", [50015] = "slider", [50016] = "spinner",
        [50019] = "tab", [50020] = "text", [50024] = "item", [50029] = "row", [50030] = "document", [50031] = "button", [50034] = "header", [50035] = "header", [50025] = "control",
    };
    static IUIAutomation sight;
    static IUIAutomation Sight() {
        if (sight != null) return sight;
        IUIAutomation a;
        try { var b = (IUIAutomation2)new CUIAutomation8(); b.ConnectionTimeout = 2500; b.TransactionTimeout = 2500; a = b; } catch (Exception) { a = new CUIAutomation(); }
        return sight = a;
    }
    static List<Item> Read(Look look) {
        var a = Sight(); var found = new List<Item>();
        if (look.Pid == me || look.Window == IntPtr.Zero) return found;
        var keep = a.CreateCacheRequest();
        foreach (var p in new[] { 30001, 30003, 30005, 30008, 30010, 30013, 30019, 30041, 30045, 30079, 30086 }) keep.AddProperty(p);
        keep.AutomationElementMode = AutomationElementMode.AutomationElementMode_None;
        var wanted = a.CreateAndCondition(a.CreatePropertyCondition(30016, true), a.CreatePropertyCondition(30022, false));
        // Menus and drop-downs are windows of their own above the one in front.
        var windows = new List<IntPtr>();
        Native.EnumWindows((h, _) => {
            if (h != look.Window && Native.IsWindowVisible(h) && !Native.Cloaked(h) && Native.Pid(h) == look.Pid && Native.GetWindowRect(h, out var r) && r.Width > 8 && r.Height > 8
                && (Native.Kind(h) == "#32768" || Native.GetWindow(h, 4) == look.Window)) windows.Add(h);
            return true;
        }, IntPtr.Zero);
        windows.Add(look.Window);
        var seen = new HashSet<string>();
        foreach (var h in windows) {
            IUIAutomationElementArray all;
            try { all = a.ElementFromHandle(h).FindAllBuildCache(TreeScope.TreeScope_Descendants, wanted, keep); } catch (COMException) { continue; }
            if (all == null) continue;
            for (var i = 0; i < all.Length && found.Count < 280; i++) {
                var e = all.GetElement(i);
                if (!kinds.TryGetValue(e.CachedControlType, out var kind)) continue;
                var r = e.CachedBoundingRectangle;
                var box = Rectangle.Intersect(Rectangle.FromLTRB(r.left, r.top, Math.Max(r.left, r.right), Math.Max(r.top, r.bottom)), look.Frame);
                if (box.Width < 3 || box.Height < 3) continue;
                var secret = e.CachedIsPassword != 0; var label = (e.CachedName ?? "").Trim();
                var value = kind == "field" || kind == "combobox" || kind == "document" || kind == "slider" || kind == "spinner" ? secret ? "" : ((e.GetCachedPropertyValue(30045) as string) ?? "").Trim() : "";
                if (value != "" && value != label) label = label == "" ? value : label + ": " + value;
                label = Regex.Replace(label, @"\s+", " ");
                if (label == "" && kind != "field") continue;
                if (label.Length > 110) label = label.Substring(0, 110) + "…";
                if (secret) label += " (password)";
                if (e.CachedIsEnabled == 0) label += " (off)";
                if (e.GetCachedPropertyValue(30041) is bool toggles && toggles && e.GetCachedPropertyValue(30086) is int on && kind != "button") label += on == 1 ? " (checked)" : " (not checked)";
                if (e.GetCachedPropertyValue(30079) is bool chosen && chosen) label += " (selected)";
                if (e.CachedHasKeyboardFocus != 0) label += " (focused)";
                if (!seen.Add(label + (box.X + box.Width / 2) / 6 + "," + (box.Y + box.Height / 2) / 6)) continue;
                found.Add(new Item { Id = found.Count + 1, Box = box, Kind = kind, Label = label });
            }
        }
        return found;
    }

    // Doing

    static void Send(params Native.INPUT[] all) => Native.SendInput((uint)all.Length, all, Marshal.SizeOf(typeof(Native.INPUT)));
    static Native.INPUT Mouse(uint what, int data = 0) => new Native.INPUT { u = new Native.UNION { mi = new Native.MOUSEINPUT { dwFlags = what, mouseData = data } } };
    static Native.INPUT Key(ushort key, bool up) => new Native.INPUT { type = 1, u = new Native.UNION { ki = new Native.KEYBDINPUT { wVk = key, dwFlags = (up ? 2u : 0) | (far.Contains(key) ? 1u : 0) } } };
    static Native.INPUT Letter(char c, bool up) => new Native.INPUT { type = 1, u = new Native.UNION { ki = new Native.KEYBDINPUT { wScan = c, dwFlags = 4u | (up ? 2u : 0) } } };
    static readonly HashSet<ushort> far = new HashSet<ushort> { 0x21, 0x22, 0x23, 0x24, 0x25, 0x26, 0x27, 0x28, 0x2D, 0x2E, 0x5B, 0x5D, 0x2C };

    static async Task Glide(Point to) {
        var from = System.Windows.Forms.Cursor.Position;
        for (var i = 1; i <= 8; i++) { var k = 1 - Math.Pow(1 - i / 8.0, 2); Native.SetCursorPos((int)(from.X + (to.X - from.X) * k), (int)(from.Y + (to.Y - from.Y) * k)); await Task.Delay(9); }
        Native.SetCursorPos(to.X, to.Y);
    }
    public static async Task Click(Point at, string how) {
        await Glide(at); await Task.Delay(30);
        uint down = how == "right" ? 8u : 2u, up = how == "right" ? 16u : 4u;
        // Left-handed owners have the buttons swapped, and Windows swaps these as well.
        if (Native.GetSystemMetrics(23) != 0) { (down, up) = how == "right" ? (2u, 4u) : (8u, 16u); }
        for (var i = 0; i < (how == "double" ? 2 : 1); i++) { Send(Mouse(down)); await Task.Delay(25); Send(Mouse(up)); await Task.Delay(50); }
    }
    public static async Task Scroll(Point at, string way, double pixels) {
        await Glide(at);
        var times = Math.Max(1, (int)Math.Round(pixels / 100));
        for (var i = 0; i < times; i++) { var side = way == "left" || way == "right"; Send(Mouse(side ? 0x1000u : 0x800u, way == "up" || way == "right" ? 120 : -120)); await Task.Delay(22); }
        await Task.Delay(180);
    }
    public static async Task Drag(Point a, Point b) {
        await Glide(a); Send(Mouse(2)); await Task.Delay(120);
        for (var i = 1; i <= 24; i++) { Native.SetCursorPos(a.X + (b.X - a.X) * i / 24, a.Y + (b.Y - a.Y) * i / 24); Send(Mouse(1)); await Task.Delay(12); }
        await Task.Delay(120); Send(Mouse(4));
    }
    /// Null when it worked, otherwise why not.
    public static async Task<string> Type(string text, CancellationToken stop) {
        if (text == "") return "There was no text.";
        var secret = Task.Run(() => { try { return Sight().GetFocusedElement().CurrentIsPassword != 0; } catch (Exception) { return false; } });
        if (await Task.WhenAny(secret, Task.Delay(2500)) == secret && secret.Result) return "That is a password field. Only the owner types there. Tell them with reply.";
        foreach (var c in text.Replace("\r\n", "\n")) {
            if (stop.IsCancellationRequested) return "The owner stopped it.";
            if (c == '\n') Send(Key(13, false), Key(13, true)); else if (c == '\t') Send(Key(9, false), Key(9, true)); else Send(Letter(c, false), Letter(c, true));
            await Task.Delay(text.Length > 400 ? 1 : 7);
        }
        await Task.Delay(120);
        return null;
    }
    static readonly Dictionary<string, ushort> keys = new Dictionary<string, ushort> {
        ["ctrl"] = 0x11, ["control"] = 0x11, ["shift"] = 0x10, ["alt"] = 0x12, ["win"] = 0x5B, ["windows"] = 0x5B, ["enter"] = 13, ["return"] = 13, ["esc"] = 27, ["escape"] = 27, ["tab"] = 9, ["space"] = 32, ["backspace"] = 8, ["delete"] = 0x2E, ["del"] = 0x2E, ["insert"] = 0x2D,
        ["up"] = 0x26, ["down"] = 0x28, ["left"] = 0x25, ["right"] = 0x27, ["home"] = 0x24, ["end"] = 0x23, ["pageup"] = 0x21, ["pagedown"] = 0x22, ["menu"] = 0x5D, ["printscreen"] = 0x2C, ["capslock"] = 0x14, ["plus"] = 0xBB, ["minus"] = 0xBD, ["="] = 0xBB, ["-"] = 0xBD, [","] = 0xBC, ["."] = 0xBE, ["/"] = 0xBF, [";"] = 0xBA, ["`"] = 0xC0, ["["] = 0xDB, ["]"] = 0xDD, ["\\"] = 0xDC, ["'"] = 0xDE,
        ["volumeup"] = 0xAF, ["volumedown"] = 0xAE, ["volumemute"] = 0xAD, ["mute"] = 0xAD, ["playpause"] = 0xB3, ["nexttrack"] = 0xB0, ["previoustrack"] = 0xB1,
    };
    public static async Task<bool> Press(string said, int times) {
        var all = new List<ushort>();
        foreach (var raw in said.ToLowerInvariant().Split('+')) {
            var k = raw.Trim().Replace(" ", "").Replace("_", "");
            if (keys.TryGetValue(k, out var code)) all.Add(code);
            else if (k.Length == 1 && (k[0] >= 'a' && k[0] <= 'z' || k[0] >= '0' && k[0] <= '9')) all.Add((ushort)char.ToUpperInvariant(k[0]));
            else if (Regex.IsMatch(k, "^f([1-9]|1[0-9]|2[0-4])$")) all.Add((ushort)(0x6F + int.Parse(k.Substring(1))));
            else return false;
        }
        for (var i = 0; i < Math.Min(Math.Max(times, 1), 50); i++) { Send(all.Select(k => Key(k, false)).Concat(Enumerable.Reverse(all).Select(k => Key(k, true))).ToArray()); await Task.Delay(45); }
        return true;
    }

    // Apps

    public static string Plain(string text) {
        var s = Regex.Replace(text.ToLowerInvariant(), "[\u064B-\u065F\u0640]", "");
        foreach (var p in new[] { "إا", "أا", "آا", "ةه", "ىي", "گك" }) s = s.Replace(p[0], p[1]);
        return Regex.Replace(Regex.Replace(s, @"[^\p{L}\p{N} ]", " "), " +", " ").Trim();
    }
    /// What people call an app, its names in the Start menu, and what starts it on every PC.
    static readonly (string said, string names, string start)[] known = {
        ("الحاسبة|حاسبة|calculator|calc|الاله الحاسبه", "calculator|الحاسبة|الآلة الحاسبة", "calc.exe"), ("المفكرة|مفكرة|notepad|النوتباد|الدفتر", "notepad|المفكرة", "notepad.exe"),
        ("الملفات|ملفات|المستكشف|مستكشف الملفات|file explorer|explorer|files|جهاز الكمبيوتر", "file explorer|مستكشف الملفات", "explorer.exe"), ("الاعدادات|اعدادات|settings|اعدادات الويندوز", "settings|الإعدادات", "ms-settings:"),
        ("الرسام|paint|بينت", "paint|الرسام", "mspaint.exe"), ("مدير المهام|task manager", "task manager|إدارة المهام", "taskmgr.exe"), ("لوحة التحكم|control panel", "control panel|لوحة التحكم", "control.exe"),
        ("المتصفح|browser|ايدج|edge|microsoft edge|الانترنت", "microsoft edge", "https://www.google.com/"), ("كروم|chrome|كوكل كروم|جوجل كروم", "google chrome", null), ("فايرفوكس|firefox", "firefox", null),
        ("وورد|word|الوورد", "word", null), ("اكسل|excel|الاكسل", "excel", null), ("باوربوينت|powerpoint|بوربوينت", "powerpoint", null), ("اوتلوك|outlook|البريد|الايميل", "outlook|mail|البريد", "https://mail.google.com/"),
        ("الكاميرا|كاميرا|camera", "camera|الكاميرا", "microsoft.windows.camera:"), ("الصور|صور|photos", "photos|الصور", "ms-photos:"), ("المتجر|store|microsoft store", "microsoft store", "ms-windows-store:"), ("الساعة|المنبه|clock", "clock|الساعة|alarms clock", "ms-clock:"),
        ("واتساب|واتس اب|whatsapp|الواتساب", "whatsapp", "https://web.whatsapp.com/"), ("تليكرام|تلكرام|telegram|تلغرام|التليكرام", "telegram", "https://web.telegram.org/"), ("فوتوشوب|photoshop", "adobe photoshop", null), ("اليستريتر|الستريتر|illustrator", "adobe illustrator", null), ("كاب كات|كابكات|capcut", "capcut", null),
        ("يوتيوب|اليوتيوب|youtube", "youtube", "https://www.youtube.com/"), ("كوكل|جوجل|google", "google", "https://www.google.com/"), ("الخرائط|خرائط|maps|كوكل ماب", "google maps", "https://maps.google.com/"), ("فيسبوك|فيس بوك|الفيس|facebook", "facebook", "https://www.facebook.com/"),
        ("انستغرام|انستكرام|انستا|instagram", "instagram", "https://www.instagram.com/"), ("تيك توك|tiktok", "tiktok", "https://www.tiktok.com/"),
    };
    static List<KeyValuePair<string, string>> apps; static DateTime read;
    /// Everything in the Start menu, desktop programs and Store apps alike.
    public static List<KeyValuePair<string, string>> Installed() {
        if (apps != null && DateTime.Now - read < TimeSpan.FromMinutes(2)) return apps;
        var all = new List<KeyValuePair<string, string>>();
        var t = new Thread(() => {
            try {
                dynamic shell = Activator.CreateInstance(System.Type.GetTypeFromProgID("Shell.Application"));
                foreach (dynamic i in shell.NameSpace("shell:AppsFolder").Items()) all.Add(new KeyValuePair<string, string>((string)i.Name, (string)i.Path));
            } catch (Exception) { }
        }) { IsBackground = true };
        t.SetApartmentState(ApartmentState.STA); t.Start();
        if (!t.Join(9000)) return apps ?? new List<KeyValuePair<string, string>>();
        read = DateTime.Now; return apps = all;
    }
    static List<IntPtr> Windows() {
        var l = new List<IntPtr>();
        Native.EnumWindows((h, _) => { if (Native.IsWindowVisible(h) && !Native.Cloaked(h) && Native.Title(h) != "" && (Native.GetWindowLong(h, -20) & 0x80) == 0 && !Mine(h)) l.Add(h); return true; }, IntPtr.Zero);
        return l;
    }
    /// Windows lets only the app with the newest input put a window in front.
    public static void Front(IntPtr h) { if (Native.IsIconic(h)) Native.ShowWindow(h, 9); Send(Mouse(0)); Native.SetForegroundWindow(h); }
    public static bool Start(string what, string with = null) { try { Process.Start(new ProcessStartInfo(what) { UseShellExecute = true, Arguments = with ?? "" }); return true; } catch (Exception) { return false; } }
    public static async Task<bool> Open(string said) {
        var want = Plain(said); if (want == "") return false;
        var k = known.FirstOrDefault(x => x.said.Split('|').Any(s => Plain(s) == want));
        var names = k.names == null ? new[] { want } : k.names.Split('|').Select(Plain).ToArray();
        var all = (await Task.Run(() => Installed())).Where(a => !Regex.IsMatch(a.Key, "uninstall|إزالة", RegexOptions.IgnoreCase)).ToList();
        string path = null;
        foreach (var fits in new Func<string, string, bool>[] { (a, n) => a == n, (a, n) => a.StartsWith(n + " "), (a, n) => n.Length > 3 && a.Contains(n) }) {
            foreach (var n in names) { path = path ?? all.Where(a => fits(Plain(a.Key), n)).OrderBy(a => a.Key.Length).Select(a => a.Value).FirstOrDefault(); }
            if (path != null) break;
        }
        if (path == null && k.start == null) return false;
        var before = new HashSet<IntPtr>(Windows()); var front = Native.GetForegroundWindow();
        if (!(path != null ? Start("explorer.exe", "shell:AppsFolder\\" + path) : Start(k.start))) return false;
        await Arrive(before, front);
        return true;
    }
    public static async Task<bool> Web(string address) { var before = new HashSet<IntPtr>(Windows()); var front = Native.GetForegroundWindow(); if (!Start(address)) return false; await Arrive(before, front); return true; }
    static async Task Arrive(HashSet<IntPtr> before, IntPtr front) {
        for (var i = 0; i < 50; i++) {
            await Task.Delay(120);
            var fresh = Windows().FirstOrDefault(h => !before.Contains(h));
            if (fresh != IntPtr.Zero) { await Task.Delay(250); if (Native.GetForegroundWindow() != fresh) Front(fresh); await Task.Delay(350); return; }
            var now = Native.GetForegroundWindow();
            if (now != front && now != IntPtr.Zero && !Mine(now) && before.Contains(now) && i > 8) return;
        }
    }
    public static string Folder(string said) {
        var p = Plain(said);
        var folder = new Dictionary<string, string> { ["downloads"] = null, ["التنزيلات"] = null, ["documents"] = "Personal", ["المستندات"] = "Personal", ["desktop"] = "Desktop", ["سطح المكتب"] = "Desktop", ["pictures"] = "MyPictures", ["الصور"] = "MyPictures", ["videos"] = "MyVideos", ["الفيديوهات"] = "MyVideos", ["music"] = "MyMusic", ["الموسيقي"] = "MyMusic" };
        if (folder.TryGetValue(p, out var special)) return special == null ? "shell:Downloads" : Environment.GetFolderPath((Environment.SpecialFolder)Enum.Parse(typeof(Environment.SpecialFolder), special));
        var full = Environment.ExpandEnvironmentVariables(said.Trim().Trim('"'));
        return full.Length > 2 && Path.IsPathRooted(full) && Directory.Exists(full) ? full : null;
    }
    public static async Task<bool> OpenFolder(string said) { var f = Folder(said); if (f == null) return false; var before = new HashSet<IntPtr>(Windows()); var front = Native.GetForegroundWindow(); if (!Start("explorer.exe", "\"" + f + "\"")) return false; await Arrive(before, front); return true; }
}
}
