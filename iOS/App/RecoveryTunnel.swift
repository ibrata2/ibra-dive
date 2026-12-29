// Modified for Ibra Dive: product identity, December 2026.
import Foundation
@preconcurrency import NetworkExtension

/// The route from this phone back to itself. Never enumerate or modify another
/// provider's settings. No connect-on-demand.
///
/// iOS runs one VPN at a time, so starting ours replaces the owner's. When a
/// VPN they already run returns 10.7.0.1 to this phone, use it as it is.
@MainActor final class RecoveryTunnel {
    /// Signing apps may rename the extension, so ask the one that is installed.
    static let providerID=installedRoute ?? (Bundle.main.bundleIdentifier ?? "io.github.ibrata2.ibradive")+".route"
    private static let installedRoute:String? = {
        guard let folder=Bundle.main.builtInPlugInsURL,
              let found=try? FileManager.default.contentsOfDirectory(at:folder,includingPropertiesForKeys:nil) else {return nil}
        return found.compactMap(Bundle.init(url:)).first {
            ($0.infoDictionary?["NSExtension"] as? [String:Any])?["NSExtensionPointIdentifier"] as? String == "com.apple.networkextension.packet-tunnel"
        }?.bundleIdentifier
    }()
    /// What signing left of the extension: whether it is there, under which
    /// name, and whether its certificate and the app's allow a packet tunnel.
    private static let signing:String = {
        func allows(_ folder:URL?)->String {
            guard let folder,let data=try? Data(contentsOf:folder.appendingPathComponent("embedded.mobileprovision")) else {return "unknown"}
            return data.range(of:Data("packet-tunnel-provider".utf8)) == nil ? "no":"yes"
        }
        let folder=installedRoute.flatMap {id in
            (try? FileManager.default.contentsOfDirectory(at:Bundle.main.builtInPlugInsURL ?? Bundle.main.bundleURL,includingPropertiesForKeys:nil))?
                .first {Bundle(url:$0)?.bundleIdentifier == id}
        }
        // The signature in the extension itself says what iOS will let it do.
        let need=Data(["packet","tunnel","provider"].joined(separator:"-").utf8)
        let signed=folder.flatMap {Bundle(url:$0)?.executableURL}.flatMap {try? Data(contentsOf:$0)}.map {$0.range(of:need) == nil ? "no":"yes"} ?? "unknown"
        // Whether the profile covers any name or only the app's own.
        var covers="unknown"
        if let data=try? Data(contentsOf:Bundle.main.bundleURL.appendingPathComponent("embedded.mobileprovision")),
           let key=data.range(of:Data("<key>application-identifier</key>".utf8)),
           let from=data.range(of:Data("<string>".utf8),in:key.upperBound..<data.endIndex),
           let to=data.range(of:Data("</string>".utf8),in:from.upperBound..<data.endIndex) {
            covers=String(decoding:data[from.upperBound..<to.lowerBound],as:UTF8.self).split(separator:".",maxSplits:1).last.map(String.init) ?? "unknown"
        }
        let shape="route[\(SignatureCheck.words(folder.flatMap {Bundle(url:$0)?.executableURL}))] main[\(SignatureCheck.words(Bundle.main.executableURL))]"
        return " \(shape) signed=\(signed) covers=\(covers) route=\(installedRoute ?? "removed") app=\(Bundle.main.bundleIdentifier ?? "") appAllows=\(allows(Bundle.main.bundleURL)) routeAllows=\(allows(folder))"
    }()
    private var session:NETunnelProviderSession?
    private(set) var shared=false
    /// Another VPN was up when ours started, so iOS has disconnected it.
    private(set) var displaced=false
    private static func existing() async throws -> NETunnelProviderManager? {
        try await NETunnelProviderManager.loadAllFromPreferences().first {
            ($0.protocolConfiguration as? NETunnelProviderProtocol)?.providerBundleIdentifier == providerID
        }
    }
    private static func idle(_ connection:NEVPNConnection)->Bool {
        connection.status == .disconnected || connection.status == .invalid
    }
    private static func settle(_ connection:NEVPNConnection,rounds:Int=45) async -> Bool {
        for _ in 0..<rounds {
            if idle(connection) {return true}
            try? await Task.sleep(for:.milliseconds(110))
        }
        return idle(connection)
    }
    enum Launch {case app, control(allowSwitch:Bool)}

