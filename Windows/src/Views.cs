using System;
using System.Collections.Generic;
using System.Linq;
using System.Reflection;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Documents;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Threading;
using static IbraDive.Store;

namespace IbraDive {
/// Black, chrome and one red, after the icon.
static class Tint {
    public static Brush Of(string hex) { var b = (Brush)new BrushConverter().ConvertFromString(hex); b.Freeze(); return b; }
    public static readonly Brush Ground = Of("#0B0B0D"), Surface = Of("#17171B"), Soft = Of("#232329"), Ink = Of("#F4F4F6"), Detail = Of("#A3A3AD"), Red = Of("#E31414"), Good = Of("#3DCF8F");
    public static readonly ResourceDictionary Styles = (ResourceDictionary)XamlReader.Parse(@"
<ResourceDictionary xmlns='http://schemas.microsoft.com/winfx/2006/xaml/presentation' xmlns:x='http://schemas.microsoft.com/winfx/2006/xaml'>
 <Style x:Key='Focus'><Setter Property='Control.Template'><Setter.Value><ControlTemplate><Rectangle Margin='-3' RadiusX='14' RadiusY='14' StrokeThickness='2' Stroke='#F4F4F6'/></ControlTemplate></Setter.Value></Setter></Style>
 <Style TargetType='Button'><Setter Property='FocusVisualStyle' Value='{StaticResource Focus}'/><Setter Property='Cursor' Value='Hand'/><Setter Property='Foreground' Value='#F4F4F6'/><Setter Property='Background' Value='Transparent'/><Setter Property='HorizontalContentAlignment' Value='Center'/><Setter Property='Tag'><Setter.Value><CornerRadius>22</CornerRadius></Setter.Value></Setter>
  <Setter Property='Template'><Setter.Value><ControlTemplate TargetType='Button'>
   <Border x:Name='B' Background='{TemplateBinding Background}' CornerRadius='{Binding Tag, RelativeSource={RelativeSource TemplatedParent}}' Padding='{TemplateBinding Padding}'><Grid><Border x:Name='L' Background='White' Opacity='0' Margin='-40' IsHitTestVisible='False'/><ContentPresenter HorizontalAlignment='{TemplateBinding HorizontalContentAlignment}' VerticalAlignment='Center'/></Grid></Border>
   <ControlTemplate.Triggers><Trigger Property='IsMouseOver' Value='True'><Setter TargetName='B' Property='Opacity' Value='0.86'/></Trigger><Trigger Property='IsPressed' Value='True'><Setter TargetName='B' Property='Opacity' Value='0.7'/></Trigger><Trigger Property='IsEnabled' Value='False'><Setter TargetName='B' Property='Opacity' Value='0.5'/></Trigger></ControlTemplate.Triggers>
  </ControlTemplate></Setter.Value></Setter></Style>
 <Style TargetType='ScrollBar'><Setter Property='Width' Value='8'/><Setter Property='Template'><Setter.Value><ControlTemplate TargetType='ScrollBar'><Track x:Name='PART_Track' IsDirectionReversed='True'><Track.Thumb><Thumb><Thumb.Template><ControlTemplate TargetType='Thumb'><Border Background='#3A3A44' CornerRadius='4' Margin='1'/></ControlTemplate></Thumb.Template></Thumb></Track.Thumb></Track></ControlTemplate></Setter.Value></Setter></Style>
</ResourceDictionary>");
}

/// The app's own sign: a chrome D and three red bars. During a call the bars are the owner's voice.
sealed class Mark : FrameworkElement {
    readonly bool whole; readonly DispatcherTimer clock; double level; public Func<(bool live, bool working, float level)> State;
    static readonly Brush steel = Shade(new Point(0, .2), new Point(.8, .8), "#8C8C8C", "#F7F7F7", "#6E6E6E", "#EBEBEB", "#575757"), red = Shade(new Point(0, 0), new Point(1, 0), "#FF4A42", "#ED1212", "#B00808");
    static Brush Shade(Point a, Point b, params string[] c) { var g = new LinearGradientBrush { StartPoint = a, EndPoint = b }; for (var i = 0; i < c.Length; i++) g.GradientStops.Add(new GradientStop((Color)ColorConverter.ConvertFromString(c[i]), i / (c.Length - 1.0))); g.Freeze(); return g; }
    public Mark(double size, bool whole = true) {
        this.whole = whole; Width = Height = size; FlowDirection = FlowDirection.LeftToRight;
        clock = new DispatcherTimer(DispatcherPriority.Render) { Interval = TimeSpan.FromMilliseconds(33) }; clock.Tick += (_, __) => InvalidateVisual();
        IsVisibleChanged += (_, __) => Watch(); Unloaded += (_, __) => clock.Stop();
    }
    public void Watch() { if (IsVisible && State?.Invoke().live == true) clock.Start(); else clock.Stop(); InvalidateVisual(); }
    protected override void OnRender(DrawingContext g) {
        double s = Width, time = Environment.TickCount / 1000.0; var (live, working, now) = State?.Invoke() ?? (false, false, 0f);
        level += (now - level) * .4;
        double[] mid = whole ? new[] { .2, .293, .386 } : new[] { .24, .5, .76 }, high = whole ? new[] { .28, .5, .28 } : new[] { .36, .74, .36 }; var wide = s * (whole ? .074 : .17);
        Rect Bar(int i) {
            var h = high[i];
            if (live) h = working ? h * (.75 + .3 * Math.Sin(time * 7 + i * 1.6)) : h * (.62 + .06 * Math.Sin(time * 2 + i)) + level * (i == 1 ? .34 : .42);
            h = Math.Min(h, whole ? .8 : .98) * s; return new Rect(s * mid[i] - wide / 2, s / 2 - h / 2, wide, h);
        }
        if (whole) {
            var d = new PathFigure { StartPoint = new Point(s * .18, s * .211) };
            d.Segments.Add(new LineSegment(new Point(s * .5, s * .211), true)); d.Segments.Add(new ArcSegment(new Point(s * .5, s * .789), new Size(s * .289, s * .289), 0, true, SweepDirection.Clockwise, true)); d.Segments.Add(new LineSegment(new Point(s * .18, s * .789), true));
            g.DrawGeometry(null, new Pen(steel, s * .142), new PathGeometry(new[] { d }));
            var b = Bar(1); b.Inflate(s * .022, s * .022); g.DrawRoundedRectangle(Tint.Ground, null, b, b.Width / 2, b.Width / 2);
        }
        for (var i = 0; i < 3; i++) g.DrawRoundedRectangle(red, null, Bar(i), wide / 2, wide / 2);
    }
}

static class Make {
    public static readonly FontFamily Face = new FontFamily("Segoe UI, Tahoma");
    public static TextBlock Text(string s, double size, Brush color = null, bool bold = false) => new TextBlock { Text = s, FontSize = size, Foreground = color ?? Tint.Ink, FontWeight = bold ? FontWeights.SemiBold : FontWeights.Normal, TextWrapping = TextWrapping.Wrap, LineHeight = size * 1.45 };
    public static Button Pill(string s, Action go, bool main = true) {
        var b = new Button { Content = new TextBlock { Text = s, FontSize = 15, FontWeight = FontWeights.SemiBold, TextAlignment = TextAlignment.Center }, Background = main ? Tint.Red : Tint.Soft, MinHeight = 44, Padding = new Thickness(20, 0, 20, 0) };
        b.Click += (_, __) => go(); return b;
    }
    public static Border Box(UIElement inside, double pad = 16) => new Border { Background = Tint.Surface, CornerRadius = new CornerRadius(16), Padding = new Thickness(pad), Child = inside };
    public static StackPanel Stack(double gap, params UIElement[] all) { var s = new StackPanel(); foreach (var e in all.Where(e => e != null)) { if (s.Children.Count > 0 && e is FrameworkElement f) f.Margin = new Thickness(f.Margin.Left, gap + f.Margin.Top, f.Margin.Right, f.Margin.Bottom); s.Children.Add(e); } return s; }
    public static UIElement Pair(UIElement a, UIElement b) { var g = new Grid(); g.ColumnDefinitions.Add(new ColumnDefinition()); g.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(10) }); g.ColumnDefinitions.Add(new ColumnDefinition()); Grid.SetColumn(b, 2); g.Children.Add(a); g.Children.Add(b); return g; }
    public static UIElement Row(string title, string note = null, string value = null, Action go = null) {
        var d = new DockPanel { Margin = new Thickness(16, 11, 16, 11) };
        if (value != null) { var v = Text(value, 13, Tint.Detail); v.VerticalAlignment = VerticalAlignment.Center; v.Margin = new Thickness(12, 0, 0, 0); DockPanel.SetDock(v, Dock.Right); d.Children.Add(v); }
        d.Children.Add(Stack(2, Text(title, 14), note == null ? null : Text(note, 12.5, Tint.Detail)));
        if (go == null) return d;
        var b = new Button { Content = d, HorizontalContentAlignment = HorizontalAlignment.Stretch, Tag = new CornerRadius(16) }; System.Windows.Automation.AutomationProperties.SetName(b, title); b.Click += (_, __) => go(); return b;
    }
    public static UIElement Sheet(string title, params UIElement[] rows) { var box = Box(Stack(0, rows), 0); return title == null ? box : Stack(8, new Border { Padding = new Thickness(4, 0, 4, 0), Child = Text(title, 13, Tint.Detail, true) }, box); }
    public static Border Field(Control c, string hint, bool pill = false) {
        c.Background = Brushes.Transparent; c.BorderThickness = new Thickness(0); c.Foreground = Tint.Ink; c.FontSize = 14; c.VerticalContentAlignment = VerticalAlignment.Center;
        if (c is TextBox t) t.CaretBrush = Tint.Ink; if (c is PasswordBox p) p.CaretBrush = Tint.Ink;
        System.Windows.Automation.AutomationProperties.SetName(c, hint);
        var h = new TextBlock { Text = hint, FontSize = 14, Foreground = Tint.Detail, IsHitTestVisible = false, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(4, 0, 0, 0), TextTrimming = TextTrimming.CharacterEllipsis };
        void Look(object _, RoutedEventArgs __) => h.Visibility = (c is TextBox x ? x.Text : ((PasswordBox)c).Password) == "" ? Visibility.Visible : Visibility.Hidden;
        if (c is TextBox a) a.TextChanged += Look; else ((PasswordBox)c).PasswordChanged += Look; Look(null, null);
        var g = new Grid(); g.Children.Add(h); g.Children.Add(c);
        return new Border { Background = pill ? Tint.Surface : Tint.Soft, CornerRadius = new CornerRadius(pill ? 22 : 11), Height = pill ? 44 : 40, Padding = new Thickness(14, 0, 14, 0), Child = g };
    }
}

