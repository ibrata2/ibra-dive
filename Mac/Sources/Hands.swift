import AppKit
import ApplicationServices
import Carbon.HIToolbox
import ScreenCaptureKit

/// One control in front, as macOS names it.
struct Item {
    let id: Int, element: AXUIElement, box: CGRect, kind: String, label: String, secret: Bool
}
struct Look {
    var app = "", pid: pid_t = 0, items = [Item](), jpeg: Data?, width = 1000.0, height = 1000.0, frame = CGRect.zero
    var sign: String { "\(pid)" + items.map { $0.label + "\(Int($0.box.minX)),\(Int($0.box.minY))" }.joined(separator: "|") }
    func item(_ id: Int?) -> Item? { id.flatMap { id in items.first { $0.id == id } } }
    /// What the model reads beside the picture. Positions are in its own units.
    var list: String {
        items.map { "[\($0.id)] \($0.kind) \"\($0.label.replacingOccurrences(of: "\"", with: "'"))\" at \(Int(($0.box.midX - frame.minX) / frame.width * width)),\(Int(($0.box.midY - frame.minY) / frame.height * height))" }.joined(separator: "\n")
    }
}

/// Eyes and hands: reads what is in front and does one step at a time, only during a call.
enum Hands {
    static var trusted: Bool { AXIsProcessTrusted() }
    static var sees: Bool { CGPreflightScreenCaptureAccess() }
    static func askTrust() { _ = AXIsProcessTrustedWithOptions([kAXTrustedCheckOptionPrompt.takeUnretainedValue() as String: true] as CFDictionary) }

    // MARK: Looking

    private static let wanted = [kAXRoleAttribute, kAXSubroleAttribute, kAXTitleAttribute, kAXDescriptionAttribute, kAXValueAttribute, kAXPositionAttribute, kAXSizeAttribute,
                                 kAXChildrenAttribute, kAXEnabledAttribute, kAXFocusedAttribute, kAXHelpAttribute, "AXPlaceholderValue"]
    private static func read(_ element: AXUIElement) -> [String: Any] {
        var values: CFArray?
        guard AXUIElementCopyMultipleAttributeValues(element, wanted as CFArray, AXCopyMultipleAttributeOptions(), &values) == .success, let values = values as? [Any], values.count == wanted.count else { return [:] }
        var out = [String: Any]()
        for (key, value) in zip(wanted, values) where CFGetTypeID(value as CFTypeRef) != AXValueGetTypeID() || AXValueGetType(value as! AXValue) != .axError { out[key] = value }
        return out
    }
    private static func one(_ element: AXUIElement, _ name: String) -> CFTypeRef? {
        var value: CFTypeRef?
        return AXUIElementCopyAttributeValue(element, name as CFString, &value) == .success ? value : nil
    }
    private static func box(_ values: [String: Any]) -> CGRect? {
        guard let p = values[kAXPositionAttribute], let s = values[kAXSizeAttribute] else { return nil }
        var point = CGPoint.zero, size = CGSize.zero
        AXValueGetValue(p as! AXValue, .cgPoint, &point); AXValueGetValue(s as! AXValue, .cgSize, &size)
        return CGRect(origin: point, size: size)
    }
    private static func tidy(_ value: Any?) -> String {
        guard let text = value as? String else { return "" }
        let line = text.split(whereSeparator: \.isWhitespace).joined(separator: " ")
        return line.count > 140 ? String(line.prefix(139)) + "…" : line
    }
    private static let kinds = ["AXButton": "button", "AXLink": "link", "AXTextField": "field", "AXTextArea": "field", "AXComboBox": "field", "AXSearchField": "field", "AXCheckBox": "switch", "AXRadioButton": "option",
                                "AXPopUpButton": "menu", "AXMenuButton": "menu", "AXMenuItem": "menu item", "AXMenuBarItem": "menu", "AXSlider": "slider", "AXTab": "tab", "AXDisclosureTriangle": "button",
                                "AXStaticText": "text", "AXHeading": "text", "AXImage": "image", "AXCell": "cell", "AXSwitch": "switch", "AXIncrementor": "slider"]

