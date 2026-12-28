import Carbon.HIToolbox
import SwiftUI

@main struct DiveApp: App {
    @NSApplicationDelegateAdaptor(Delegate.self) private var delegate
    @ObservedObject private var call = Call.shared
    var body: some Scene {
        Window("Ibra Dive", id: "main") { MainView() }.windowStyle(.hiddenTitleBar).defaultSize(width: 520, height: 720).handlesExternalEvents(matching: ["*"])
        MenuBarExtra("Ibra Dive", systemImage: call.on ? "waveform.circle.fill" : "waveform") { MenuItems(call: call) }
    }
}
private struct MenuItems: View {
    @ObservedObject var call: Call
    @Environment(\.openWindow) private var open
    var body: some View {
        Button(call.on ? t("إيقاف", "Stop") : t("ابدأ", "Start")) { call.toggle() }.keyboardShortcut("d", modifiers: [.control, .option])
        Button(t("افتح Ibra Dive", "Open Ibra Dive")) { open(id: "main"); NSApp.activate() }
        Divider()
        Button(t("إنهاء", "Quit")) { NSApp.terminate(nil) }
    }
}

final class Delegate: NSObject, NSApplicationDelegate {
    func applicationDidFinishLaunching(_ note: Notification) {
        var key: EventHotKeyRef?, kind = EventTypeSpec(eventClass: OSType(kEventClassKeyboard), eventKind: UInt32(kEventHotKeyPressed))
        InstallEventHandler(GetApplicationEventTarget(), { _, _, _ in Task { @MainActor in Call.shared.toggle() }; return noErr }, 1, &kind, nil, nil)
        RegisterEventHotKey(UInt32(kVK_ANSI_D), UInt32(controlKey | optionKey), EventHotKeyID(signature: 0x44495645, id: 1), GetApplicationEventTarget(), 0, &key)
        #if TEST
        Task { await SelfTest.run() }
        #endif
    }
    func applicationShouldTerminateAfterLastWindowClosed(_ app: NSApplication) -> Bool { false }
}

#if TEST
/// Only in builds for tests: one real request against a stand-in for the model.
@MainActor enum SelfTest {
    static func run() async {
        guard let base = ProcessInfo.processInfo.environment["DIVE_TEST"] else { return }
        Store.box.set("custom", forKey: "brain"); Store.box.set(base, forKey: "custom.base"); Store.box.set("test-model", forKey: "model.custom"); Store.box.set(false, forKey: "speak")
        print("trusted \(Hands.trusted) sees \(Hands.sees)")
        let call = Call.shared
        call.start(listening: false)
        call.take("سوي هذا الشي بالماك")
        for _ in 0..<150 {
            try? await Task.sleep(for: .milliseconds(400))
            if call.question != nil { try? await Task.sleep(for: .seconds(3)); call.reply(true) }
            if call.stage == .done || call.stage == .stopped { break }
        }
        print("ended \(call.stage) \(call.words)")
        try? await Task.sleep(for: .seconds(2)); exit(call.stage == .done ? 0 : 1)
    }
}
#endif
