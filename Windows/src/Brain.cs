using System;
using System.Collections;
using System.Collections.Generic;
using System.Linq;
using System.Net.Http;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using static IbraDive.Store;

namespace IbraDive {
class Map : Dictionary<string, object> { }
class Provider {
    public string Id, Name = "", Base = "", Page = "";
    public string[] Models = new string[0];
    public static readonly Provider[] All = {
        new Provider { Id = "gemini", Name = "Google Gemini", Base = "https://generativelanguage.googleapis.com/v1beta/openai", Page = "https://aistudio.google.com/apikey", Models = new[] { "gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-3.6-flash" } },
        new Provider { Id = "openrouter", Name = "OpenRouter", Base = "https://openrouter.ai/api/v1", Page = "https://openrouter.ai/keys", Models = new[] { "anthropic/claude-sonnet-5.6", "anthropic/claude-haiku-5.5", "openai/gpt-6.1-terra", "anthropic/claude-opus-5.6" } },
        new Provider { Id = "openai", Name = "OpenAI", Base = "https://api.openai.com/v1", Page = "https://platform.openai.com/api-keys", Models = new[] { "gpt-6.1-terra" } },
        new Provider { Id = "custom" },
    };
}
/// What went wrong, in words for the owner.
class Fail : Exception { public readonly int Status; public Fail(int status, string words) : base(words) { Status = status; } }

/// The model that reads the screen and picks the steps, on the owner's own account.
static class Brain {
    static readonly HttpClient web = Client();
    static HttpClient Client() {
        System.Net.ServicePointManager.Expect100Continue = false;
        System.Net.ServicePointManager.DefaultConnectionLimit = 8;
        var c = new HttpClient { Timeout = TimeSpan.FromSeconds(60) };
        c.DefaultRequestHeaders.TryAddWithoutValidation("User-Agent", "Ibra-Dive");
        c.DefaultRequestHeaders.TryAddWithoutValidation("X-Title", "Ibra Dive");
        return c;
    }
    static JavaScriptSerializer Json => new JavaScriptSerializer { MaxJsonLength = int.MaxValue, RecursionLimit = 200 };
    public static string Write(object o) => Json.Serialize(o);
    public static IDictionary<string, object> Read(string s) => Json.DeserializeObject(s) as IDictionary<string, object>;
    public static object At(object o, params object[] path) {
        foreach (var p in path) {
            if (p is int i) { var l = o as IList; o = l != null && l.Count > i ? l[i] : null; }
            else o = o is IDictionary<string, object> d && d.TryGetValue((string)p, out var v) ? v : null;
        }
        return o;
    }

    public static Provider At_ => Provider.All.FirstOrDefault(p => p.Id == Get("brain", "gemini")) ?? Provider.All[0];
    static string BaseOf(Provider p) => p.Id == "custom" ? Get("custom.base").Trim().TrimEnd('/') : p.Base;
    static string ModelOf(Provider p) => Get("model." + p.Id, p.Models.FirstOrDefault() ?? "");
    static bool ReadyFor(Provider p) => p.Id == "custom" ? BaseOf(p) != "" && ModelOf(p) != "" : Secret(p.Id) != "";
    public static string Model => ModelOf(At_);
    public static bool Ready => ReadyFor(At_);
    /// Windows has no Arabic speech recognition for apps, so Gemini hears, even when another model does the work.
    static Provider Listener => At_.Id == "gemini" || At_.Id == "custom" ? At_ : Provider.All[0];
    public static bool Hears => ReadyFor(Listener);
    /// These count in the picture's pixels. The others count in thousandths.
    public static bool Pixels { get { var m = Model.ToLowerInvariant(); return m.Contains("claude") || m.Contains("gpt"); } }

