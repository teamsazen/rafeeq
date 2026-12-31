import SwiftUI

/// Words that gather out of a cloud of dust, there until they are told, as the name of the day does on Home but quicker, and
/// have a light pass over them; [wait] seconds after they are [told]. As the Android app's RamadanDust.kt.
struct OutOfDust<Content: View>: View {
    let told: Bool, wait: Double, still: Bool
    let ink: Color
    @ViewBuilder let content: Content
    @State private var dust: WordDust?
    @State private var size = CGSize.zero
    @Environment(\.self) private var environment

    /// How long it all takes, in seconds.
    private static var long: Double { 1.35 }

    var body: some View {
        Gathering(since: told ? Self.long : 0, end: Self.long, dust: dust, ink: ink, content: content)
            .animation(still ? nil : .linear(duration: Self.long).delay(wait), value: told)
            .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0 }
            .task(id: size) {
                guard !still, !told, size.width > 0 else { return }
                let picture = ImageRenderer(content: content.frame(width: size.width, height: size.height).environment(\.self, environment))
                picture.scale = 2
                guard let drawn = picture.cgImage else { return }
                let size = size
                let made = await Task.detached { WordDust(drawn, size: size) }.value
                if !Task.isCancelled { dust = made }
            }
    }
}

private struct Gathering<Content: View>: View, @MainActor Animatable {
    var since: Double
    let end: Double
    let dust: WordDust?
    let ink: Color
    let content: Content
    var animatableData: Double {
        get { since }
        set { since = newValue }
    }

    var body: some View {
        let sweep = (since - 0.75) / 0.55
        content
            .overlay {
                if sweep > 0 && sweep < 1 {
                    GeometryReader { geo in
                        LinearGradient(colors: [.white.opacity(0), .white.opacity(0.75), .white.opacity(0)], startPoint: .leading, endPoint: .trailing)
                            .frame(width: 90)
                            .offset(x: -90 + sweep * (geo.size.width + 90))
                    }
                    .environment(\.layoutDirection, .leftToRight)
                    .mask { content }
                    .accessibilityHidden(true)
                }
            }
            .opacity(NameMotion.easeInOut((since - 0.42) / 0.4))
            .background {
                if let dust, since < 0.97 {
                    // The cloud is wider than the words.
                    Canvas { c, _ in
                        c.translateBy(x: WordDust.room, y: WordDust.room)
                        dust.draw(c, since, ink)
                    }
                    .padding(-WordDust.room)
                    .environment(\.layoutDirection, .leftToRight)
                    .accessibilityHidden(true)
                }
            }
    }
}

/// Grains with their place in the words and their place in the cloud.
private struct WordDust: Sendable {
    private struct Grain {
        let at, cloud: CGPoint
        let phase, late: CGFloat
    }

    static let room: CGFloat = 24
    private static let steps = 8
    private let grains: [Grain]
    private let middle: CGPoint

    /// Grains from all over the ink of the [drawn] words, [size] in points.
    init(_ drawn: CGImage, size: CGSize) {
        let w = drawn.width, h = drawn.height
        var pixels = [UInt8](repeating: 0, count: w * h)
        pixels.withUnsafeMutableBytes { bytes in
            CGContext(data: bytes.baseAddress, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w,
                      space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.alphaOnly.rawValue)?
                .draw(drawn, in: CGRect(x: 0, y: 0, width: w, height: h))
        }
        let inked = pixels.indices.filter { pixels[$0] > 140 }
        let scale = size.width / CGFloat(w)
        middle = CGPoint(x: size.width / 2, y: size.height / 2)
        grains = inked.isEmpty ? [] : (0..<1500).map { _ in
            let at = inked.randomElement()!
            let angle = CGFloat.random(in: 0..<2 * .pi)
            let out = sqrt(CGFloat.random(in: 0...1)) * (0.93 + 0.07 * sin(angle * 3 + 1))
            return Grain(
                at: CGPoint(x: (CGFloat(at % w) + .random(in: 0...1)) * scale, y: (CGFloat(at / w) + .random(in: 0...1)) * scale),
                cloud: CGPoint(x: size.width * (0.5 + cos(angle) * out * 0.46), y: size.height * (0.5 + sin(angle) * out * 0.48)),
                phase: .random(in: 0..<2 * .pi), late: .random(in: 0...0.14)
            )
        }
    }

    func draw(_ context: GraphicsContext, _ since: CGFloat, _ color: Color) {
        let fading = 1 - NameMotion.easeInOut((since - 0.62) / 0.35)
        // Drawn in lots of one strength each, the odd grains a little larger.
        var lots = [Path](repeating: Path(), count: Self.steps)
        for (i, grain) in grains.enumerated() {
            let far = hypot(grain.cloud.x - middle.x, grain.cloud.y - middle.y)
            let k = NameMotion.easeInOut((since - 0.06 - grain.late - far / 900) / 0.55)
            let dx = grain.at.x - grain.cloud.x, dy = grain.at.y - grain.cloud.y
            let length = max(hypot(dx, dy), 1), arc = sin(k * .pi) * 14
            let strength = ((0.35 + 0.65 * abs(sin(since * 4 + grain.phase))) * (1 - k) + 0.95 * k) * fading
            if strength < 0.04 { continue }
            let r = i % 2 == 0 ? 0.55 : 0.8
            let at = CGPoint(x: grain.cloud.x + dx * k - dy / length * arc, y: grain.cloud.y + dy * k + dx / length * arc)
            lots[min(Int(strength * CGFloat(Self.steps)), Self.steps - 1)].addEllipse(in: CGRect(x: at.x - r, y: at.y - r, width: 2 * r, height: 2 * r))
        }
        for (i, lot) in lots.enumerated() where !lot.isEmpty {
            context.fill(lot, with: .color(color.opacity((Double(i) + 0.5) / Double(Self.steps))))
        }
    }
}
