using System;
using System.Collections.Generic;
using System.Linq;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Threading;
using static IbraDive.Store;

namespace IbraDive {
enum Stage { Listening, Hearing, Thinking, Acting, Asking, Done, Stopped }

/// One call, from Start until Stop, and what the windows show about it.
sealed class Call {
    public static readonly Call Now = new Call();
    readonly Dispatcher main = Dispatcher.CurrentDispatcher; readonly Agent agent; readonly DispatcherTimer clock, rest;
    Ears ears; bool? answer; bool asked; int refused;
    public event Action Changed;
    public event Action Aside;
    public bool On { get; private set; }
    public Stage Stage { get; private set; }
    public string Words { get; private set; } = "";
    public string Last { get; private set; } = "";
    public string Question { get; private set; }
    public float Level { get; private set; }
    public readonly List<(bool mine, string text)> Lines = new List<(bool, string)>();
    public bool Listening => ears != null;
    public bool Working => On && (Stage == Stage.Thinking || Stage == Stage.Acting);
    public string Line {
        get {
            switch (Stage) {
                case Stage.Thinking: return T("أفكر", "Thinking");
                case Stage.Listening: return Listening ? T("تكلّم", "Listening") : T("اكتب طلبك", "Type your request");
                case Stage.Hearing when Words == "" || Words == "…": return T("أسمعك", "Hearing you");
                default: return Words == "" ? T("تكلّم", "Listening") : Words;
            }
        }
    }
    Call() {
        agent = new Agent(this);
        // Two minutes without work end a call, like the original.
        clock = new DispatcherTimer(TimeSpan.FromSeconds(5), DispatcherPriority.Normal, (_, __) => { if (On && !agent.Busy && DateTime.Now - agent.IdleSince > TimeSpan.FromMinutes(2)) End(T("سكتت المكالمة لأن ماكو طلب صار دقيقتين.", "The call ended after two minutes without a request.")); }, main); clock.Stop();
        rest = new DispatcherTimer(DispatcherPriority.Normal, main); rest.Tick += (_, __) => { rest.Stop(); if (On && (Stage == Stage.Done || Stage == Stage.Stopped || Stage == Stage.Hearing)) { Stage = Stage.Listening; Words = ""; Tell(); } };
    }
    void Tell() => Changed?.Invoke();
    public void Refresh() => Tell();
    public void StepAside() => Aside?.Invoke();
    public void Toggle() { if (On) End(); else Start(); }
    public void Start(bool listen = true) {
        if (On) return;
        On = true; Last = ""; Lines.Clear(); Stage = Stage.Listening; Words = ""; refused = 0; asked = false; agent.Stop();
        if (listen) {
            if (!Ears.Microphone) Trouble(T("ماكو مايك بالحاسبة. اكتب طلبك.", "This PC has no microphone. Type your request."), true);
            else if (!Brain.Hears) Trouble(T("حتى يسمعك لازم مفتاح Gemini المجاني. تكدر تكتب طلبك هسه.", "To hear you it needs the free Gemini key. You can type for now."), true);
            else Hear().Start();
        }
        clock.Start(); Tell();
    }
    public Ears Hear() {
        void Later(Action a) => main.BeginInvoke(a);
        var e = ears = new Ears();
        e.Part = w => Later(() => { if (ears == e && !agent.Busy) Show(Stage.Hearing, w); });
        e.Whole = w => Later(() => { if (ears == e) Take(w); });
        e.Level = v => Later(() => { if (ears == e) Level = v; });
        e.Trouble = (w, over) => Later(() => { if (ears == e) Trouble(w, over); });
        return e;
    }
    void Trouble(string words, bool over) { if (over) { ears?.Stop(); ears = null; Level = 0; } Lines.Add((false, words)); Show(Stage.Stopped, words); }
    public void End(string why = "") {
        if (!On) return;
        On = false; Last = why; answer = false; Question = null; Level = 0;
        clock.Stop(); rest.Stop(); agent.Stop(); ears?.Stop(); ears = null; Mouth.Hush(); Tell();
    }
    public void Take(string said) {
        said = said.Trim();
        if (!On || said == "") return;
        Mouth.Hush(); ears?.Pause(false);
        Lines.Add((true, said)); Tell();
        if (Question != null && Agent.YesNo(said) is bool yes) { answer = yes; return; }
        if (Agent.Stops(said) && agent.Busy) { answer = false; agent.Stop(); Show(Stage.Stopped, T("وقفت", "Stopped")); return; }
        if (Agent.Ends(said)) { End(); return; }
        if (Question != null) answer = false;
        asked = false; agent.Request(said);
    }
    public void Reply(bool yes) { if (Question != null) answer = yes; }

    // The agent's side

    public void Show(Stage stage, string words = "") {
        if (!On) return;
        Stage = stage; Words = words; rest.Stop(); Tell();
        if (stage != Stage.Done && stage != Stage.Stopped && stage != Stage.Hearing) return;
        rest.Interval = TimeSpan.FromSeconds(stage == Stage.Hearing ? 4 : Math.Min(6 + words.Length / 18, 15)); rest.Start();
    }
    public void Say(string text) {
        if (!On || text == "") return;
        asked = text.EndsWith("?") || text.EndsWith("؟");
        Lines.Add((false, text)); Tell();
        if (!On_("speak")) return;
        var e = ears;
        Mouth.Say(text, () => e?.Pause(true), () => { Thread.Sleep(150); e?.Pause(false); });
    }
    static bool On_(string key) => Store.On(key, true);
    /// Silence is a no. Nothing here ever answers yes for the owner.
    public async Task<bool> Allow(string text, CancellationToken stop) {
        answer = null; Question = text; Show(Stage.Asking, text); Say(text);
        try {
            for (var end = DateTime.Now.AddSeconds(90); answer == null && DateTime.Now < end && On && !stop.IsCancellationRequested;) await Task.Delay(50);
            return answer == true && On && !stop.IsCancellationRequested;
        } finally { Question = null; answer = null; Tell(); }
    }
    /// Hanging up right after a question would cut the owner off.
    public bool MayHangUp() { if (!asked || refused >= 2) return true; refused++; return false; }
}
}
