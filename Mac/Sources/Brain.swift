import CryptoKit
import Foundation

struct Provider: Identifiable {
    let id, name, base, page: String
    let models: [String]
    static let all = [
        Provider(id: "gemini", name: "Google Gemini", base: "https://generativelanguage.googleapis.com/v1beta/openai", page: "https://aistudio.google.com/apikey",
                 models: ["gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-3.6-flash"]),
        Provider(id: "openrouter", name: "OpenRouter", base: "https://openrouter.ai/api/v1", page: "https://openrouter.ai/keys",
                 models: ["anthropic/claude-sonnet-5.6", "anthropic/claude-haiku-5.5", "openai/gpt-6.1-terra", "anthropic/claude-opus-5.6"]),
        Provider(id: "openai", name: "OpenAI", base: "https://api.openai.com/v1", page: "https://platform.openai.com/api-keys", models: ["gpt-6.1-terra"]),
        Provider(id: "custom", name: "", base: "", page: "", models: []),
    ]
}

struct Fail: LocalizedError {
    let status: Int, words: String
    var errorDescription: String? { words }
}

/// The model that reads the screen and picks the steps, on the owner's own account.
enum Brain {
    static var provider: Provider { Provider.all.first { $0.id == Store.get("brain", "gemini") } ?? Provider.all[0] }
    static var base: String {
        let own = Store.get("custom.base").trimmingCharacters(in: CharacterSet(charactersIn: "/ "))
        return provider.id == "custom" ? own : provider.base
    }
    static var model: String { Store.get("model." + provider.id, provider.models.first ?? "") }
    static var ready: Bool { provider.id == "custom" ? !base.isEmpty && !model.isEmpty : !Store.secret(provider.id).isEmpty }
    /// These count in the picture's pixels. The others count in thousandths.
    static var pixels: Bool { model.lowercased().contains("claude") || model.lowercased().contains("gpt") }

    private static func explain(_ code: Int) -> Fail {
        let who = provider.id == "custom" ? model : provider.name
        let words = switch code {
        case 400: t("الموديل رفض الطلب. جرّب موديل ثاني أو تأكد من المفتاح.", "The model turned down the request. Try another model or check the key.")
        case 401, 403: t("\(who) ما قبل المفتاح. وصّله من جديد.", "\(who) didn’t accept the key. Connect it again.")
        case 402: t("خلص رصيدك في \(who).", "Your \(who) credit has run out.")
        case 404: t("هذا الموديل ما موجود. اختار غيره.", "That model isn’t available. Pick another one.")
        case 429: t("وصلت الحد المسموح حالياً. انتظر شوية أو بدّل الموديل.", "You’ve reached the limit for now. Wait a little or switch the model.")
        default: t("\(who) بيه مشكلة هسه (\(code)).", "\(who) has a problem right now (\(code)).")
        }
        return Fail(status: code, words: words)
    }
    private static func send(_ path: String, _ body: [String: Any]?) async throws -> [String: Any] {
        guard let url = URL(string: base + path) else { throw Fail(status: 0, words: t("العنوان مو صحيح.", "The address isn’t valid.")) }
        var request = URLRequest(url: url, timeoutInterval: 60)
        let key = Store.secret(provider.id)
        if !key.isEmpty { request.setValue("Bearer " + key, forHTTPHeaderField: "Authorization") }
        request.setValue("Ibra Dive", forHTTPHeaderField: "X-Title")
        if let body {
            request.httpMethod = "POST"
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        }
        let data: Data, response: URLResponse
        do { (data, response) = try await URLSession.shared.data(for: request) } catch {
            if (error as? URLError)?.code == .cancelled { throw CancellationError() }
            throw Fail(status: 0, words: t("ما وصلت للذكاء. افحص الإنترنت.", "Couldn’t reach the AI. Check your internet."))
        }
        let code = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard code == 200 else { throw explain(code) }
        guard let reply = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { throw Fail(status: 500, words: t("رد الذكاء ما انفهم.", "The AI’s answer wasn’t readable.")) }
        if let error = reply["error"] as? [String: Any] { throw explain(error["code"] as? Int ?? 500) }
        return reply
    }
    /// The model's message, whole, because some need their own fields back.
    static func ask(_ messages: [[String: Any]], tools: [[String: Any]]) async throws -> [String: Any] {
        var body: [String: Any] = ["model": model, "messages": messages, "tools": tools, "tool_choice": "auto"]
        switch provider.id {
        case "gemini": body["reasoning_effort"] = "low"
        case "openai": body["reasoning_effort"] = "none"
        case "openrouter":
            body["reasoning"] = model.contains("sonnet") || model.contains("opus") ? ["effort": "low"] : model.hasPrefix("openai/") ? ["effort": "none"] : ["enabled": false] as [String: Any]
            body["provider"] = ["data_collection": "deny"]
        default: break
        }
        for round in 0... {
            do {
                guard let message = ((try await send("/chat/completions", body)["choices"] as? [[String: Any]])?.first?["message"]) as? [String: Any] else {
                    throw Fail(status: 500, words: t("الذكاء ما رد.", "The AI didn’t answer."))
                }
                return message
            } catch let fail as Fail {
                guard round < 2, fail.status == 0 || fail.status == 429 || fail.status >= 500 else { throw fail }
                try await Task.sleep(for: .milliseconds(fail.status == 429 ? 2500 : 500))
            }
        }
        throw CancellationError()
    }
    static func models() async throws -> [String] {
        ((try await send("/models", nil)["data"] as? [[String: Any]]) ?? []).compactMap { ($0["id"] as? String)?.replacingOccurrences(of: "models/", with: "") }.sorted()
    }

    // Sign in with OpenRouter. The owner approves it on their page, and the app gets a key, never a password.
    private static func safe(_ data: Data) -> String {
        data.base64EncodedString().replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "")
    }
    static func loginPage() -> URL {
        let verifier = safe(Data((0..<48).map { _ in UInt8.random(in: 0...255) }))
        Store.box.set(verifier, forKey: "login")
        var page = URLComponents(string: "https://openrouter.ai/auth")!
        page.queryItems = [.init(name: "callback_url", value: "ibradive://openrouter"), .init(name: "code_challenge", value: safe(Data(SHA256.hash(data: Data(verifier.utf8))))), .init(name: "code_challenge_method", value: "S256")]
        return page.url!
    }
    static func finishLogin(_ back: URL) async -> Bool {
        let verifier = Store.get("login")
        Store.box.removeObject(forKey: "login")
        guard !verifier.isEmpty, let code = URLComponents(url: back, resolvingAgainstBaseURL: false)?.queryItems?.first(where: { $0.name == "code" })?.value else { return false }
        var request = URLRequest(url: URL(string: "https://openrouter.ai/api/v1/auth/keys")!, timeoutInterval: 20)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try? JSONSerialization.data(withJSONObject: ["code": code, "code_verifier": verifier, "code_challenge_method": "S256"])
        guard let (data, response) = try? await URLSession.shared.data(for: request), (response as? HTTPURLResponse)?.statusCode == 200,
              let key = ((try? JSONSerialization.jsonObject(with: data)) as? [String: Any])?["key"] as? String else { return false }
        Store.keep("openrouter", key)
        Store.box.set("openrouter", forKey: "brain")
        return true
    }
}
