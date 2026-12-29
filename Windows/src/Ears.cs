using System;
using System.Collections.Generic;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using static IbraDive.Store;

namespace IbraDive {
/// Listens for a whole call, cuts what it hears into sentences and has them written down.
sealed class Ears {
    const int Rate = 16000, Piece = 800;
    public Action<string> Part, Whole; public Action<float> Level; public Action<string, bool> Trouble;
    readonly CancellationTokenSource stop = new CancellationTokenSource();
    volatile bool quiet;
    public static bool Microphone => Native.waveInGetNumDevs() > 0;

    public void Start() => new Thread(Record) { IsBackground = true, Name = "ears" }.Start();
    public void Stop() => stop.Cancel();
    /// Its own voice shouldn't count as the owner's.
    public void Pause(bool on) => quiet = on;

    void Record() {
        var f = new Native.WAVEFORMATEX { wFormatTag = 1, nChannels = 1, nSamplesPerSec = Rate, nAvgBytesPerSec = Rate * 2, nBlockAlign = 2, wBitsPerSample = 16 };
        using (var ready = new AutoResetEvent(false)) {
            if (Native.waveInOpen(out var mic, 0xFFFFFFFF, ref f, ready.SafeWaitHandle.DangerousGetHandle(), IntPtr.Zero, 0x50000) != 0) { Trouble(T("ما كدرت أفتح المايك. افحصه من إعدادات الويندوز.", "Couldn’t open the microphone. Check it in Windows Settings."), true); return; }
            int size = Marshal.SizeOf(typeof(Native.WAVEHDR)), flags = (int)Marshal.OffsetOf(typeof(Native.WAVEHDR), "dwFlags");
            var headers = new IntPtr[6];
            for (var i = 0; i < headers.Length; i++) {
                headers[i] = Marshal.AllocHGlobal(size + Piece * 2);
                Marshal.StructureToPtr(new Native.WAVEHDR { lpData = headers[i] + size, dwBufferLength = Piece * 2 }, headers[i], false);
                Native.waveInPrepareHeader(mic, headers[i], size); Native.waveInAddBuffer(mic, headers[i], size);
            }
            Native.waveInStart(mic);
            try {
                var next = 0; var silent = 0; var waited = 0; var b = new short[Piece];
                while (!stop.IsCancellationRequested) {
                    if (!ready.WaitOne(400)) { if (++waited == 15) { Trouble(T("المايك انفصل.", "The microphone was disconnected."), true); return; } continue; }
                    waited = 0;
                    while ((Marshal.ReadInt32(headers[next], flags) & 1) != 0) {
                        Marshal.Copy(headers[next] + size, b, 0, Piece);
                        // Windows gives pure silence, not an error, when its privacy settings block the microphone.
                        if (silent >= 0) { if (Array.TrueForAll(b, s => s == 0)) { if (++silent == 80) { Trouble(T("المايك مسدود. افتح إعدادات الويندوز › الخصوصية › الميكروفون، وشغّل السماح لتطبيقات سطح المكتب.", "The microphone is blocked. In Windows Settings, open Privacy › Microphone and allow desktop apps."), false); silent = -1; } } else silent = -1; }
                        Hear(b);
                        Native.waveInAddBuffer(mic, headers[next], size);
                        next = (next + 1) % headers.Length;
                    }
                }
            } finally {
                Native.waveInReset(mic);
                foreach (var h in headers) { Native.waveInUnprepareHeader(mic, h, size); Marshal.FreeHGlobal(h); }
                Native.waveInClose(mic);
            }
        }
    }

    double floor = 300; int loud, still; bool talking;
    readonly Queue<short[]> before = new Queue<short[]>(); readonly List<short> said = new List<short>();
    /// One twentieth of a second.
    public void Hear(short[] b) {
        if (quiet) { talking = false; said.Clear(); before.Clear(); loud = 0; return; }
        double sum = 0; foreach (var s in b) sum += s * (double)s;
        var power = Math.Sqrt(sum / b.Length); var voice = power > Math.Max(420, floor * 2.6);
        if (!voice) floor = floor * .96 + power * .04;
        Level((float)Math.Min(1, power / 6000));
        if (!talking) {
            before.Enqueue((short[])b.Clone()); if (before.Count > 8) before.Dequeue();
            loud = voice ? loud + 1 : 0;
            if (loud < 3) return;
            talking = true; still = 0;
            foreach (var p in before) said.AddRange(p);
            before.Clear(); Part("…"); return;
        }
        said.AddRange(b); still = voice ? 0 : still + 1;
        if (still < 17 && said.Count < Rate * 20) return;
        talking = false; loud = 0;
        var wav = Wav(said); said.Clear();
        if (wav.Length > Rate / 2) Understand(wav);
    }
    async void Understand(byte[] wav) {
        try { var w = await Brain.Hear(wav, stop.Token).ConfigureAwait(false); if (!stop.IsCancellationRequested && !quiet && w != "") Whole(w); }
        catch (Fail f) { if (!stop.IsCancellationRequested) Trouble(f.Message, f.Status == 401 || f.Status == 403); }
        catch (OperationCanceledException) { }
    }
    static byte[] Wav(List<short> pcm) {
        var o = new MemoryStream();
        using (var w = new BinaryWriter(o)) {
            w.Write(Encoding.ASCII.GetBytes("RIFF")); w.Write(36 + pcm.Count * 2); w.Write(Encoding.ASCII.GetBytes("WAVEfmt ")); w.Write(16); w.Write((short)1); w.Write((short)1); w.Write(Rate); w.Write(Rate * 2);
            w.Write((short)2); w.Write((short)16); w.Write(Encoding.ASCII.GetBytes("data")); w.Write(pcm.Count * 2);
            foreach (var s in pcm) w.Write(s);
        }
        return o.ToArray();
    }
}

/// Speaks with a voice that Windows has, new or old.
static class Mouth {
    static int turn;
    static readonly string[] shelves = { @"HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Speech_OneCore\Voices", @"HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Speech\Voices" };
    static dynamic Pick(bool arabic) {
        foreach (var shelf in shelves) try {
            dynamic c = Activator.CreateInstance(Type.GetTypeFromProgID("SAPI.SpObjectTokenCategory"));
            c.SetId(shelf, false);
            foreach (dynamic token in c.EnumerateTokens("", "")) {
                string l = token.GetAttribute("Language");
                foreach (var one in l.Split(';')) if ((Convert.ToInt32(one, 16) & 0x3FF) == (arabic ? 1 : 9)) return token;
            }
        } catch (Exception) { }
        return null;
    }
    public static bool Has(bool arabic) { try { return Pick(arabic) != null; } catch (Exception) { return false; } }
    public static void Hush() => Interlocked.Increment(ref turn);
    public static void Say(string text, Action begins, Action ends) {
        var mine = Interlocked.Increment(ref turn);
        new Thread(() => {
            var began = false;
            try {
                var token = Pick(System.Text.RegularExpressions.Regex.IsMatch(text, "[\u0600-\u06FF]"));
                if (token == null) return;
                dynamic v = Activator.CreateInstance(Type.GetTypeFromProgID("SAPI.SpVoice"));
                v.Voice = token; begins(); began = true;
                v.Speak(text, 1 | 16);
                while (!(bool)v.WaitUntilDone(60)) if (mine != turn) { v.Speak("", 1 | 2); break; }
            } catch (Exception) { /* No voice or no speaker: the words are on screen. */ }
            finally { if (began && mine == turn) ends(); }
        }) { IsBackground = true }.Start();
    }
}
}