sealed class MainWindow : Window {
    static readonly Call call = Call.Now;
    string page = Store.On("setup", false) ? "home" : "setup", note = "", update = "", drawn = ""; bool testing; List<string> others = new List<string>();
    Mark mark; TextBlock state; StackPanel talk; ScrollViewer talkScroll; TextBox draft; string typed = "";
    public static string Version => Assembly.GetExecutingAssembly().GetName().Version.ToString(3);

    public MainWindow() {
        Title = "Ibra Dive"; Width = 520; Height = Math.Min(760, SystemParameters.WorkArea.Height - 20); MinWidth = 440; MinHeight = 520; Background = Tint.Ground; FontFamily = Make.Face; WindowStartupLocation = WindowStartupLocation.CenterScreen; UseLayoutRounding = true;
        Icon = System.Windows.Media.Imaging.BitmapFrame.Create(new Uri("pack://application:,,,/app.ico")); Resources = Tint.Styles;
        SourceInitialized += (_, __) => { var on = 1; Native.DwmSetWindowAttribute(new WindowInteropHelper(this).Handle, 20, ref on, 4); };
        // Closing keeps it ready beside the clock, where it can also be quit.
        Closing += (_, e) => { if (App.Quitting) return; e.Cancel = true; Hide(); App.Tray.Hint(); };
        Activated += (_, __) => call.Refresh(); Deactivated += (_, __) => call.Refresh();
        call.Changed += Sync; call.Aside += () => { if (IsVisible && WindowState != WindowState.Minimized) WindowState = WindowState.Minimized; };
        Draw();
    }
    public void Go(string p) { page = p; note = ""; Draw(); }
    public void Come() { Show(); if (WindowState == WindowState.Minimized) WindowState = WindowState.Normal; Activate(); Hands.Front(new WindowInteropHelper(this).Handle); }
    void Sync() {
        if (page != "home") return;
        if (drawn != $"{call.On}{call.Question}{call.Listening}") { Draw(); return; }
        mark?.Watch(); if (state != null) state.Text = Now; Talk();
    }
    static string Now => call.On ? call.Line : call.Last == "" ? T("كول شتريد، وهو يسويه", "Say what you need") : call.Last;
    void Draw() {
        FlowDirection = Arabic ? FlowDirection.RightToLeft : FlowDirection.LeftToRight; Language = XmlLanguage.GetLanguage(Arabic ? "ar-IQ" : "en-US");
        mark = null; state = null; talk = null; if (draft != null) typed = draft.Text; draft = null;
        if (page == "home") { drawn = $"{call.On}{call.Question}{call.Listening}"; Content = Home(); draft?.Focus(); return; }
        var body = Make.Stack(18, (page == "setup" ? Setup() : page == "ai" ? Ai() : page == "help" ? Help() : page == "about" ? About() : Settings()).ToArray()); body.Margin = new Thickness(24, 8, 24, 28); body.MaxWidth = 600;
        var all = new DockPanel();
        if (page != "setup") {
            var back = new Button { Content = Make.Text(Arabic ? "→" : "←", 20), Width = 44, Height = 40, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(14, 8, 14, 0) }; System.Windows.Automation.AutomationProperties.SetName(back, T("رجوع", "Back"));
            back.Click += (_, __) => Go(page == "ai" && !Store.On("setup", false) ? "setup" : page == "settings" ? "home" : "settings"); DockPanel.SetDock(back, Dock.Top); all.Children.Add(back);
        } else body.Margin = new Thickness(24, 24, 24, 28);
        all.Children.Add(new ScrollViewer { Content = body, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, Focusable = false }); Content = all;
    }
    static UIElement Title_(string words, string more = null) => Make.Stack(6, Make.Text(words, 26, null, true), more == null ? null : Make.Text(more, 14, Tint.Detail));
    static void Web(string url) => Hands.Start(url);