    static func look() async -> Look {
        var look = Look()
        guard let app = NSWorkspace.shared.frontmostApplication else { return look }
        look.app = app.localizedName ?? ""
        look.pid = app.processIdentifier
        look.frame = CGDisplayBounds(CGMainDisplayID())
        let root = AXUIElementCreateApplication(app.processIdentifier)
        AXUIElementSetMessagingTimeout(root, 1)
        // Chrome and apps made with Electron name their controls only when asked.
        AXUIElementSetAttributeValue(root, "AXManualAccessibility" as CFString, kCFBooleanTrue)
        AXUIElementSetAttributeValue(root, "AXEnhancedUserInterface" as CFString, kCFBooleanTrue)
        if let window = one(root, kAXFocusedWindowAttribute), let area = box(read(window as! AXUIElement)) {
            var id = CGDirectDisplayID(), count: UInt32 = 0
            if CGGetDisplaysWithPoint(CGPoint(x: area.midX, y: area.midY), 1, &id, &count) == .success, count > 0 { look.frame = CGDisplayBounds(id) }
        }
        let frame = look.frame
        look.items = await Task.detached { () -> [Item] in
            var items = [Item](), left = 1800
            let end = Date().addingTimeInterval(2.5)
            func walk(_ element: AXUIElement, _ depth: Int, _ above: String) {
                guard left > 0, items.count < 170, depth < 45, Date() < end else { return }
                left -= 1
                let v = read(element)
                let role = v[kAXRoleAttribute] as? String ?? ""
                let area = box(v)
                if let area, role != "AXApplication", role != "AXMenuBar", area.width > 0, area.height > 0, !area.intersects(frame) { return }
                let secret = v[kAXSubroleAttribute] as? String == "AXSecureTextField"
                var own = above
                if let kind = kinds[role], let area, area.width > 2, area.height > 2 {
                    var label = tidy(v[kAXTitleAttribute])
                    if label.isEmpty { label = tidy(v[kAXDescriptionAttribute]) }
                    let value = secret ? "" : tidy(v[kAXValueAttribute])
                    if kind == "field" { label = [label, value].filter { !$0.isEmpty }.joined(separator: ": "); if label.isEmpty { label = tidy(v["AXPlaceholderValue"]) } }
                    else if label.isEmpty { label = value }
                    if label.isEmpty { label = tidy(v[kAXHelpAttribute]) }
                    if secret { label += " (password, only the owner types here)" }
                    if kind == "switch" || kind == "option", let on = v[kAXValueAttribute] as? NSNumber { label += on.boolValue ? " (on)" : " (off)" }
                    if v[kAXEnabledAttribute] as? Bool == false { label += " (disabled)" }
                    if v[kAXFocusedAttribute] as? Bool == true { label += " (focused)" }
                    let said = kind == "text" && !above.isEmpty && above.contains(label)
                    if !said, !label.isEmpty || kind != "text" && kind != "image" && kind != "cell" {
                        items.append(Item(id: items.count + 1, element: element, box: area.intersection(frame), kind: kind, label: label, secret: secret))
                        if kind != "text" { own = label }
                    }
                }
                for child in v[kAXChildrenAttribute] as? [AXUIElement] ?? [] { walk(child, depth + 1, own) }
            }
            // An open menu or sheet matters more than the window under it.
            if let bar = one(root, kAXMenuBarAttribute) {
                for top in (one(bar as! AXUIElement, kAXChildrenAttribute) as? [AXUIElement] ?? []) {
                    if (one(top, kAXSelectedAttribute) as? Bool) == true { walk(top, 0, "") }
                }
            }
            if let window = one(root, kAXFocusedWindowAttribute) { walk(window as! AXUIElement, 0, "") }
            else { for window in (one(root, kAXWindowsAttribute) as? [AXUIElement] ?? []).prefix(2) { walk(window, 0, "") } }
            return items
        }.value
        if sees { await shoot(&look) }
        return look
    }
    private static func shoot(_ look: inout Look) async {
        let middle = CGPoint(x: look.frame.midX, y: look.frame.midY)
        guard let content = try? await SCShareableContent.excludingDesktopWindows(false, onScreenWindowsOnly: true),
              let display = content.displays.first(where: { $0.frame.contains(middle) }) ?? content.displays.first else { return }
        // Its own windows aren't part of the screen it works on.
        let own = content.applications.filter { $0.processID == ProcessInfo.processInfo.processIdentifier }
        let filter = SCContentFilter(display: display, excludingApplications: own, exceptingWindows: [])
        let setup = SCStreamConfiguration(), scale = min(1, 1366 / Double(max(display.width, display.height)))
        setup.width = Int(Double(display.width) * scale); setup.height = Int(Double(display.height) * scale); setup.showsCursor = false
        guard let image = try? await SCScreenshotManager.captureImage(contentFilter: filter, configuration: setup),
              let jpeg = NSBitmapImageRep(cgImage: image).representation(using: .jpeg, properties: [.compressionFactor: 0.72]) else { return }
        look.jpeg = jpeg
        if Brain.pixels { look.width = Double(image.width); look.height = Double(image.height) }
    }

