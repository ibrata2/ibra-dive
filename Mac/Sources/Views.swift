import SwiftUI

/// Black, chrome and one red, after the icon.
enum Tint {
    static let ground = Color(red: 0.043, green: 0.043, blue: 0.051), surface = Color(red: 0.09, green: 0.09, blue: 0.106), soft = Color(red: 0.137, green: 0.137, blue: 0.161)
    static let ink = Color(red: 0.957, green: 0.957, blue: 0.965), detail = Color(red: 0.64, green: 0.64, blue: 0.68), red = Color(red: 0.89, green: 0.08, blue: 0.08), good = Color(red: 0.24, green: 0.81, blue: 0.56)
}

/// The app's own sign: a chrome D and three red bars. During a call the bars are the owner's voice.
struct Mark: View {
    var whole = true, level: Float = 0, live = false, working = false
    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: !live)) { clock in
            Canvas { g, size in
                let s = min(size.width, size.height), ox = (size.width - s) / 2, oy = (size.height - s) / 2, time = clock.date.timeIntervalSinceReferenceDate
                let mid: [Double] = whole ? [0.2, 0.293, 0.386] : [0.24, 0.5, 0.76], base: [Double] = whole ? [0.28, 0.5, 0.28] : [0.36, 0.74, 0.36], wide = s * (whole ? 0.074 : 0.17)
                func bar(_ i: Int) -> CGRect {
                    var h = base[i]
                    if live { h = working ? h * (0.75 + 0.3 * sin(time * 7 + Double(i) * 1.6)) : h * (0.62 + 0.06 * sin(time * 2 + Double(i))) + Double(level) * (i == 1 ? 0.34 : 0.42) }
                    h = min(h, whole ? 0.8 : 0.98) * s
                    return CGRect(x: ox + s * mid[i] - wide / 2, y: oy + s / 2 - h / 2, width: wide, height: h)
                }
                if whole {
                    var d = Path()
                    d.move(to: CGPoint(x: ox + s * 0.18, y: oy + s * 0.211)); d.addLine(to: CGPoint(x: ox + s * 0.5, y: oy + s * 0.211))
                    d.addArc(center: CGPoint(x: ox + s * 0.5, y: oy + s * 0.5), radius: s * 0.289, startAngle: .degrees(-90), endAngle: .degrees(90), clockwise: false)
                    d.addLine(to: CGPoint(x: ox + s * 0.18, y: oy + s * 0.789))
                    let steel: [Color] = [0.55, 0.97, 0.43, 0.92, 0.34].map { Color(white: $0) }
                    g.stroke(d, with: .linearGradient(Gradient(colors: steel), startPoint: CGPoint(x: ox, y: oy + s * 0.2), endPoint: CGPoint(x: ox + s * 0.8, y: oy + s * 0.8)), lineWidth: s * 0.142)
                    let b = bar(1).insetBy(dx: -s * 0.022, dy: -s * 0.022)
                    g.fill(Path(roundedRect: b, cornerRadius: b.width / 2), with: .color(Tint.ground))
                }
                for i in 0..<3 {
                    let b = bar(i)
                    g.fill(Path(roundedRect: b, cornerRadius: wide / 2), with: .linearGradient(Gradient(colors: [Color(red: 1, green: 0.29, blue: 0.26), Color(red: 0.93, green: 0.07, blue: 0.07), Color(red: 0.69, green: 0.03, blue: 0.03)]),
                        startPoint: CGPoint(x: b.minX, y: 0), endPoint: CGPoint(x: b.maxX, y: 0)))
                }
            }
        }
        .accessibilityHidden(true)
    }
}

