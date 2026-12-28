import AVFoundation
import Speech

/// Listens for a whole call with the Mac's own recognition.
@MainActor final class Ears {
    var part: (String) -> Void = { _ in }, whole: (String) -> Void = { _ in }, level: (Float) -> Void = { _ in }, trouble: (String) -> Void = { _ in }
    private var engine = AVAudioEngine(), request: SFSpeechAudioBufferRecognitionRequest?, task: SFSpeechRecognitionTask?, recognizer: SFSpeechRecognizer?
    private var open = false, quiet = false, latest = "", at = Date(), clock: Timer?, round = 0, failures = 0

    static func allowed() async -> Bool {
        let speech = await withCheckedContinuation { reply in SFSpeechRecognizer.requestAuthorization { reply.resume(returning: $0 == .authorized) } }
        return await AVCaptureDevice.requestAccess(for: .audio) && speech
    }
    static var ready: Bool { SFSpeechRecognizer.authorizationStatus() == .authorized && AVCaptureDevice.authorizationStatus(for: .audio) == .authorized }

    func start() {
        open = true
        recognizer = (Store.arabic ? ["ar-SA", "ar"] : ["en-US"]).lazy.compactMap { SFSpeechRecognizer(locale: Locale(identifier: $0)) }.first
        guard let recognizer, recognizer.isAvailable else { trouble(t("شغّل الإملاء من إعدادات النظام › لوحة المفاتيح حتى يسمعك.", "Turn on Dictation in System Settings › Keyboard so it can hear you.")); return }
        listen()
        clock = Timer.scheduledTimer(withTimeInterval: 0.1, repeats: true) { [weak self] _ in Task { @MainActor in self?.tick() } }
    }
    func stop() { open = false; clock?.invalidate(); halt() }
    /// Its own voice shouldn't count as the owner's.
    func pause(_ on: Bool) {
        guard quiet != on else { return }
        quiet = on
        if on { halt() } else if open { listen() }
    }
    private func halt() {
        round += 1
        task?.cancel(); task = nil; request?.endAudio(); request = nil
        if engine.isRunning { engine.stop() }
        engine.inputNode.removeTap(onBus: 0)
        latest = ""
    }
    private func listen() {
        guard open, !quiet, let recognizer else { return }
        halt()
        let mine = round, request = SFSpeechAudioBufferRecognitionRequest()
        request.shouldReportPartialResults = true
        request.requiresOnDeviceRecognition = recognizer.supportsOnDeviceRecognition
        self.request = request
        let node = engine.inputNode, format = node.outputFormat(forBus: 0)
        guard format.sampleRate > 0, format.channelCount > 0 else { trouble(t("ما لكيت مايك.", "No microphone was found.")); return }
        node.installTap(onBus: 0, bufferSize: 1024, format: format) { [weak self] buffer, _ in
            request.append(buffer)
            guard let data = buffer.floatChannelData?[0] else { return }
            var sum: Float = 0
            for n in 0..<Int(buffer.frameLength) { sum += data[n] * data[n] }
            let power = min(1, sqrt(sum / Float(max(1, buffer.frameLength))) * 9)
            Task { @MainActor in self?.level(power) }
        }
        do { try engine.start() } catch { trouble(t("ما كدرت أفتح المايك.", "Couldn’t open the microphone.")); return }
        task = recognizer.recognitionTask(with: request) { [weak self] result, error in
            Task { @MainActor in
                guard let self, self.round == mine, self.open else { return }
                if let words = result?.bestTranscription.formattedString, !words.isEmpty, words != self.latest {
                    self.failures = 0; self.latest = words; self.at = Date(); self.part(words)
                }
                if result?.isFinal == true { self.finish() } else if error != nil {
                    if !self.latest.isEmpty { self.finish(); return }
                    // A long silence ends a round. That is no problem.
                    self.failures += 1
                    if self.failures == 25 { self.trouble(t("ما كاعد أسمعك زين.", "I’m having trouble hearing you.")) }
                    try? await Task.sleep(for: .milliseconds(min(2000, 150 * self.failures)))
                    if self.round == mine { self.listen() }
                }
            }
        }
    }
    /// Speech recognition doesn't say when a sentence is over, so a pause decides.
    private func tick() { if !latest.isEmpty, Date().timeIntervalSince(at) > 1.1 { finish() } }
    private func finish() {
        let words = latest
        latest = ""
        if !words.isEmpty { whole(words) }
        listen()
    }
}