    // MARK: Touching

    private static let source = CGEventSource(stateID: .combinedSessionState)
    private static func mouse(_ type: CGEventType, _ at: CGPoint, _ button: CGMouseButton = .left, clicks: Int64 = 1) {
        let event = CGEvent(mouseEventSource: source, mouseType: type, mouseCursorPosition: at, mouseButton: button)
        event?.setIntegerValueField(.mouseEventClickState, value: clicks)
        event?.post(tap: .cghidEventTap)
    }
    static func click(_ at: CGPoint, how: String) async {
        mouse(.mouseMoved, at)
        try? await Task.sleep(for: .milliseconds(40))
        if how == "right" { mouse(.rightMouseDown, at, .right); mouse(.rightMouseUp, at, .right); return }
        for n in 1...(how == "double" ? 2 : 1) { mouse(.leftMouseDown, at, clicks: Int64(n)); mouse(.leftMouseUp, at, clicks: Int64(n)) }
    }
    static func drag(_ a: CGPoint, _ b: CGPoint) async {
        mouse(.mouseMoved, a); mouse(.leftMouseDown, a)
        for n in 1...20 {
            let k = Double(n) / 20
            mouse(.leftMouseDragged, CGPoint(x: a.x + (b.x - a.x) * k, y: a.y + (b.y - a.y) * k))
            try? await Task.sleep(for: .milliseconds(18))
        }
        mouse(.leftMouseUp, b)
    }
    static func scroll(_ at: CGPoint, _ way: String, _ far: Double) async {
        mouse(.mouseMoved, at)
        let step = Int32(far / 8), up = way == "up" || way == "left"
        for _ in 0..<8 {
            let n = up ? step : -step
            CGEvent(scrollWheelEvent2Source: source, units: .pixel, wheelCount: 2, wheel1: ["up", "down"].contains(way) ? n : 0, wheel2: ["left", "right"].contains(way) ? n : 0, wheel3: 0)?.post(tap: .cghidEventTap)
            try? await Task.sleep(for: .milliseconds(14))
        }
    }
    /// Null when it worked, or why not. Characters go in as they are, so any language works.
    static func type(_ words: String) async -> String? {
        if IsSecureEventInputEnabled() { return "A password field has the keyboard. Only the owner may type there. Tell them with reply." }
        for piece in words.map(String.init) {
            if piece == "\n" { press(CGKeyCode(kVK_Return), []); continue }
            let units = Array(piece.utf16)
            for down in [true, false] {
                let event = CGEvent(keyboardEventSource: source, virtualKey: 0, keyDown: down)
                event?.keyboardSetUnicodeString(stringLength: units.count, unicodeString: units)
                event?.flags = []
                event?.post(tap: .cghidEventTap)
            }
            try? await Task.sleep(for: .milliseconds(6))
            if Task.isCancelled { return "Stopped by the owner." }
        }
        return nil
    }
    private static func press(_ key: CGKeyCode, _ flags: CGEventFlags) {
        for down in [true, false] { let event = CGEvent(keyboardEventSource: source, virtualKey: key, keyDown: down); event?.flags = flags; event?.post(tap: .cghidEventTap) }
    }
    private static let keys: [String: Int] = ["return": kVK_Return, "enter": kVK_Return, "tab": kVK_Tab, "space": kVK_Space, "delete": kVK_Delete, "backspace": kVK_Delete, "escape": kVK_Escape, "esc": kVK_Escape,
        "up": kVK_UpArrow, "down": kVK_DownArrow, "left": kVK_LeftArrow, "right": kVK_RightArrow, "home": kVK_Home, "end": kVK_End, "pageup": kVK_PageUp, "pagedown": kVK_PageDown,
        "a": kVK_ANSI_A, "b": kVK_ANSI_B, "c": kVK_ANSI_C, "d": kVK_ANSI_D, "e": kVK_ANSI_E, "f": kVK_ANSI_F, "g": kVK_ANSI_G, "h": kVK_ANSI_H, "i": kVK_ANSI_I, "j": kVK_ANSI_J, "k": kVK_ANSI_K, "l": kVK_ANSI_L,
        "m": kVK_ANSI_M, "n": kVK_ANSI_N, "o": kVK_ANSI_O, "p": kVK_ANSI_P, "q": kVK_ANSI_Q, "r": kVK_ANSI_R, "s": kVK_ANSI_S, "t": kVK_ANSI_T, "u": kVK_ANSI_U, "v": kVK_ANSI_V, "w": kVK_ANSI_W, "x": kVK_ANSI_X,
        "y": kVK_ANSI_Y, "z": kVK_ANSI_Z, "0": kVK_ANSI_0, "1": kVK_ANSI_1, "2": kVK_ANSI_2, "3": kVK_ANSI_3, "4": kVK_ANSI_4, "5": kVK_ANSI_5, "6": kVK_ANSI_6, "7": kVK_ANSI_7, "8": kVK_ANSI_8, "9": kVK_ANSI_9,
        ",": kVK_ANSI_Comma, ".": kVK_ANSI_Period, "/": kVK_ANSI_Slash, "-": kVK_ANSI_Minus, "=": kVK_ANSI_Equal, "f5": kVK_F5, "f11": kVK_F11]
    static func shortcut(_ words: String, times: Int) async -> Bool {
        var flags: CGEventFlags = [], key: Int?
        for part in words.lowercased().replacingOccurrences(of: " ", with: "").split(separator: "+") {
            switch part {
            case "cmd", "command": flags.insert(.maskCommand)
            case "shift": flags.insert(.maskShift)
            case "alt", "option": flags.insert(.maskAlternate)
            case "ctrl", "control": flags.insert(.maskControl)
            default: key = keys[String(part)]; if key == nil { return false }
            }
        }
        guard let key else { return false }
        for _ in 0..<min(max(times, 1), 60) { press(CGKeyCode(key), flags); try? await Task.sleep(for: .milliseconds(35)) }
        return true
    }
    /// "File > New Window", by the menu's own names.
    static func menu(_ path: String, _ pid: pid_t) -> Bool {
        let parts = path.split(separator: ">").map { $0.trimmingCharacters(in: .whitespaces).lowercased() }
        guard !parts.isEmpty, let bar = one(AXUIElementCreateApplication(pid), kAXMenuBarAttribute) else { return false }
        var at = bar as! AXUIElement
        for (index, part) in parts.enumerated() {
            var rows = one(at, kAXChildrenAttribute) as? [AXUIElement] ?? []
            if index > 0, let inner = rows.first { rows = one(inner, kAXChildrenAttribute) as? [AXUIElement] ?? [] }
            func name(_ row: AXUIElement) -> String { (one(row, kAXTitleAttribute) as? String ?? "").lowercased().replacingOccurrences(of: "…", with: "") }
            guard let next = rows.first(where: { name($0) == part.replacingOccurrences(of: "…", with: "").replacingOccurrences(of: "...", with: "") }) ?? rows.first(where: { name($0).hasPrefix(part) }) else { return false }
            at = next
        }
        return AXUIElementPerformAction(at, kAXPressAction as CFString) == .success
    }