    /// After the picker is approved, test whether an existing VPN can carry
    /// our connection while ScreenCaptureKit obtains its first samples. Never
    /// switch profiles until both samples are available.
    private var loopback: Task<Bool,Never>?
    func checkExistingRoute() {
        guard loopback == nil, LoopbackProbe.hasVPN() else {return}
        loopback=Task {await LoopbackProbe.returns()}
    }

    func start(service:UInt16=FlightPort.usual,launch:Launch = .app) async throws {
        // A previous stop may have completed while iOS had us suspended.
        // Never replace a live session or disturb a different provider.
        if let prior=session {
            guard await Self.settle(prior) else {throw FlightFault.vpnStop}
            session=nil
        }
        shared=false
        let manager:NETunnelProviderManager
        do {
            let current:NETunnelProviderManager?
            do {current=try await Self.existing()}
            catch {
                // Re-signed without Network Extensions, iOS refuses our own
                // route. A loopback VPN such as LocalDevVPN does the same job.
                guard LoopbackProbe.hasVPN() else {throw FlightFault.vpnMissing.traced(Self.describe(error))}
                let returns:Bool
                if let loopback {returns=await loopback.value}
                else {returns=await LoopbackProbe.returns()}
                self.loopback=nil
                guard returns else {throw FlightFault.vpnMissing.traced(Self.describe(error))}
                shared=true;displaced=false
                return
            }
            // Our own route left on by an interrupted run. It carries nothing
            // else, so close it here instead of sending the owner to Settings.
            if let old=current?.connection,!Self.idle(old) {
                old.stopVPNTunnel()
                guard await Self.settle(old) else {throw FlightFault.vpnStop}
            }
            try Task.checkCancellation()
            displaced=LoopbackProbe.hasVPN()
            if displaced {
                let returns:Bool
                if let loopback {returns=await loopback.value}
                else {returns=await LoopbackProbe.returns()}
                self.loopback=nil
                if returns {
                    shared=true;displaced=false
                    return
                }
            }
            try Task.checkCancellation()
            // A control may re-enable our previously approved profile when
            // the owner allows switching. Only the visible app can create it.
            if case .control(let allowSwitch)=launch {
                guard !displaced || allowSwitch else {throw FlightFault.occupied}
                guard let current,!current.isOnDemandEnabled,current.isEnabled || allowSwitch
                else {throw FlightFault.vpnPermission}
            }
            if let current {manager=current}
            else {
                // Only this app's own profiles are listed. One that names an
                // extension from before signing can never start again.
                for old in try await NETunnelProviderManager.loadAllFromPreferences() {try? await old.removeFromPreferences()}
                manager=NETunnelProviderManager()
                let config=NETunnelProviderProtocol()
                config.providerBundleIdentifier=Self.providerID
                config.serverAddress="This iPhone"
                config.disconnectOnSleep=true
                manager.protocolConfiguration=config
                manager.localizedDescription="Ibra Dive Local"
            }
            if !manager.isEnabled || manager.isOnDemandEnabled {
                manager.isOnDemandEnabled=false
                manager.isEnabled=true
                try await manager.saveToPreferences()
                try await manager.loadFromPreferences()
            }
        } catch let fault as FlightFault {throw fault}
        catch is CancellationError {throw CancellationError()}
        catch {throw FlightFault.vpnPermission.traced(Self.describe(error))}
        try Task.checkCancellation()
        guard let connection=manager.connection as? NETunnelProviderSession else {throw FlightFault.vpnStart}
        session=connection
        // Register before startTunnel so a fast connection cannot race the
        // observer. A missed notification only delays us until the next tick.
        let (updates,signal)=AsyncStream<Void>.makeStream(bufferingPolicy:.bufferingNewest(1))
        let observer=NotificationCenter.default.addObserver(forName:.NEVPNStatusDidChange,
            object:connection,queue:nil) { _ in signal.yield(()) }
        let timer=Task {
            for _ in 0..<48 {
                do {try await Task.sleep(for:.milliseconds(250))} catch {return}
                signal.yield(())
            }
            signal.finish()
        }
        defer {
            timer.cancel()
            NotificationCenter.default.removeObserver(observer)
            signal.finish()
        }
        let began=ContinuousClock.now
        do {try connection.startTunnel(options:["session":UUID().uuidString as NSString,"service":NSNumber(value:service)])}
        catch {throw FlightFault.vpnStart.traced(Self.describe(error))}
        signal.yield(())
        for await _ in updates {
            try Task.checkCancellation()
            if connection.status == .connected {
                #if DIVE_FLIGHT
                // The provider answers only after its route and packet reader
                // are installed. A status transition alone isn't sufficient.
                let ready=await progress() >= 0
                try Task.checkCancellation()
                guard connection.status == .connected else {throw FlightFault.vpnLost}
                if !ready {continue}
                #endif
                return
            }
            if ContinuousClock.now-began >= .milliseconds(1350), Self.idle(connection) {break}
        }
        try Task.checkCancellation()
        let reason=await Self.reason(connection)
        // 12 to 14: iOS can't run the extension, as after signing without it.
        let refused=[12,13,14].contains {reason == "NEVPNConnectionErrorDomain \($0)"}
        throw (refused ? FlightFault.vpnMissing : .vpnStart).traced(reason+Self.signing)
    }
    /// Apple's error domain and number, never its text.
    nonisolated private static func describe(_ error:Error)->String {
        let e=error as NSError
        return "\(e.domain) \(e.code)"
    }
    private static func reason(_ connection:NEVPNConnection) async -> String {
        await withCheckedContinuation { reply in
            connection.fetchLastDisconnectError { error in
                reply.resume(returning:error.map(describe) ?? "status \(connection.status.rawValue)")
            }
        }
    }
    func requestStop() { session?.stopVPNTunnel() }
    func close() async ->Bool {
        loopback?.cancel()
        loopback=nil
        guard let connection=session else {return true}
        connection.stopVPNTunnel()
        guard await Self.settle(connection) else {return false}
        if session === connection {session=nil}
        return true
    }
    func remove() async throws {
        guard let current=try await Self.existing() else {return}
        if !Self.idle(current.connection) {
            current.connection.stopVPNTunnel()
            guard await Self.settle(current.connection) else {throw FlightFault.vpnStop}
        }
        try await current.removeFromPreferences()
    }
}