    /// The service's own reason, without the key.
    static string Reason(string text, Provider p) {
        object r = null; try { r = Json.DeserializeObject(text); } catch (Exception) { }
        var why = (At(r, "error", "message") ?? At(r, 0, "error", "message") ?? At(r, "error") ?? At(r, "message")) as string ?? "";
        var key = Secret(p.Id); if (key != "") why = why.Replace(key, "…");
        why = System.Text.RegularExpressions.Regex.Replace(why, @"\s+", " ").Trim(); return why.Length > 260 ? why.Substring(0, 260) + "…" : why;
    }
    static Fail Explain(int code, Provider p, string text = "") {
        var why = Reason(text, p); var f = Plain(code, p, why.ToLowerInvariant());
        return why == "" ? f : new Fail(f.Status, f.Message + "\n\u200E" + why + " (" + code + ")");
    }
    static Fail Plain(int code, Provider p, string why) {
        var who = p.Id == "custom" ? ModelOf(p) : p.Name;
        if (why.Contains("denied access")) return new Fail(403, T(who + " مانع هذا المشروع. سوي مفتاح بمشروع جديد، وإذا بقى سوي مفتاح بحساب كوكل ثاني.", who + " blocked this project. Make a key in a new project, or with another Google account."));
        if (why.Contains("leaked")) return new Fail(403, T("هذا المفتاح انكشف وكوكل وقفته. سوي مفتاح جديد.", "This key was exposed, so it was turned off. Make a new one."));
        if (why.Contains("location is not supported")) return new Fail(403, T("كوكل ما تفتح الخدمة من مكان اتصالك الحالي. إذا مشغل VPN سده أو بدّل بلده.", "Google doesn’t offer this where your connection is. If a VPN is on, turn it off or change its country."));
        if (why.Contains("api key") || why.Contains("auth key") || why.Contains("api_key")) return new Fail(401, T(who + " يكول المفتاح مو صحيح. انسخه كامل من جديد، أو سوي مفتاح جديد.", who + " says the key isn’t valid. Copy the whole key again, or make a new one."));
        switch (code) {
            case 400: return new Fail(code, T("الموديل رفض الطلب. جرّب موديل ثاني أو تأكد من المفتاح.", "The model turned down the request. Try another model or check the key."));
            case 401: case 403: return new Fail(code, T(who + " ما قبل المفتاح. وصّله من جديد.", who + " didn’t accept the key. Connect it again."));
            case 402: return new Fail(code, T("خلص رصيدك في " + who + ".", "Your " + who + " credit has run out."));
            case 404: return new Fail(code, T("هذا الموديل ما موجود. اختار غيره.", "That model isn’t available. Pick another one."));
            case 429: return new Fail(code, T("وصلت الحد المسموح حالياً. انتظر شوية أو بدّل الموديل.", "You’ve reached the limit for now. Wait a little or switch the model."));
            default: return new Fail(code, T(who + " بيه مشكلة هسه (" + code + ").", who + " has a problem right now (" + code + ")."));
        }
    }
    static async Task<IDictionary<string, object>> Send(Provider p, string path, object body, CancellationToken stop) {
        if (!Uri.TryCreate(BaseOf(p) + path, UriKind.Absolute, out var url)) throw new Fail(400, T("العنوان مو صحيح.", "The address isn’t valid."));
        using (var q = new HttpRequestMessage(body == null ? HttpMethod.Get : HttpMethod.Post, url)) {
            var key = Secret(p.Id);
            if (key != "") q.Headers.TryAddWithoutValidation("Authorization", "Bearer " + key);
            if (body != null) q.Content = new StringContent(await Task.Run(() => Write(body), stop), Encoding.UTF8, "application/json");
            int code; string text;
            try { using (var r = await web.SendAsync(q, stop)) { code = (int)r.StatusCode; text = await r.Content.ReadAsStringAsync(); } }
            catch (HttpRequestException) { throw new Fail(0, T("ما وصلت للذكاء. افحص الإنترنت.", "Couldn’t reach the AI. Check your internet.")); }
            catch (TaskCanceledException) when (!stop.IsCancellationRequested) { throw new Fail(0, T("الذكاء تأخر هواية. جرّب مرة ثانية.", "The AI took too long. Try again.")); }
            if (code != 200) throw Explain(code, p, text);
            IDictionary<string, object> reply = null;
            try { reply = Read(text); } catch (ArgumentException) { }
            if (reply == null) throw new Fail(500, T("رد الذكاء ما انفهم.", "The AI’s answer wasn’t readable."));
            if (At(reply, "error") is IDictionary<string, object> e) throw Explain(At(e, "code") is int c ? c : 500, p, text);
            return reply;
        }
    }
    /// The model's message, whole, because some need their own fields back.
    public static async Task<IDictionary<string, object>> Ask(object messages, object tools, CancellationToken stop) {
        var p = At_; var m = Model;
        var body = new Map { ["model"] = m, ["messages"] = messages, ["tools"] = tools, ["tool_choice"] = "auto" };
        if (p.Id == "gemini") body["reasoning_effort"] = "low";
        else if (p.Id == "openai") body["reasoning_effort"] = "none";
        else if (p.Id == "openrouter") {
            body["reasoning"] = m.Contains("sonnet") || m.Contains("opus") ? new Map { ["effort"] = "low" } : m.StartsWith("openai/") ? new Map { ["effort"] = "none" } : new Map { ["enabled"] = false };
            body["provider"] = new Map { ["data_collection"] = "deny" };
        }
        for (var round = 0; ; round++) {
            int wait;
            try {
                return At(await Send(p, "/chat/completions", body, stop), "choices", 0, "message") as IDictionary<string, object> ?? throw new Fail(500, T("الذكاء ما رد.", "The AI didn’t answer."));
            } catch (Fail f) when (round < 2 && (f.Status == 0 || f.Status == 429 || f.Status >= 500)) { wait = f.Status == 429 ? 2500 : 500; }
            await Task.Delay(wait, stop);
        }
    }
    /// Words in a recording.
    public static async Task<string> Hear(byte[] wav, CancellationToken stop) {
        var p = Listener;
        var body = new Map { ["model"] = ModelOf(p), ["messages"] = new object[] { new Map { ["role"] = "user", ["content"] = new object[] {
            new Map { ["type"] = "text", ["text"] = "Write down exactly what is said, in its own language" + (Arabic ? " (most likely Iraqi Arabic)" : "") + ". Only the words. If nobody clearly speaks, answer with a single dash." },
            new Map { ["type"] = "input_audio", ["input_audio"] = new Map { ["data"] = Convert.ToBase64String(wav), ["format"] = "wav" } } } } } };
        if (p.Id == "gemini") body["reasoning_effort"] = "low";
        var s = (At(await Send(p, "/chat/completions", body, stop), "choices", 0, "message", "content") as string ?? "").Trim();
        return s == "-" || s == "—" ? "" : s;
    }
    public static async Task<List<string>> Models() =>
        ((At(await Send(At_, "/models", null, CancellationToken.None), "data") as IEnumerable)?.Cast<object>() ?? new object[0]).Select(m => At(m, "id") as string).Where(s => s != null).Select(s => s.Replace("models/", "")).OrderBy(s => s).ToList();
    public static async Task<string> Newest() {
        using (var r = await web.GetAsync("https://api.github.com/repos/ibrata2/ibra-dive/releases/latest")) return r.IsSuccessStatusCode ? At(Read(await r.Content.ReadAsStringAsync()), "tag_name") as string : null;
    }
}
}