struct Pill: ButtonStyle {
    var main = true
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.font(.system(size: 15, weight: .semibold)).foregroundStyle(Tint.ink).padding(.horizontal, 20).frame(maxWidth: .infinity, minHeight: 44)
            .background(main ? Tint.red : Tint.soft, in: Capsule()).contentShape(Capsule()).opacity(configuration.isPressed ? 0.75 : 1)
    }
}
private struct Sheet<Content: View>: View {
    var title: String?
    @ViewBuilder let content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let title { Text(title).font(.system(size: 13, weight: .semibold)).foregroundStyle(Tint.detail).padding(.horizontal, 4) }
            VStack(alignment: .leading, spacing: 0) { content }.frame(maxWidth: .infinity, alignment: .leading).background(Tint.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
    }
}
private struct Row: View {
    let title: String
    var note: String?, value: String?, go: (() -> Void)?
    var body: some View {
        let label = HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                Text(title).font(.system(size: 14)).foregroundStyle(Tint.ink)
                if let note { Text(note).font(.system(size: 12)).foregroundStyle(Tint.detail).fixedSize(horizontal: false, vertical: true) }
            }
            Spacer(minLength: 0)
            if let value { Text(value).font(.system(size: 13)).foregroundStyle(Tint.detail) }
        }.padding(.horizontal, 16).padding(.vertical, 11).contentShape(Rectangle())
        if let go { Button(action: go) { label }.buttonStyle(.plain) } else { label }
    }
}

enum Page: String { case home, setup, settings, ai, help, about }

struct MainView: View {
    @ObservedObject var call = Call.shared
    @State private var page: Page = Store.on("setup", false) ? .home : .setup
    @State private var draft = ""
    @State private var key = ""
    @State private var note = ""
    @State private var testing = false
    @State private var update = ""
    @State private var others = [String]()
    @State private var beat = 0
    private let pulse = Timer.publish(every: 1.5, on: .main, in: .common).autoconnect()
    private var ready: Bool { Hands.trusted && Hands.sees && Ears.ready && Brain.ready }

