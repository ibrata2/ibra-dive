using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Web.Script.Serialization;

namespace IbraDive {
/// The owner's choices. Keys are encrypted for this Windows account only.
static class Store {
    static readonly string file = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "Ibra Dive", "settings.json");
    static readonly object gate = new object();
    static Dictionary<string, string> all;
    static Dictionary<string, string> All {
        get {
            if (all != null) return all;
            try { all = new JavaScriptSerializer().Deserialize<Dictionary<string, string>>(File.ReadAllText(file)); } catch (Exception) { }
            return all ??= new Dictionary<string, string>();
        }
    }
    public static string Get(string key, string usual = "") { lock (gate) return All.TryGetValue(key, out var v) ? v : usual; }
    public static void Put(string key, string value) {
        lock (gate) {
            if (value == null) All.Remove(key); else All[key] = value;
            try {
                Directory.CreateDirectory(Path.GetDirectoryName(file));
                File.WriteAllText(file + ".new", new JavaScriptSerializer().Serialize(All));
                if (File.Exists(file)) File.Replace(file + ".new", file, null); else File.Move(file + ".new", file);
            } catch (IOException) { } catch (UnauthorizedAccessException) { }
        }
    }
    public static bool On(string key, bool usual) => Get(key, usual ? "1" : "0") == "1";
    public static void Put(string key, bool on) => Put(key, on ? "1" : "0");
    public static string Secret(string name) {
        var kept = Get("key." + name);
        if (kept == "") return "";
        try { return Encoding.UTF8.GetString(ProtectedData.Unprotect(Convert.FromBase64String(kept), null, DataProtectionScope.CurrentUser)); } catch (Exception) { return ""; }
    }
    /// A pasted key can bring quotes, spaces or hidden direction marks with it.
    public static string Clean(string key) => System.Text.RegularExpressions.Regex.Replace(key, "[^!#-&(-~]|[`,;]", "");
    public static void Keep(string name, string value) =>
        Put("key." + name, string.IsNullOrEmpty(value) ? null : Convert.ToBase64String(ProtectedData.Protect(Encoding.UTF8.GetBytes(value), null, DataProtectionScope.CurrentUser)));
    static bool? usual;
    /// Many owners keep Windows in English, so an Arabic keyboard or region counts too.
    static bool Usual() {
        if (CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "ar" || CultureInfo.CurrentCulture.TwoLetterISOLanguageName == "ar") return true;
        foreach (System.Windows.Forms.InputLanguage i in System.Windows.Forms.InputLanguage.InstalledInputLanguages) if (i.Culture.TwoLetterISOLanguageName == "ar") return true;
        try { return Array.IndexOf(new[] { "IQ", "SA", "AE", "KW", "QA", "BH", "OM", "YE", "JO", "SY", "LB", "PS", "EG", "SD", "LY", "TN", "DZ", "MA" }, Microsoft.Win32.Registry.GetValue(@"HKEY_CURRENT_USER\Control Panel\International\Geo", "Name", "") as string) >= 0; } catch (Exception) { return false; }
    }
    public static bool Arabic { get { var l = Get("lang"); return l == "" ? (bool)(usual ??= Usual()) : l == "ar"; } }
    /// Every text on screen, in the owner's language.
    public static string T(string ar, string en) => Arabic ? ar : en;
}
}