    UIElement Home() {
        var g = new Grid { Margin = new Thickness(24, 12, 24, 20) }; g.RowDefinitions.Add(new RowDefinition()); g.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        mark = new Mark(170) { State = () => (call.On, call.Working, call.Level), Cursor = Cursors.Hand }; mark.MouseLeftButtonUp += (_, __) => call.Toggle();
        state = Make.Text(Now, 20, null, true); state.TextAlignment = TextAlignment.Center; state.MaxHeight = 118;
        var top = Make.Stack(14, mark, state); top.VerticalAlignment = VerticalAlignment.Center; g.Children.Add(top);
        UIElement mid;
        if (call.Question != null) mid = Make.Box(Make.Stack(12, Make.Text(call.Question, 16, null, true), Make.Pair(Make.Pill(T("سماح", "Allow"), () => call.Reply(true)), Make.Pill(T("عدم السماح", "Don’t Allow"), () => call.Reply(false), false))));
        else if (call.On) { talk = new StackPanel(); talkScroll = new ScrollViewer { Content = talk, Height = 130, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, Focusable = false }; Talk(); mid = talkScroll; }
        else mid = Make.Sheet(T("جرّب تكول", "Try saying"), new[] { T("افتح المتصفح ودورلي على سعر الدولار اليوم", "Open the browser and find today’s dollar rate"), T("اكتبلي ملاحظة بيها مواعيد باچر", "Write a note with tomorrow’s appointments"), T("افتح التنزيلات ورتبها حسب التاريخ", "Open Downloads and sort it by date") }
            .Select(w => Make.Row(T("«" + w + "»", "“" + w + "”"), null, null, () => { call.Start(); call.Take(w); })).ToArray());
        UIElement type = null;
        if (call.On) {
            draft = new TextBox { Text = typed, MaxLength = 4000 }; var d = draft; draft.KeyDown += (_, e) => { if (e.Key == Key.Enter && d.Text.Trim() != "") { var w = d.Text; d.Text = typed = ""; call.Take(w); } };
            type = Make.Field(draft, T("أو اكتب طلبك هنا واضغط Enter", "Or type your request and press Enter"), true);
        }
        UIElement links = null;
        if (!call.On) {
            var row = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Center };
            foreach (var (name, to) in new[] { (T("شلون يشتغل", "How it works"), "help"), (T("الإعدادات", "Settings"), "settings") }) { var b = new Button { Content = Make.Text(name, 14, Tint.Detail, true), Padding = new Thickness(14, 6, 14, 6) }; b.Click += (_, __) => Go(to); row.Children.Add(b); }
            links = row;
        }
        var low = Make.Stack(14, mid, type, Make.Pill(call.On ? T("إيقاف", "Stop") : T("ابدأ", "Start"), call.Toggle, !call.On), links); Grid.SetRow(low, 1); g.Children.Add(low);
        return g;
    }
    void Talk() {
        if (talk == null) return;
        talk.Children.Clear();
        if (call.Lines.Count == 0) talk.Children.Add(Make.Text(T("اطلع لأي برنامج وتكلّم. يبقى يسمعك ويشتغل لحد ما توقفه.", "Go to any app and talk. It keeps listening until you stop it."), 14, Tint.Detail));
        foreach (var (mine, text) in call.Lines.Skip(Math.Max(0, call.Lines.Count - 60))) { var l = Make.Text((mine ? T("أنت: ", "You: ") : "Dive: ") + text, 14, mine ? Tint.Ink : Tint.Detail); l.Margin = new Thickness(0, 0, 0, 6); talk.Children.Add(l); }
        talkScroll.ScrollToEnd();
    }
    UIElement Step(int n, bool done, string name, string words, string button, Action go) => Make.Box(Make.Stack(8, Make.Text((done ? "✓  " : n + "  ") + name, 16, done ? Tint.Good : Tint.Ink, true), Make.Text(words, 13, Tint.Detail), button == null ? null : Make.Pill(button, go, !done)));
    IEnumerable<UIElement> Setup() {
        yield return new Mark(76) { HorizontalAlignment = HorizontalAlignment.Left };
        yield return Title_(T("حاسبتك تمشي بصوتك", "Your PC, by voice"), T("كول شتريد، وIbra Dive يفتح البرامج ويضغط ويكتب بدالك. خطوتين مرة وحدة.", "Say what you need. Ibra Dive opens apps, clicks and types for you. Two steps, once."));
        yield return Step(1, Brain.Ready, T("الذكاء", "The AI"), T("هو اللي يفهم طلبك ويسمعك ويقرا الشاشة. Gemini من كوكل بيه مفتاح مجاني.", "It understands you, hears you and reads the screen. Google Gemini has a free key."), Brain.Ready ? T("تغيير", "Change") : T("ربط الذكاء", "Connect an AI"), () => Go("ai"));
        yield return Step(2, Ears.Microphone, T("المايك", "Microphone"), Ears.Microphone ? T("لكيت مايك. إذا ما سمعك، افحص السماح من إعدادات الويندوز.", "Found a microphone. If it can’t hear you, check the permission in Windows Settings.") : T("وصّل مايك أو سماعة بيها مايك. بدونه تكدر تكتب طلبك.", "Connect a microphone or headset. Without one you can type."), T("إعدادات المايك", "Microphone settings"), () => Web("ms-settings:privacy-microphone"));
        yield return Make.Pill(Brain.Ready ? T("تم", "Done") : T("كمّل بعدين", "Finish later"), () => { Store.Put("setup", true); Go("home"); }, Brain.Ready);
        var other = new Button { Content = Make.Text(T("English", "العربية"), 14, Tint.Detail, true), Padding = new Thickness(14, 6, 14, 6), HorizontalAlignment = HorizontalAlignment.Center }; other.Click += (_, __) => { Store.Put("lang", Arabic ? "en" : "ar"); App.Tray.Name(); Draw(); }; yield return other;
    }
    UIElement Switch(string name, string more, bool on, Action<bool> set) => Make.Row(name, more, on ? T("شغّال", "On") : T("مطفي", "Off"), () => { set(!on); Draw(); });
    IEnumerable<UIElement> Settings() {
        yield return Title_(T("الإعدادات", "Settings"));
        if (!Brain.Ready) yield return Make.Sheet(T("باقي عليك", "To do"), Make.Row(T("كمّل الإعداد", "Finish setup"), null, "›", () => Go("setup")));
        yield return Make.Sheet(null, Make.Row(T("الذكاء", "Your AI"), null, Brain.At_.Id == "custom" ? T("خاص", "Custom") : Brain.At_.Name, () => Go("ai")), Make.Row(T("اللغة", "Language"), null, T("العربية", "English"), () => { Store.Put("lang", Arabic ? "en" : "ar"); App.Tray.Name(); call.Refresh(); Draw(); }),
            Switch(T("يرد بالصوت", "Speak replies"), Mouth.Has(Arabic) ? null : T("حاسبتك ما بيها صوت عربي، فالرد يطلع كتابة. تنزله من الصف اللي جوه.", "This PC has no voice for this language, so replies are written. Add one below."), Store.On("speak", true), v => Store.Put("speak", v)),
            Mouth.Has(Arabic) ? null : Make.Row(T("تنزيل صوت", "Add a voice"), T("إعدادات الويندوز › الكلام › إضافة أصوات", "Windows Settings › Speech › Add voices"), "›", () => Web("ms-settings:speech")),
            Switch(T("يشتغل ويه الويندوز", "Start with Windows"), T("يبقى جاهز جنب الساعة.", "It waits beside the clock."), App.AtLogin, v => App.AtLogin = v));
        yield return Make.Sheet(null, Make.Row(T("البداية من أي برنامج", "Start from any app"), T("اضغط Ctrl + Alt + D، أو من أيقونته جنب الساعة.", "Press Ctrl + Alt + D, or use the icon beside the clock.")));
        yield return Make.Sheet(null, Make.Row(T("شلون يشتغل", "How it works"), null, "›", () => Go("help")), Make.Row(T("البحث عن تحديث", "Check for an update"), update == "" ? null : update, Version, Check), Make.Row(T("حول", "About"), null, "›", () => Go("about")));
    }
    IEnumerable<UIElement> Ai() {
        var at = Brain.At_; var saved = Secret(at.Id) != "";
        yield return Title_(T("الذكاء", "Your AI"), T("صورة الشاشة وصوتك وطلبك يروحون للخدمة اللي تختارها، بس وقت المكالمة.", "Your screen, voice and requests go to the service you choose, only during a call."));
        string About_(string id) => id == "gemini" ? T("مفتاح مجاني من كوكل. الأفضل للبداية.", "A free key from Google. Best to begin with.") : id == "openrouter" ? T("أدق الموديلات، تدفع على كد الاستعمال.", "The most accurate models. Pay as you go.") : id == "openai" ? T("مفتاحك من OpenAI.", "Your own OpenAI key.") : T("أي خدمة متوافقة مع OpenAI، أو موديل على حاسبتك.", "Any OpenAI-compatible service, or a model on this PC.");
        yield return Make.Sheet(null, Provider.All.Select(p => Make.Row(p.Id == "custom" ? T("خاص", "Custom") : p.Name, About_(p.Id), p.Id == at.Id ? "●" : "○", () => { Store.Put("brain", p.Id); note = ""; others.Clear(); Draw(); })).ToArray());
        var box = new List<UIElement>();
        if (at.Id == "custom") foreach (var (key, hint) in new[] { ("custom.base", T("العنوان، مثل http://localhost:11434/v1", "Address, such as http://localhost:11434/v1")), ("model.custom", T("اسم الموديل", "Model name")) }) { var t = new TextBox { Text = Get(key), FlowDirection = FlowDirection.LeftToRight }; t.TextChanged += (_, __) => Store.Put(key, t.Text.Trim()); box.Add(Make.Field(t, hint)); }
        var secret = new PasswordBox { FlowDirection = FlowDirection.LeftToRight };
        box.Add(Make.Field(secret, saved ? T("المفتاح محفوظ. الصق غيره للتبديل.", "The key is saved. Paste another to replace it.") : T("الصق المفتاح هنا", "Paste the key here")));
        var go = Make.Pill(testing ? T("أجرّب…", "Testing…") : T("حفظ وتجربة", "Save and test"), () => Test(secret.Password)); go.IsEnabled = !testing; box.Add(go);
        if (note != "") box.Add(Make.Text(note, 14));
        if (at.Page != "") box.Add(Make.Pill(at.Id == "gemini" ? T("جيب المفتاح المجاني من كوكل", "Get the free key from Google") : T("افتح صفحة المفاتيح", "Open the page for keys"), () => Web(at.Page), false));
        if (at.Id == "gemini") box.Add(Make.Text(T("بالخطة المجانية كوكل ممكن تستخدم اللي ترسله لتحسين خدماتها، وعدد الطلبات باليوم محدود.", "On the free plan Google may use what you send to improve its services, and requests per day are limited."), 12, Tint.Detail));
        else if (at.Id != "custom" && !Brain.Hears) box.Add(Make.Text(T("السمع يحتاج مفتاح Gemini المجاني هم. اختار Gemini فوك واحفظ مفتاحه، وبعدها ارجع لهاي الخدمة.", "Hearing you also needs the free Gemini key. Choose Gemini above, save its key, then come back to this service."), 12, Tint.Detail));
        yield return Make.Box(Make.Stack(10, box.ToArray()));
        if (at.Id != "custom") yield return Make.Sheet(T("الموديل", "Model"), at.Models.Concat(new[] { Brain.Model }).Concat(others).Distinct().Select(m => Make.Row("\u200E" + m, null, m == Brain.Model ? "●" : "○", () => { Store.Put("model." + at.Id, m); Draw(); }))
            .Concat(others.Count > 0 ? new UIElement[0] : new[] { Make.Row(T("موديلات ثانية", "Other models"), null, "›", async () => { try { others = await Brain.Models(); } catch (Fail f) { note = f.Message; } Draw(); }) }).ToArray());
        if (saved) yield return Make.Sheet(null, Make.Row(T("مسح المفتاح من الحاسبة", "Remove the key from this PC"), null, null, () => { Keep(at.Id, ""); note = ""; Draw(); }));
    }
    public async void Test(string key) {
        if (Clean(key) != "") Keep(Brain.At_.Id, Clean(key));
        if (!Brain.Ready) { note = T("الصق المفتاح أول.", "Paste the key first."); Draw(); return; }
        testing = true; note = ""; Draw();
        try {
            await Brain.Ask(new object[] { new Map { ["role"] = "user", ["content"] = "Call reply with the word OK." } }, new object[] { new Map { ["type"] = "function", ["function"] = new Map { ["name"] = "reply", ["description"] = "Answer.", ["parameters"] = new Map { ["type"] = "object", ["properties"] = new Map { ["text"] = new Map { ["type"] = "string" } } } } } }, System.Threading.CancellationToken.None);
            note = T("يشتغل. كلشي جاهز، ارجع واضغط ابدأ.", "It works. All set: go back and press Start.");
        } catch (Fail f) { note = f.Message; }
        testing = false; if (page == "ai") Draw();
    }
    IEnumerable<UIElement> Help() {
        yield return Title_(T("شلون يشتغل", "How it works"));
        yield return Make.Sheet(null, Make.Row(T("ابدأ", "Start"), T("اضغط ابدأ أو Ctrl + Alt + D واطلع لأي برنامج. الشريط الأسود فوك يكلك هو شديسوي.", "Click Start or press Ctrl + Alt + D and go to any app. The dark bar on top says what it’s doing.")), Make.Row(T("تكلّم", "Talk"), T("كول الطلب مرة وحدة كامل. طلب جديد يلغي القديم.", "Say the whole request. A new one replaces the old one.")),
            Make.Row(T("وقفه", "Stop"), T("كول «وقف» يترك الطلب، أو «مع السلامة» تنتهي المكالمة، أو اضغط × بالشريط. تنتهي وحدها بعد دقيقتين سكوت.", "Say “stop” to drop a request, “goodbye” to end the call, or press × on the bar. It ends by itself after two quiet minutes.")));
        yield return Make.Sheet(T("أشياء لازم تعرفها", "Good to know"), Make.Row(T("يسألك قبل الدفع", "It asks before paying"), T("وقبل الحذف أو الإرسال إذا ما طلبته. هاي تعليمات للذكاء، فخلي عينك على الشاشة.", "And before deleting or sending something you didn’t ask for. These are instructions to an AI, so keep an eye on it.")), Make.Row(T("كلمات السر", "Passwords"), T("ما يكتبها. اكتبها أنت.", "It never types them. You do.")),
            Make.Row(T("برامج المسؤول", "Administrator apps"), T("الويندوز يمنعه يضغط بالبرامج المفتوحة كمسؤول، مثل مدير المهام أحياناً.", "Windows stops it from clicking in apps that run as administrator, such as Task Manager at times.")), Make.Row(T("شنو ينرسل", "What is sent"), T("صورة الشاشة وأسماء الأزرار وصوتك وطلبك، للخدمة اللي اخترتها. السمع دائماً على Gemini إلا إذا اخترت خدمة خاصة.", "The screen, the names of its controls, your voice and your request, to the service you chose. Gemini always does the hearing, unless you use a custom service.")));
    }
    IEnumerable<UIElement> About() {
        yield return new Mark(92) { HorizontalAlignment = HorizontalAlignment.Left };
        yield return Title_("Ibra Dive", T("برمجة وتطوير ابراهيم الخزرجي", "Developed by Ibrahim Alkhazraji") + "\n" + T("الإصدار ", "Version ") + Version);
        yield return Make.Sheet(null, Make.Row(T("موقع تطبيقاتي", "My apps"), "ibraprogram.netlify.app", "›", () => Web("https://ibraprogram.netlify.app/")), Make.Row("Telegram", "t.me/ibraprogram", "›", () => Web("https://t.me/ibraprogram")), Make.Row("TikTok", "\u200E@ibraprogram", "›", () => Web("https://www.tiktok.com/@ibraprogram")));
        yield return Make.Sheet(T("المصدر المفتوح", "Open source"), Make.Row("Mobile Dive", T("هذا التطبيق مبني على فكرة وتعليمات Mobile Dive للآيفون، من PallavAg. رخصة Apache 2.0. مستقل عن Google وOpenAI وMicrosoft.", "Based on the design and instructions of Mobile Dive for iPhone by PallavAg, Apache 2.0. Not affiliated with Google, OpenAI or Microsoft."), "›", () => Web("https://github.com/PallavAg/mobile-dive")));
    }
    async void Check() {
        update = T("أفحص…", "Checking…"); Draw();
        try {
            var tag = (await Brain.Newest())?.TrimStart('v');
            update = tag == null || !System.Version.TryParse(tag, out var there) ? T("آخر الإصدارات بموقع تطبيقاتي", "See my apps site for the latest version") : there > new Version(Version) ? T("أكو إصدار جديد. حمّله من موقع تطبيقاتي.", "There’s a new version on my apps site.") : T("نسختك هي الأحدث", "You have the latest version");
        } catch (Exception) { update = T("ما كدرت أفحص. شوف الإنترنت.", "Couldn’t check. Look at your internet."); }
        if (page == "settings") Draw();
    }
}