    var body: some View {
        let _ = (beat, call.tick)
        VStack(spacing: 0) {
            if page != .home, page != .setup {
                HStack {
                    Button { page = page == .ai && !Store.on("setup", false) ? .setup : page == .settings ? .home : .settings } label: {
                        Image(systemName: "chevron.backward").font(.system(size: 15, weight: .semibold)).frame(width: 32, height: 32).contentShape(Rectangle())
                    }.buttonStyle(.plain).accessibilityLabel(t("رجوع", "Back"))
                    Spacer()
                }.padding(.horizontal, 16)
            }
            switch page {
            case .home: home
            case .setup: scroll { setup }
            case .settings: scroll { settings }
            case .ai: scroll { ai }
            case .help: scroll { help }
            case .about: scroll { about }
            }
        }
        .padding(.top, 8).frame(minWidth: 460, minHeight: 640).background(Tint.ground).foregroundStyle(Tint.ink)
        .environment(\.layoutDirection, Store.arabic ? .rightToLeft : .leftToRight).preferredColorScheme(.dark)
        // Permissions are given in System Settings, and nothing tells the app.
        .onReceive(pulse) { _ in if page == .setup || page == .settings { beat += 1 } }
        .onOpenURL { url in Task { note = await Brain.finishLogin(url) ? t("تم ربط OpenRouter", "OpenRouter is connected") : t("ما كمل تسجيل الدخول. جرّب مرة ثانية.", "The sign-in didn’t finish. Try again."); call.tick += 1 } }
        .onAppear { if let shown = ProcessInfo.processInfo.environment["DIVE_PAGE"].flatMap(Page.init) { page = shown } }
    }
    private func scroll<V: View>(@ViewBuilder _ content: () -> V) -> some View {
        ScrollView { VStack(alignment: .leading, spacing: 18, content: content).frame(maxWidth: 560).frame(maxWidth: .infinity).padding(.horizontal, 24).padding(.bottom, 28).padding(.top, 6) }
    }
    private func title(_ words: String, _ more: String? = nil) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(words).font(.system(size: 26, weight: .bold))
            if let more { Text(more).font(.system(size: 14)).foregroundStyle(Tint.detail).fixedSize(horizontal: false, vertical: true) }
        }
    }
    private func open(_ address: String) { if let url = URL(string: address) { NSWorkspace.shared.open(url) } }

    private var home: some View {
        VStack(spacing: 14) {
            Spacer(minLength: 0)
            Mark(level: call.level, live: call.on, working: call.working).frame(width: 190, height: 190).onTapGesture(perform: toggle)
            Text(call.on ? call.line : call.last.isEmpty ? t("كول شتريد، وهو يسويه", "Say what you need") : call.last).font(.system(size: 20, weight: .semibold)).multilineTextAlignment(.center).lineLimit(4)
            Spacer(minLength: 0)
            if let question = call.question {
                VStack(alignment: .leading, spacing: 12) {
                    Text(question).font(.system(size: 16, weight: .semibold))
                    HStack(spacing: 10) { Button(t("سماح", "Allow")) { call.reply(true) }.buttonStyle(Pill()); Button(t("عدم السماح", "Don’t Allow")) { call.reply(false) }.buttonStyle(Pill(main: false)) }
                }.padding(16).background(Tint.surface, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            } else if call.on {
                ScrollViewReader { reader in
                    ScrollView {
                        VStack(alignment: .leading, spacing: 6) {
                            if call.lines.isEmpty { Text(t("اطلع لأي تطبيق وتكلّم. يبقى يسمعك ويشتغل لحد ما توقفه.", "Go to any app and talk. It keeps listening until you stop it.")) }
                            ForEach(call.lines) { Text(($0.mine ? t("أنت: ", "You: ") : "Dive: ") + $0.text).foregroundStyle($0.mine ? Tint.ink : Tint.detail).textSelection(.enabled).id($0.id) }
                        }.font(.system(size: 14)).foregroundStyle(Tint.detail).frame(maxWidth: .infinity, alignment: .leading)
                    }.frame(height: 130).onChange(of: call.lines.count) { reader.scrollTo(call.lines.last?.id) }
                }
            } else {
                Sheet(title: t("جرّب تكول", "Try saying")) {
                    ForEach([t("افتح سفاري ودورلي على سعر الدولار اليوم", "Open Safari and find today’s dollar rate"), t("اكتبلي ملاحظة بيها مواعيد باچر", "Write a note with tomorrow’s appointments"), t("رتب الملفات بالتنزيلات حسب التاريخ", "Sort my Downloads by date")], id: \.self) { words in
                        Row(title: "“\(words)”", go: { toggle(); if call.on { call.take(words) } })
                    }
                }
            }
            if call.on {
                TextField(t("أو اكتب طلبك هنا", "Or type your request"), text: $draft).textFieldStyle(.plain).font(.system(size: 15)).padding(.horizontal, 18).frame(height: 44).background(Tint.surface, in: Capsule())
                    .onSubmit { call.take(draft); draft = "" }
            }
            Button(call.on ? t("إيقاف", "Stop") : t("ابدأ", "Start"), action: toggle).buttonStyle(Pill(main: !call.on))
            if !call.on {
                HStack(spacing: 28) { Button(t("شلون يشتغل", "How it works")) { page = .help }; Button(t("الإعدادات", "Settings")) { page = .settings } }.buttonStyle(.plain).font(.system(size: 14, weight: .medium)).foregroundStyle(Tint.detail)
            }
        }.padding(.horizontal, 24).padding(.bottom, 20)
    }
    private func toggle() {
        if !call.on, !(Hands.trusted) { page = .setup; return }
        call.toggle()
    }

    private func step(_ n: Int, _ done: Bool, _ name: String, _ words: String, _ button: String, _ go: @escaping () -> Void) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text((done ? "✓  " : "\(n)  ") + name).font(.system(size: 16, weight: .semibold)).foregroundStyle(done ? Tint.good : Tint.ink)
            if !done { Text(words).font(.system(size: 13)).foregroundStyle(Tint.detail).fixedSize(horizontal: false, vertical: true); Button(button, action: go).buttonStyle(Pill()).padding(.top, 4) }
        }.padding(16).frame(maxWidth: .infinity, alignment: .leading).background(Tint.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
    @ViewBuilder private var setup: some View {
        Mark().frame(width: 76, height: 76)
        title(t("ماكك يمشي بصوتك", "Your Mac, by voice"), t("كول شتريد، وIbra Dive يفتح البرامج ويضغط ويكتب بدالك. أربع خطوات مرة وحدة.", "Say what you need. Ibra Dive opens apps, clicks and types for you. Four steps, once."))
        VStack(spacing: 12) {
            step(1, Hands.trusted, t("التحكم", "Control"), t("من إمكانية الوصول شغّل Ibra Dive، حتى يحرك الماوس ويكتب.", "Turn on Ibra Dive under Accessibility, so it can move the pointer and type."), t("السماح بالتحكم", "Allow control"), Hands.askTrust)
            step(2, Hands.sees, t("رؤية الشاشة", "Seeing the screen"), t("شغّل Ibra Dive بتسجيل الشاشة والصوت، وبعدها سد التطبيق وافتحه.", "Turn on Ibra Dive under Screen & System Audio Recording, then reopen the app."), t("السماح بالشاشة", "Allow the screen")) {
                if !CGRequestScreenCaptureAccess() { open("x-apple.systempreferences:com.apple.preference.security?Privacy_ScreenCapture") }
            }
            step(3, Ears.ready, t("المايك والإملاء", "Microphone and speech"), t("حتى يسمعك وأنت بأي برنامج.", "So it hears you in any app."), t("السماح بالمايك", "Allow the microphone")) {
                Task { if await !Ears.allowed() { open("x-apple.systempreferences:com.apple.preference.security?Privacy_Microphone") }; beat += 1 }
            }
            step(4, Brain.ready, t("الذكاء", "The AI"), t("هو اللي يفهم طلبك ويقرا الشاشة. Gemini من كوكل بيه مفتاح مجاني.", "It understands you and reads the screen. Google Gemini has a free key."), t("ربط الذكاء", "Connect an AI")) { page = .ai }
        }
        Button(ready ? t("تم", "Done") : t("كمّل بعدين", "Finish later")) { Store.box.set(true, forKey: "setup"); page = .home }.buttonStyle(Pill(main: ready))
    }
    @ViewBuilder private var settings: some View {
        title(t("الإعدادات", "Settings"))
        if !ready { Sheet(title: t("باقي عليك", "To do")) { Row(title: t("كمّل الإعداد", "Finish setup"), value: "›", go: { page = .setup }) } }
        Sheet {
            Row(title: t("الذكاء", "Your AI"), value: Brain.provider.id == "custom" ? t("خاص", "Custom") : Brain.provider.name, go: { page = .ai })
            Row(title: t("اللغة", "Language"), value: t("العربية", "English"), go: { Store.box.set(Store.arabic ? "en" : "ar", forKey: "lang"); call.tick += 1 })
            Toggle(isOn: Binding(get: { Store.on("speak", true) }, set: { Store.box.set($0, forKey: "speak"); call.tick += 1 })) { Text(t("يرد بالصوت", "Speak replies")).font(.system(size: 14)).frame(maxWidth: .infinity, alignment: .leading) }
                .toggleStyle(.switch).tint(Tint.red).padding(.horizontal, 16).padding(.vertical, 10)
        }
        Sheet { Row(title: t("البداية من أي برنامج", "Start from any app"), note: t("اضغط Control + Option + D، أو من أيقونة الشريط فوك.", "Press Control + Option + D, or use the icon in the menu bar.")) }
        Sheet {
            Row(title: t("شلون يشتغل", "How it works"), value: "›", go: { page = .help })
            Row(title: t("البحث عن تحديث", "Check for an update"), note: update.isEmpty ? nil : update, value: version, go: check)
            Row(title: t("حول", "About"), value: "›", go: { page = .about })
        }
    }
    private func text(_ key: String, _ usual: String = "") -> Binding<String> { Binding(get: { Store.get(key, usual) }, set: { Store.box.set($0, forKey: key); call.tick += 1 }) }
    private func box(_ hint: String, _ value: Binding<String>, secret: Bool = false) -> some View {
        Group { if secret { SecureField(hint, text: value) } else { TextField(hint, text: value) } }.textFieldStyle(.plain).font(.system(size: 14)).padding(.horizontal, 14).frame(height: 40).background(Tint.soft, in: RoundedRectangle(cornerRadius: 11, style: .continuous))
    }
    @ViewBuilder private var ai: some View {
        let at = Brain.provider
        title(t("الذكاء", "Your AI"), t("صورة الشاشة وطلبك يروحون للخدمة اللي تختارها، بس وقت المكالمة.", "Your screen and requests go to the service you choose, only during a call."))
        Sheet {
            ForEach(Provider.all) { p in
                Row(title: p.id == "custom" ? t("خاص", "Custom") : p.name,
                    note: ["gemini": t("مفتاح مجاني من كوكل. الأفضل للبداية.", "A free key from Google. Best to begin with."), "openrouter": t("أدق الموديلات، تدفع على كد الاستعمال.", "The most accurate models. Pay as you go."), "openai": t("مفتاحك من OpenAI.", "Your own OpenAI key.")][p.id] ?? t("أي خدمة متوافقة مع OpenAI، أو موديل على ماكك.", "Any OpenAI-compatible service, or a model on your Mac."),
                    value: p.id == at.id ? "●" : "○", go: { Store.box.set(p.id, forKey: "brain"); key = ""; note = ""; others = []; call.tick += 1 })
            }
        }
        VStack(alignment: .leading, spacing: 10) {
            if at.id == "openrouter" { Button(t("الدخول بحساب OpenRouter", "Sign in with OpenRouter")) { NSWorkspace.shared.open(Brain.loginPage()) }.buttonStyle(Pill(main: !Brain.ready)) }
            if at.id == "custom" { box(t("العنوان، مثل http://localhost:11434/v1", "Address, such as http://localhost:11434/v1"), text("custom.base")); box(t("اسم الموديل", "Model name"), text("model.custom")) }
            box(Store.secret(at.id).isEmpty ? t("الصق المفتاح هنا", "Paste the key here") : t("المفتاح محفوظ. الصق غيره للتبديل.", "The key is saved. Paste another to replace it."), $key, secret: true)
            Button(testing ? t("أجرّب…", "Testing…") : t("حفظ وتجربة", "Save and test"), action: test).buttonStyle(Pill()).disabled(testing)
            if !note.isEmpty { Text(note).font(.system(size: 13)).foregroundStyle(Tint.ink) }
            if !at.page.isEmpty { Button(at.id == "gemini" ? t("جيب المفتاح المجاني من كوكل", "Get the free key from Google") : t("افتح صفحة المفاتيح", "Open the page for keys")) { open(at.page) }.buttonStyle(.link) }
            if at.id == "gemini" { Text(t("بالخطة المجانية كوكل ممكن تستخدم اللي ترسله لتحسين خدماتها، وعدد الطلبات باليوم محدود.", "On the free plan Google may use what you send to improve its services, and requests per day are limited.")).font(.system(size: 12)).foregroundStyle(Tint.detail) }
        }.padding(16).background(Tint.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        if at.id != "custom" {
            Sheet(title: t("الموديل", "Model")) {
                ForEach(at.models + (at.models.contains(Brain.model) ? [] : [Brain.model]) + others.filter { !at.models.contains($0) && $0 != Brain.model }, id: \.self) { m in Row(title: m, value: m == Brain.model ? "●" : "○", go: { Store.box.set(m, forKey: "model." + at.id); call.tick += 1 }) }
                if others.isEmpty { Row(title: t("موديلات ثانية", "Other models"), value: "›", go: { Task { do { others = try await Brain.models() } catch { note = error.localizedDescription } } }) }
            }
        }
        if !Store.secret(at.id).isEmpty { Sheet { Row(title: t("مسح المفتاح من الماك", "Remove the key from this Mac"), go: { Store.keep(at.id, ""); call.tick += 1 }) } }
    }
    private func test() {
        if !key.isEmpty { Store.keep(Brain.provider.id, key.trimmingCharacters(in: .whitespacesAndNewlines)); key = "" }
        guard Brain.ready else { note = t("الصق المفتاح أول.", "Paste the key first."); return }
        testing = true; note = ""
        Task {
            do {
                _ = try await Brain.ask([["role": "user", "content": "Call reply with the word OK."]], tools: [["type": "function", "function": ["name": "reply", "description": "Answer.", "parameters": ["type": "object", "properties": ["text": ["type": "string"]]] as [String: Any]] as [String: Any]]])
                note = t("يشتغل. كلشي جاهز.", "It works. All set.")
            } catch { note = error.localizedDescription }
            testing = false; call.tick += 1
        }
    }
    @ViewBuilder private var help: some View {
        title(t("شلون يشتغل", "How it works"))
        Sheet {
            Row(title: t("ابدأ", "Start"), note: t("اضغط ابدأ واطلع لأي برنامج. الشريط الأسود فوك يكلك هو شديسوي.", "Click Start and go to any app. The dark bar on top says what it’s doing."))
            Row(title: t("تكلّم", "Talk"), note: t("كول الطلب مرة وحدة كامل. طلب جديد يلغي القديم.", "Say the whole request. A new one replaces the old one."))
            Row(title: t("وقفه", "Stop"), note: t("كول «وقف» يترك الطلب، أو «مع السلامة» تنتهي المكالمة. تنتهي وحدها بعد دقيقتين سكوت.", "Say “stop” to drop a request, or “goodbye” to end the call. It ends by itself after two quiet minutes."))
        }
        Sheet(title: t("أشياء لازم تعرفها", "Good to know")) {
            Row(title: t("يسألك قبل الدفع", "It asks before paying"), note: t("وقبل الحذف أو الإرسال إذا ما طلبته. هاي تعليمات للذكاء، فخلي عينك على الشاشة.", "And before deleting or sending something you didn’t ask for. These are instructions to an AI, so keep an eye on it."))
            Row(title: t("كلمات السر", "Passwords"), note: t("ما يكتبها ولا يقراها. اكتبها أنت.", "It never types or reads them. You do."))
            Row(title: t("شنو ينرسل", "What is sent"), note: t("صورة الشاشة وأسماء الأزرار وطلبك، للخدمة اللي اخترتها. صوتك تحوله Apple لكتابة، وإذا ماكك ما يدعمها على الجهاز يروح لسيرفراتها.", "The screen, the names of its controls and your request, to the service you chose. Apple turns your voice into text, on its servers if this Mac can’t do it itself."))
        }
    }
    private var version: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "" }
    @ViewBuilder private var about: some View {
        Mark().frame(width: 92, height: 92)
        title("Ibra Dive", t("برمجة وتطوير ابراهيم الخزرجي", "Developed by Ibrahim Alkhazraji") + "\n" + t("الإصدار ", "Version ") + version)
        Sheet {
            Row(title: t("موقع تطبيقاتي", "My apps"), note: "ibraprogram.netlify.app", value: "›", go: { open("https://ibraprogram.netlify.app/") })
            Row(title: "Telegram", note: "t.me/ibraprogram", value: "›", go: { open("https://t.me/ibraprogram") })
            Row(title: "TikTok", note: "@ibraprogram", value: "›", go: { open("https://www.tiktok.com/@ibraprogram") })
        }
        Sheet(title: t("المصدر المفتوح", "Open source")) {
            Row(title: "Mobile Dive", note: t("هذا التطبيق مبني على فكرة وتعليمات Mobile Dive للآيفون، من PallavAg. رخصة Apache 2.0. مستقل عن Google وOpenAI وApple.", "Based on the design and instructions of Mobile Dive for iPhone by PallavAg, Apache 2.0. Not affiliated with Google, OpenAI or Apple."), value: "›", go: { open("https://github.com/PallavAg/mobile-dive") })
        }
    }
    private func check() {
        update = t("أفحص…", "Checking…")
        Task {
            guard let (data, response) = try? await URLSession.shared.data(from: URL(string: "https://api.github.com/repos/ibrata2/ibra-dive/releases/latest")!) else { update = t("ما كدرت أفحص. شوف الإنترنت.", "Couldn’t check. Look at your internet."); return }
            guard (response as? HTTPURLResponse)?.statusCode == 200, let tag = ((try? JSONSerialization.jsonObject(with: data)) as? [String: Any])?["tag_name"] as? String else { update = t("آخر الإصدارات بموقع تطبيقاتي", "See my apps site for the latest version"); return }
            update = tag.replacingOccurrences(of: "v", with: "").compare(version, options: .numeric) == .orderedDescending ? t("أكو إصدار جديد. حمّله من موقع تطبيقاتي.", "There’s a new version on my apps site.") : t("نسختك هي الأحدث", "You have the latest version")
        }
    }
}

