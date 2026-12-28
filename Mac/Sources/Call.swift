import AppKit
import AVFoundation
import SwiftUI

/// One call, from Start until Stop, and what the windows show about it.
@MainActor final class Call: NSObject, ObservableObject, AVSpeechSynthesizerDelegate {
    enum Stage { case listening, hearing, thinking, acting, asking, done, stopped }
    struct Line: Identifiable { let id = UUID(); let mine: Bool; let text: String }
    static let shared = Call()

    @Published private(set) var on = false
    @Published private(set) var stage = Stage.listening
    @Published private(set) var words = ""
    @Published private(set) var lines = [Line]()
    @Published private(set) var question: String?
    @Published var level: Float = 0
    @Published var last = ""
    /// Changes when a choice does, so every page reads it again.
    @Published var tick = 0
    private lazy var agent = Agent(self)
    private var ears: Ears?, answer: Bool?, asked = false, refused = 0, clock: Timer?, rest: Task<Void, Never>?
    private let voice = AVSpeechSynthesizer()
    private lazy var panel = PanelWindow(self)

    var line: String {
        switch stage {
        case .thinking: t("أفكر", "Thinking")
        case .listening: ears == nil ? t("اكتب طلبك", "Type your request") : t("تكلّم", "Listening")
        case .hearing where words.isEmpty: t("أسمعك", "Hearing you")
        default: words.isEmpty ? t("تكلّم", "Listening") : words
        }
    }
    var working: Bool { on && (stage == .thinking || stage == .acting) }

    func toggle() { on ? end() : start() }
    func start(listening: Bool = true) {
        guard !on else { return }
        on = true; last = ""; lines = []; stage = .listening; words = ""; refused = 0; asked = false
        voice.delegate = self
        if listening, Ears.ready {
            let ears = Ears()
            ears.part = { [weak self] in guard let self, !self.agent.busy else { return }; self.show(.hearing, $0) }
            ears.whole = { [weak self] in self?.take($0) }
            ears.level = { [weak self] in self?.level = $0 }
            ears.trouble = { [weak self] in self?.lines.append(Line(mine: false, text: $0)); self?.show(.stopped, $0) }
            self.ears = ears
            ears.start()
        }
        // Two minutes without work end a call, like the original.
        clock = Timer.scheduledTimer(withTimeInterval: 5, repeats: true) { [weak self] _ in
            Task { @MainActor in
                guard let self, self.on, !self.agent.busy, Date().timeIntervalSince(self.agent.idleSince) > 120 else { return }
                self.end(t("سكتت المكالمة لأن ماكو طلب صار دقيقتين.", "The call ended after two minutes without a request."))
            }
        }
        agent.stop()
        panel.show(true)
    }
    func end(_ why: String = "") {
        guard on else { return }
        on = false; last = why; answer = false; question = nil
        clock?.invalidate(); rest?.cancel(); agent.stop(); ears?.stop(); ears = nil; level = 0
        voice.stopSpeaking(at: .immediate)
        panel.show(false)
    }
    func take(_ said: String) {
        let said = said.trimmingCharacters(in: .whitespacesAndNewlines)
        guard on, !said.isEmpty else { return }
        lines.append(Line(mine: true, text: said))
        if question != nil, let yes = Agent.yesNo(said) { answer = yes; return }
        if Agent.stops(said), agent.busy { answer = false; agent.stop(); show(.stopped, t("وقفت", "Stopped")); return }
        if Agent.ends(said) { end(); return }
        if question != nil { answer = false }
        asked = false
        agent.request(said)
    }
    func reply(_ yes: Bool) { if question != nil { answer = yes } }

    // MARK: The agent's side

    func show(_ stage: Stage, _ words: String = "") {
        guard on else { return }
        self.stage = stage; self.words = words
        rest?.cancel()
        guard [.done, .stopped, .hearing].contains(stage) else { return }
        rest = Task { [weak self] in
            try? await Task.sleep(for: .seconds(stage == .hearing ? 4 : 6))
            if !Task.isCancelled, let self, self.on, self.stage == stage { self.stage = .listening; self.words = "" }
        }
    }
    func say(_ text: String) {
        guard on, !text.isEmpty else { return }
        asked = text.hasSuffix("?") || text.hasSuffix("؟")
        lines.append(Line(mine: false, text: text))
        guard Store.on("speak", true) else { return }
        let speech = AVSpeechUtterance(string: text), arabic = text.unicodeScalars.contains { (0x600...0x6FF).contains($0.value) }
        let voices = AVSpeechSynthesisVoice.speechVoices().filter { $0.language.hasPrefix(arabic ? "ar" : "en") }
        speech.voice = voices.max { $0.quality.rawValue < $1.quality.rawValue } ?? AVSpeechSynthesisVoice(language: arabic ? "ar-001" : "en-US")
        guard speech.voice != nil else { return }
        ears?.pause(true)
        voice.stopSpeaking(at: .immediate)
        voice.speak(speech)
    }
    nonisolated func speechSynthesizer(_ s: AVSpeechSynthesizer, didFinish u: AVSpeechUtterance) { Task { @MainActor in self.ears?.pause(false) } }
    /// Silence is a no. Nothing here ever answers yes for the owner.
    func allow(_ text: String) async -> Bool {
        answer = nil; question = text
        show(.asking, text); say(text)
        defer { question = nil; answer = nil }
        let end = Date().addingTimeInterval(90)
        while answer == nil, Date() < end, on, !Task.isCancelled { try? await Task.sleep(for: .milliseconds(50)) }
        return answer == true && on && !Task.isCancelled
    }
    /// Hanging up right after a question would cut the owner off.
    func mayHangUp() -> Bool { guard asked, refused < 2 else { return true }; refused += 1; return false }
}
