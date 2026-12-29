using System;
using System.IO;
using System.Threading;
using System.Windows;
using System.Windows.Interop;
using Microsoft.Win32;
using static IbraDive.Store;
using Forms = System.Windows.Forms;

namespace IbraDive {
/// The icon beside the clock.
sealed class Tray {
    readonly Forms.NotifyIcon icon; readonly Forms.ToolStripMenuItem go = new Forms.ToolStripMenuItem(), open = new Forms.ToolStripMenuItem(), quit = new Forms.ToolStripMenuItem();
    public Tray() {
        using (var s = Application.GetResourceStream(new Uri("pack://application:,,,/app.ico")).Stream) icon = new Forms.NotifyIcon { Icon = new System.Drawing.Icon(s, Forms.SystemInformation.SmallIconSize), Text = "Ibra Dive", Visible = true, ContextMenuStrip = new Forms.ContextMenuStrip() };
        icon.ContextMenuStrip.Items.AddRange(new Forms.ToolStripItem[] { go, open, new Forms.ToolStripSeparator(), quit });
        go.Click += (_, __) => Call.Now.Toggle(); open.Click += (_, __) => App.Window.Come(); quit.Click += (_, __) => App.Quit();
        icon.MouseClick += (_, e) => { if (e.Button == Forms.MouseButtons.Left) App.Window.Come(); };
        Call.Now.Changed += Name; Name();
    }
    public void Name() { go.Text = (Call.Now.On ? T("إيقاف", "Stop") : T("ابدأ", "Start")) + "   Ctrl+Alt+D"; open.Text = T("افتح Ibra Dive", "Open Ibra Dive"); quit.Text = T("إنهاء", "Quit"); icon.ContextMenuStrip.RightToLeft = Arabic ? Forms.RightToLeft.Yes : Forms.RightToLeft.No; }
    public void Hint() { if (Store.On("hinted", false)) return; Store.Put("hinted", true); icon.ShowBalloonTip(6000, "Ibra Dive", T("بعدني شغّال جنب الساعة. Ctrl + Alt + D يبدأ من أي برنامج.", "Still here beside the clock. Ctrl + Alt + D starts it from any app."), Forms.ToolTipIcon.None); }
    public void Gone() { icon.Visible = false; icon.Dispose(); }
}

static class App {
    public static MainWindow Window; public static Tray Tray; public static bool Quitting;
    static readonly string logs = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "Ibra Dive", "errors.txt");
    /// What broke, kept on this PC only.
    public static void Log(Exception e) { try { Directory.CreateDirectory(Path.GetDirectoryName(logs)); if (File.Exists(logs) && new FileInfo(logs).Length > 200000) File.Delete(logs); File.AppendAllText(logs, DateTime.Now.ToString("s") + " " + MainWindow.Version + " " + e + "\r\n\r\n"); } catch (Exception) { } }
    const string run = @"Software\Microsoft\Windows\CurrentVersion\Run";
    public static bool AtLogin {
        get { using (var k = Registry.CurrentUser.OpenSubKey(run)) return k?.GetValue("Ibra Dive") != null; }
        set { using (var k = Registry.CurrentUser.CreateSubKey(run)) if (value) k.SetValue("Ibra Dive", "\"" + System.Reflection.Assembly.GetExecutingAssembly().Location + "\" --quiet"); else k.DeleteValue("Ibra Dive", false); }
    }
    public static void Quit() { Quitting = true; Call.Now.End(); Tray.Gone(); Application.Current.Shutdown(); }

    [STAThread] static void Main(string[] args) {
        using (var only = new Mutex(true, "IbraDive.One", out var first)) using (var wake = new EventWaitHandle(false, EventResetMode.AutoReset, "IbraDive.Show")) {
            // A second start shows the one that is already here.
            if (!first) { wake.Set(); return; }
            AppDomain.CurrentDomain.UnhandledException += (_, e) => Log(e.ExceptionObject as Exception ?? new Exception("unknown"));
            var app = new Application { ShutdownMode = ShutdownMode.OnExplicitShutdown };
            app.DispatcherUnhandledException += (_, e) => { Log(e.Exception); e.Handled = true; };
            app.Startup += (_, __) => {
                Window = new MainWindow(); new PanelWindow(); Tray = new Tray();
                ThreadPool.RegisterWaitForSingleObject(wake, (_s, _t) => app.Dispatcher.BeginInvoke((Action)Window.Come), null, -1, false);
                var keys = new HwndSource(new HwndSourceParameters("Ibra Dive keys") { Width = 0, Height = 0, WindowStyle = 0 });
                keys.AddHook((IntPtr h, int m, IntPtr w, IntPtr l, ref bool done) => { if (m == 0x312) { done = true; Call.Now.Toggle(); } return IntPtr.Zero; });
                Native.RegisterHotKey(keys.Handle, 1, 0x4003, 0x44);
                if (Array.IndexOf(args, "--quiet") < 0) Window.Show();
                // The first request shouldn't wait for the list of apps.
                ThreadPool.QueueUserWorkItem(_s => Hands.Installed());
#if TEST
                SelfTest.Run();
#endif
            };
            app.Run();
        }
    }
}

#if TEST
/// Only in builds for tests: one real request against a stand-in for the model.
static class SelfTest {
    public static async void Run() {
        var at = Environment.GetEnvironmentVariable("DIVE_TEST"); var page = Environment.GetEnvironmentVariable("DIVE_PAGE");
        if (page != null) { Window_(page); return; }
        if (at == null) return;
        Store.Put("brain", "custom"); Store.Put("custom.base", at); Store.Put("model.custom", "test-model"); Store.Put("setup", true); App.Window.Go("home");
        await System.Threading.Tasks.Task.Delay(2500);
        Call.Now.Start(false);
        var wav = Environment.GetEnvironmentVariable("DIVE_WAV");
        if (wav != null) {
            // The same path as a microphone: twentieths of a second, one after the other.
            var ears = Call.Now.Hear(); var raw = File.ReadAllBytes(wav);
            for (var i = 44; i + 1600 <= raw.Length; i += 1600) { var b = new short[800]; Buffer.BlockCopy(raw, i, b, 0, 1600); await System.Threading.Tasks.Task.Run(() => ears.Hear(b)); await System.Threading.Tasks.Task.Delay(12); }
        } else Call.Now.Take("اكتبلي ملاحظة وبعدها جرب الحاسبة");
    }
    static void Window_(string page) { if (page == "call") { Call.Now.Start(); return; } if (page == "denied") { Store.Put("brain", "custom"); Store.Put("custom.base", "http://127.0.0.1:8098/v1"); Store.Put("model.custom", "test-model"); App.Window.Go("ai"); App.Window.Test(" \u200F\"AQ.Ab_c-1\" "); return; } App.Window.Go(page); }
}
#endif
}
