import RafeeqCore
import SwiftUI

/// A name's page, as the opening pages of an old Quran: cream paper inside a braid of green and
/// gold. The same card is on the name's screen and in the picture that is shared, so it carries
/// the app's logo and name.
struct NamePage: View {
    let item: AsmaName
    var corner: CGFloat = 32
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let tone = p.name
        let urdu = language == .urdu
        VStack(spacing: 0) {
            Text(numberTitle(item.number))
                .homeFont(14, urdu: 18, .semibold, relativeTo: .subheadline)
                .foregroundStyle(tone.label)
                .lineLimit(1)
            GeometryReader { geo in
                NameInk(name: item.name, largest: 150)
                    .fill(tone.ink)
                    .frame(height: geo.size.height * 0.56)
                    .frame(maxHeight: .infinity)
            }
            Text(item.transliteration)
                .font(.system(size: 28, weight: .bold))
                .foregroundStyle(tone.text)
                .lineLimit(2)
                .minimumScaleFactor(0.7)
                .fixedSize(horizontal: false, vertical: true)
            Text(item.meaning(urdu: urdu))
                .homeFont(18, urdu: 23, relativeTo: .body)
                .foregroundStyle(tone.text.opacity(0.74))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, urdu ? 8 : 3)
            if !urdu {
                Text(item.about)
                    .homeFont(14, urdu: 14, relativeTo: .subheadline)
                    .foregroundStyle(tone.text.opacity(0.6))
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 10)
            }
            // The app, in the corner its language reads from.
            HStack(spacing: 10) {
                AppLogo(size: 36, corner: 9)
                // The two lines together stand no taller than the icon.
                VStack(alignment: .leading, spacing: urdu ? 1 : 0) {
                    Text(tr("appTitle"))
                        .homeFont(15, urdu: 15, .bold, relativeTo: .headline)
                        .foregroundStyle(tone.text)
                    Text(tr("cardAppLine"))
                        .homeFont(12, urdu: 12, relativeTo: .caption)
                        .foregroundStyle(tone.text.opacity(0.6))
                }
                .lineLimit(1)
                .offset(y: urdu ? 1.5 : 0)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 20)
        }
        .multilineTextAlignment(.center)
        // Very large text would leave the name itself no room.
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .padding(.horizontal, 46)
        .padding(.top, 52)
        .padding(.bottom, 46)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { NameBraid(tone: tone) }
        .background(tone.paper)
        .clipShape(.rect(cornerRadius: corner, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

/// The braid round a page: two crossing waves of gold along a band, a dot in each loop and a star
/// at each corner.
private struct NameBraid: View {
    let tone: NameTone
    private let edge: CGFloat = 24
    private let band: CGFloat = 15

    var body: some View {
        Canvas { context, size in
            let frame = CGRect(origin: .zero, size: size).insetBy(dx: edge, dy: edge)
            guard frame.width > band, frame.height > band else { return }
            let gold = GraphicsContext.Shading.color(NameTone.gold)
            context.fill(Path(frame), with: .color(tone.tint))
            context.stroke(Path(frame), with: .color(tone.band), lineWidth: band)
            var waves = Path(), dots = Path()
            for y in [frame.minY, frame.maxY] { side(CGPoint(x: frame.minX, y: y), frame.width, down: false, &waves, &dots) }
            for x in [frame.minX, frame.maxX] { side(CGPoint(x: x, y: frame.minY), frame.height, down: true, &waves, &dots) }
            context.stroke(waves, with: gold, lineWidth: 1.2)
            context.fill(dots, with: gold)
            for (out, width) in [(band / 2, 1.2), (-band / 2, 1.2), (-band / 2 - 4, 0.6)] {
                context.stroke(Path(frame.insetBy(dx: -out, dy: -out)), with: gold, lineWidth: width)
            }
            let box = band * 1.24
            for at in [CGPoint(x: frame.minX, y: frame.minY), CGPoint(x: frame.maxX, y: frame.minY), CGPoint(x: frame.minX, y: frame.maxY), CGPoint(x: frame.maxX, y: frame.maxY)] {
                let corner = Path(CGRect(x: at.x - box / 2, y: at.y - box / 2, width: box, height: box))
                context.fill(corner, with: .color(tone.band))
                context.stroke(corner, with: gold, lineWidth: 1)
                context.fill(star.offsetBy(dx: at.x, dy: at.y), with: gold)
            }
        }
        .accessibilityHidden(true)
    }

    private func side(_ from: CGPoint, _ length: CGFloat, down: Bool, _ waves: inout Path, _ dots: inout Path) {
        let loops = max(1, Int((length / 26).rounded()))
        let step = length / CGFloat(loops)
        func at(_ along: CGFloat, _ off: CGFloat) -> CGPoint {
            down ? CGPoint(x: from.x + off, y: from.y + along) : CGPoint(x: from.x + along, y: from.y + off)
        }
        for phase in 0...1 {
            waves.move(to: from)
            for i in 0..<loops {
                let swing = band * 0.36 * 1.3 * ((i + phase) % 2 == 1 ? 1 : -1), n = CGFloat(i)
                waves.addCurve(to: at(step * (n + 1), 0), control1: at(step * (n + 0.32), swing), control2: at(step * (n + 0.68), swing))
            }
        }
        for i in 0..<loops {
            let dot = at(step * (CGFloat(i) + 0.5), 0)
            dots.addEllipse(in: CGRect(x: dot.x - 1.5, y: dot.y - 1.5, width: 3, height: 3))
        }
    }

    private var star: Path {
        let far = 6.5, near = 1.9
        return Path { path in
            path.addLines([
                CGPoint(x: 0, y: -far), CGPoint(x: near, y: -near), CGPoint(x: far, y: 0), CGPoint(x: near, y: near),
                CGPoint(x: 0, y: far), CGPoint(x: -near, y: near), CGPoint(x: -far, y: 0), CGPoint(x: -near, y: -near),
            ])
            path.closeSubpath()
        }
    }
}
