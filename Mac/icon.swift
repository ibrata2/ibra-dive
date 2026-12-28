import AppKit
let art = NSImage(contentsOfFile: CommandLine.arguments[1])!
let bits = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 1024, pixelsHigh: 1024, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState()
NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: bits)
let area = NSRect(x: 100, y: 100, width: 824, height: 824)
NSBezierPath(roundedRect: area, xRadius: 185, yRadius: 185).addClip()
art.draw(in: area)
NSGraphicsContext.restoreGraphicsState()
try! bits.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: CommandLine.arguments[2]))