/// The bar over other apps: the state of the call, or a question.
struct PanelView: View {
    @ObservedObject var call: Call
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 11) {
                Mark(whole: false, level: call.level, live: true, working: call.working).frame(width: 24, height: 24)
                Text(call.question ?? call.line).font(.system(size: 14, weight: call.question == nil ? .regular : .semibold)).lineLimit(call.question == nil ? 2 : 5).frame(maxWidth: 380, alignment: .leading).fixedSize(horizontal: false, vertical: true)
                Button { call.end() } label: { Image(systemName: "xmark").font(.system(size: 11, weight: .bold)).frame(width: 28, height: 28).background(Tint.red, in: Circle()) }.buttonStyle(.plain).accessibilityLabel(t("إيقاف", "Stop"))
            }
            if call.question != nil { HStack(spacing: 10) { Button(t("سماح", "Allow")) { call.reply(true) }.buttonStyle(Pill()); Button(t("عدم السماح", "Don’t Allow")) { call.reply(false) }.buttonStyle(Pill(main: false)) } }
        }
        .padding(.leading, 14).padding(.trailing, 8).padding(.vertical, 8).foregroundStyle(Tint.ink)
        .background(Tint.ground.opacity(0.95), in: RoundedRectangle(cornerRadius: 23, style: .continuous)).overlay(RoundedRectangle(cornerRadius: 23, style: .continuous).stroke(.white.opacity(0.12)))
        .fixedSize().frame(width: 520, height: 210, alignment: .top)
        .environment(\.layoutDirection, Store.arabic ? .rightToLeft : .leftToRight).preferredColorScheme(.dark)
    }
}
@MainActor final class PanelWindow {
    private let window: NSPanel
    init(_ call: Call) {
        window = NSPanel(contentRect: NSRect(x: 0, y: 0, width: 520, height: 210), styleMask: [.borderless, .nonactivatingPanel], backing: .buffered, defer: true)
        window.level = .statusBar; window.isOpaque = false; window.backgroundColor = .clear; window.hasShadow = false; window.hidesOnDeactivate = false
        window.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary, .stationary]
        window.contentView = NSHostingView(rootView: PanelView(call: call))
    }
    func show(_ on: Bool) {
        guard on, let screen = NSScreen.main else { window.orderOut(nil); return }
        window.setFrameOrigin(NSPoint(x: screen.frame.midX - 260, y: screen.visibleFrame.maxY - 216))
        window.orderFrontRegardless()
    }
}