    // MARK: Apps

    private static let names: [(String, [String])] = [
        ("Safari", ["سفاري", "المتصفح"]), ("Google Chrome", ["كروم", "chrome"]), ("Finder", ["الملفات", "فايندر", "files"]), ("Notes", ["الملاحظات", "نوت"]), ("Calculator", ["الحاسبة", "حاسبة"]),
        ("Mail", ["البريد", "الايميل"]), ("Messages", ["الرسائل"]), ("Photos", ["الصور"]), ("Music", ["الموسيقى", "الاغاني"]), ("Calendar", ["التقويم"]), ("Reminders", ["التذكيرات"]), ("Maps", ["الخرائط"]),
        ("System Settings", ["الاعدادات", "الضبط", "settings"]), ("App Store", ["المتجر", "ابل ستور"]), ("Terminal", ["التيرمنال", "الطرفية"]), ("TextEdit", ["المفكرة", "محرر النصوص"]), ("Preview", ["المعاينة"]),
        ("WhatsApp", ["واتساب", "الواتساب"]), ("Telegram", ["تلكرام", "التلكرام", "تليكرام"]), ("Adobe Photoshop", ["فوتوشوب", "الفوتوشوب", "photoshop"]), ("Adobe Illustrator", ["اليستريتر", "illustrator"]), ("Spotify", ["سبوتيفاي"]), ("Podcasts", ["البودكاست"]), ("FaceTime", ["فيس تايم"]),
    ]
    static func plain(_ text: String) -> String {
        var s = text.lowercased().replacingOccurrences(of: "[\u{064B}-\u{065F}\u{0640}]", with: "", options: .regularExpression)
        for (a, b) in [("إ", "ا"), ("أ", "ا"), ("آ", "ا"), ("ة", "ه"), ("ى", "ي"), ("گ", "ك")] { s = s.replacingOccurrences(of: a, with: b) }
        return s.replacingOccurrences(of: "[^\\p{L}\\p{N} ]", with: " ", options: .regularExpression).split(separator: " ").joined(separator: " ")
    }
    static func installed() -> [String: URL] {
        var found = [String: URL]()
        let home = FileManager.default.homeDirectoryForCurrentUser.path
        for folder in ["/System/Applications", "/System/Applications/Utilities", "/Applications", "/Applications/Utilities", home + "/Applications", "/System/Library/CoreServices/Finder.app/.."] {
            for name in (try? FileManager.default.contentsOfDirectory(atPath: folder)) ?? [] {
                let url = URL(fileURLWithPath: folder).appendingPathComponent(name)
                if name.hasSuffix(".app") { if folder.hasSuffix("..") && name != "Finder.app" { continue }; found[String(name.dropLast(4))] = url }
                else if folder == "/Applications" {
                    // Adobe and Microsoft keep theirs one folder down.
                    for inner in (try? FileManager.default.contentsOfDirectory(atPath: url.path)) ?? [] where inner.hasSuffix(".app") { found[String(inner.dropLast(4))] = url.appendingPathComponent(inner) }
                }
            }
        }
        return found
    }
    static func open(_ said: String) async -> Bool {
        let want = plain(said), all = installed()
        guard !want.isEmpty else { return false }
        let alias = names.first { plain($0.0) == want || $0.1.contains { plain($0) == want } }.map { plain($0.0) } ?? want
        guard let url = (all.first { plain($0.key) == alias } ?? all.first { plain($0.key).hasPrefix(alias) } ?? all.first { alias.count > 3 && plain($0.key).contains(alias) })?.value else { return false }
        let setup = NSWorkspace.OpenConfiguration(); setup.activates = true
        return (try? await NSWorkspace.shared.openApplication(at: url, configuration: setup)) != nil
    }
}
