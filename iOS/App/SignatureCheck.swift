import CryptoKit
import Foundation

/// Reads the code signature inside a program file, to tell what a signing
/// service did to it. Only reads files, and reports numbers, never contents.
enum SignatureCheck {
    /// Such as "v20400 f0 seg1 p12 bad0/28": version, flags, the mark of a main
    /// program (1 is right), page size and how many pages don't match.
    static func words(_ file: URL?) -> String {
        guard let file, let data = try? Data(contentsOf: file), data.count > 32 else { return "unread" }
        return data.withUnsafeBytes { raw in read(raw) }
    }

    private static func read(_ d: UnsafeRawBufferPointer) -> String {
        func little(_ at: Int) -> Int { at >= 0 && at + 4 <= d.count ? Int(UInt32(littleEndian: d.loadUnaligned(fromByteOffset: at, as: UInt32.self))) : 0 }
        func big(_ at: Int) -> Int { at >= 0 && at + 4 <= d.count ? Int(UInt32(bigEndian: d.loadUnaligned(fromByteOffset: at, as: UInt32.self))) : 0 }
        func long(_ at: Int) -> UInt64 { at >= 0 && at + 8 <= d.count ? UInt64(bigEndian: d.loadUnaligned(fromByteOffset: at, as: UInt64.self)) : 0 }
        guard little(0) == 0xfeedfacf else { return "fat" }
        var at = 32, start = 0, room = 0
        for _ in 0..<min(little(16), 400) {
            if little(at) == 0x1d { start = little(at + 8); room = little(at + 12) }
            let step = little(at + 4)
            guard step >= 8 else { break }
            at += step
        }
        guard start > 0, big(start) == 0xfade0cc0 else { return "unsigned" }
        var out = [String]()
        for index in 0..<min(big(start + 8), 20) {
            let kind = big(start + 12 + index * 8), cd = start + big(start + 16 + index * 8)
            guard big(cd) == 0xfade0c02, cd + 88 <= d.count else { continue }
            let version = big(cd + 8), hashes = cd + big(cd + 16), count = big(cd + 28), limit = big(cd + 32)
            let size = Int(d[cd + 36]), type = d[cd + 37], shift = Int(d[cd + 39])
            var line = "\(kind == 0 ? "" : "alt:")v\(String(version, radix: 16)) f\(String(big(cd + 12), radix: 16)) h\(type)"
            line += version >= 0x20400 ? " seg\(String(long(cd + 80), radix: 16)) lim\(String(long(cd + 72), radix: 16))" : " seg-"
            line += " p\(shift)"
            if type == 2, size == 32, shift >= 12, shift <= 16, limit <= d.count, hashes + count * size <= d.count, count * (1 << shift) >= limit {
                var bad = 0, first = -1
                for page in 0..<count {
                    let from = page << shift, to = min(from + (1 << shift), limit)
                    guard from < to else { break }
                    let digest = SHA256.hash(data: UnsafeRawBufferPointer(rebasing: d[from..<to]))
                    if !digest.elementsEqual(d[(hashes + page * size)..<(hashes + page * size + size)]) { bad += 1; if first < 0 { first = page } }
                }
                line += " bad\(bad)/\(count)" + (first < 0 ? "" : "@\(first)")
            } else { line += " odd" }
            line += " end\(start - limit)"
            out.append(line)
        }
        return (out.isEmpty ? "empty" : out.joined(separator: ",")) + " room\(d.count - start - room)"
    }
}
