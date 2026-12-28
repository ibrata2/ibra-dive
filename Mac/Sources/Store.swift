import Foundation
import Security

/// The owner's choices. Keys stay in the Keychain.
enum Store {
    static let box = UserDefaults.standard
    static func get(_ key: String, _ usual: String = "") -> String { box.string(forKey: key) ?? usual }
    static func on(_ key: String, _ usual: Bool) -> Bool { box.object(forKey: key) as? Bool ?? usual }
    static var arabic: Bool {
        let chosen = get("lang")
        return chosen.isEmpty ? Locale.preferredLanguages.first?.hasPrefix("en") != true : chosen == "ar"
    }
    private static func query(_ name: String) -> [String: Any] {
        [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: "io.github.ibrata2.ibradive.mac", kSecAttrAccount as String: name]
    }
    static func secret(_ name: String) -> String {
        var q = query(name); q[kSecReturnData as String] = true
        var item: CFTypeRef?
        guard SecItemCopyMatching(q as CFDictionary, &item) == errSecSuccess, let data = item as? Data else { return "" }
        return String(decoding: data, as: UTF8.self)
    }
    static func keep(_ name: String, _ value: String) {
        SecItemDelete(query(name) as CFDictionary)
        guard !value.isEmpty else { return }
        var q = query(name); q[kSecValueData as String] = Data(value.utf8)
        SecItemAdd(q as CFDictionary, nil)
    }
}
/// Every text on screen, in the owner's language.
func t(_ ar: String, _ en: String) -> String { Store.arabic ? ar : en }