#if DIVE_FLIGHT
extension RecoveryTunnel {
    var connected:Bool { shared || session?.status == .connected }
    /// An observation failure must never hold up cancelling or stopping the VPN.
    /// Every answer also renews the route, which ends by itself without its app.
    func progress() async -> Int {
        guard !shared else { return -4 }
        guard connected else { return -1 }
        guard let packet=await send([0x44,1]), packet.count==2, packet.first==1, let mask=packet.last else { return -2 }
        return Int(mask)
    }
    /// Point our own route at the port the pairing service is using.
    func follow(_ port:UInt16) async {
        guard !shared else { return }
        _=await send([0x44,2,UInt8(port>>8),UInt8(truncatingIfNeeded:port)])
    }
    /// Let the port search greet this phone's other high ports. The extension
    /// also ends this by itself after 45 seconds.
    func search(_ on:Bool) async {
        guard !shared else { return }
        _=await send([0x44,3,on ? 1:0])
    }
    private func send(_ bytes:[UInt8]) async -> Data? {
        guard let current=session, current.status == .connected else { return nil }
        return await withCheckedContinuation { completion in
            let reply=FlightRouteReply(completion)
            do {
                try current.sendProviderMessage(Data(bytes)) { packet in
                    Task { @MainActor in reply.finish(packet) }
                }
            } catch { reply.finish(nil); return }
            Task { @MainActor in
                try? await Task.sleep(for:.milliseconds(400))
                reply.finish(nil)
            }
        }
    }
}

@MainActor private final class FlightRouteReply {
    var completion:CheckedContinuation<Data?,Never>?
    init(_ completion:CheckedContinuation<Data?,Never>){self.completion=completion}
    func finish(_ packet:Data?) {
        guard let resume=completion else {return}
        completion=nil
        resume.resume(returning:packet)
    }
}
#endif