/// The bar over other apps: the state of the call, or a question. It never takes the focus.
sealed class PanelWindow : Window {
    static readonly Call call = Call.Now; readonly Mark mark; readonly TextBlock words; readonly Border ask; string asked;
    public PanelWindow() {
        Title = "Ibra Dive bar"; WindowStyle = WindowStyle.None; AllowsTransparency = true; Background = Brushes.Transparent; Topmost = true; ShowInTaskbar = false; ShowActivated = false; Focusable = false; ResizeMode = ResizeMode.NoResize; SizeToContent = SizeToContent.Height; Width = 520; FontFamily = Make.Face; Resources = Tint.Styles;
        mark = new Mark(24, false) { State = () => (call.On, call.Working, call.Level) };
        words = Make.Text("", 14); words.MaxWidth = 400; words.MaxHeight = 110; words.TextTrimming = TextTrimming.CharacterEllipsis; words.VerticalAlignment = VerticalAlignment.Center; words.Margin = new Thickness(12, 0, 12, 0);
        var stop = new Button { Content = new TextBlock { Text = "✕", FontSize = 11, FontWeight = FontWeights.Bold }, Background = Tint.Red, Width = 28, Height = 28, Tag = new CornerRadius(14), Focusable = false }; stop.Click += (_, __) => call.End(); System.Windows.Automation.AutomationProperties.SetName(stop, T("إيقاف", "Stop"));
        var row = new DockPanel(); DockPanel.SetDock(stop, Dock.Right); DockPanel.SetDock(mark, Dock.Left); row.Children.Add(stop); row.Children.Add(mark); row.Children.Add(words);
        ask = new Border { Visibility = Visibility.Collapsed };
        Content = new Border { Background = Tint.Of("#F20B0B0D"), BorderBrush = Tint.Of("#30FFFFFF"), BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(23), HorizontalAlignment = HorizontalAlignment.Center, Padding = new Thickness(14, 8, 8, 8), Child = Make.Stack(0, row, ask) };
        SourceInitialized += (_, __) => {
            var h = new WindowInteropHelper(this).Handle; Native.SetWindowLong(h, -20, Native.GetWindowLong(h, -20) | 0x08000000 | 0x80);
#if !TEST
            // The model looks at the owner's apps, not at this bar.
            Native.SetWindowDisplayAffinity(h, 0x11);
#endif
        };
        SizeChanged += (_, __) => Place(); call.Changed += Sync;
    }
    void Place() { var w = SystemParameters.WorkArea; Left = w.Left + (w.Width - ActualWidth) / 2; Top = w.Top + 8; }
    void Sync() {
        // The main window already says all of this.
        if (!call.On || App.Window?.IsActive == true) { Hide(); return; }
        FlowDirection = Arabic ? FlowDirection.RightToLeft : FlowDirection.LeftToRight;
        words.Text = call.Question ?? call.Line; words.FontWeight = call.Question == null ? FontWeights.Normal : FontWeights.SemiBold;
        if (asked != call.Question) {
            asked = call.Question; ask.Visibility = asked == null ? Visibility.Collapsed : Visibility.Visible; ask.Margin = new Thickness(0, 12, 6, 6);
            if (asked != null) { Button yes = Make.Pill(T("سماح", "Allow"), () => call.Reply(true)), no = Make.Pill(T("عدم السماح", "Don’t Allow"), () => call.Reply(false), false); yes.Focusable = no.Focusable = false; ask.Child = Make.Pair(yes, no); ask.MinWidth = 340; }
        }
        if (!IsVisible) { Show(); Place(); }
        mark.Watch();
    }
}
}
