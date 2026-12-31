import SwiftUI

/// What stands in a PictureCard's corner, one of Explore's pictures or a large symbol, and the
/// card's colour, as the Android app's PictureCardArt.
enum PictureCardArt {
    case mosque, bell, quran, place, rug, water

    var light: UInt32 {
        switch self {
        case .mosque: 0xFDE3CC
        case .bell, .rug: 0xF9DEDB
        case .quran: 0xFFEFC9
        case .place, .water: 0xD8EFF3
        }
    }

    var deep: UInt32 {
        switch self {
        case .mosque: 0xE0823A
        case .bell, .rug: 0xB5433C
        case .quran: 0xC8952B
        case .place, .water: 0x1D7F93
        }
    }

    /// The colour a card fades into: its light one, or in the dark a deep shade of it.
    func tint(_ dark: Bool) -> Color { dark ? Color(hex: deep).mix(.black, 0.45) : Color(hex: light) }
    /// An icon in the colour, on the card or a tile of it.
    func ink(_ dark: Bool) -> Color { dark ? Color(hex: deep).mix(.white, 0.45) : Color(hex: deep) }
}

/// A card in its own colour, white fading into it as Explore's do, with a name, a line under it
/// and a picture leaving its corner.
struct PictureCard: View {
    let title: String
    let subtitle: String
    let art: PictureCardArt
    var height: CGFloat = 116
    let action: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.layoutDirection) private var direction
    @ScaledMetric(relativeTo: .callout) private var scale: CGFloat = 1

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .homeFont(16, urdu: 19, .semibold, relativeTo: .callout)
                    .foregroundStyle(Color.primary)
                Text(subtitle)
                    .homeFont(14, urdu: 15, relativeTo: .footnote)
                    .foregroundStyle(Color.secondary)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.75)
            .padding(.leading, 16)
            .padding(.trailing, 12)
            .padding(.top, 13)
            .frame(maxWidth: .infinity, minHeight: height * min(max(scale, 1), 1.4), maxHeight: height * min(max(scale, 1), 1.4), alignment: .topLeading)
            .background(alignment: .bottomTrailing) { picture.accessibilityHidden(true) }
            .background(LinearGradient(stops: [.init(color: art.tint(p.dark).opacity(0), location: 0.3), .init(color: art.tint(p.dark), location: 1)], startPoint: .top, endPoint: .bottom))
            .homeCard()
        }
        .buttonStyle(HomePress(scale: 0.96))
    }

    @ViewBuilder private var picture: some View {
        let rtl = direction == .rightToLeft
        switch art {
        case .mosque: drawn(.exploreMosque, x: rtl ? 50 : 16, y: 16)
        case .quran: drawn(.exploreQuran, x: rtl ? 29 : 24, y: 36)
        case .rug: drawn(.exploreRug, x: 10, y: 34)
        case .bell: symbol("bell.fill").rotationEffect(.degrees(rtl ? 10 : -10)).offset(x: -8, y: 12)
        case .place: symbol("mappin.circle.fill").offset(x: -6, y: 14)
        case .water: WaterDrops().frame(width: 92, height: 78).offset(y: 8)
        }
    }

    /// One of Explore's pictures, placed as it is there.
    private func drawn(_ image: ImageResource, x: CGFloat, y: CGFloat) -> some View {
        Image(image).offset(x: x, y: y)
    }

    private func symbol(_ name: String) -> some View {
        Image(systemName: name).font(.system(size: 60)).foregroundStyle(Color(hex: art.deep))
    }
}

/// Three drops of water, for wudu.
struct WaterDrops: View {
    var body: some View {
        Canvas { c, size in
            let mid = CGPoint(x: size.width / 2, y: size.height / 2)
            c.drop(CGPoint(x: mid.x - 4, y: mid.y + 4), 1.5, Color(hex: 0x1D7F93))
            c.drop(CGPoint(x: mid.x + 26, y: mid.y + 14), 0.8, Color(hex: 0x5DB4C6))
            c.drop(CGPoint(x: mid.x - 32, y: mid.y + 18), 0.6, Color(hex: 0x8FD0DD))
        }
    }
}

extension GraphicsContext {
    /// A drop of water about [at], 46 high at a [scale] of 1.
    func drop(_ at: CGPoint, _ scale: CGFloat, _ color: Color) {
        var c = self
        c.translateBy(x: at.x, y: at.y)
        c.scaleBy(x: scale, y: scale)
        var path = Path()
        path.move(to: CGPoint(x: 0, y: -22))
        path.addCurve(to: CGPoint(x: 15, y: 9), control1: CGPoint(x: 9, y: -8), control2: CGPoint(x: 15, y: 0))
        path.addCurve(to: CGPoint(x: 0, y: 24), control1: CGPoint(x: 15, y: 17.3), control2: CGPoint(x: 8.3, y: 24))
        path.addCurve(to: CGPoint(x: -15, y: 9), control1: CGPoint(x: -8.3, y: 24), control2: CGPoint(x: -15, y: 17.3))
        path.addCurve(to: CGPoint(x: 0, y: -22), control1: CGPoint(x: -15, y: 0), control2: CGPoint(x: -9, y: -8))
        path.closeSubpath()
        c.fill(path, with: .color(color))
    }
}

extension View {
    /// A card that is a list's row: the list's own ground and margins taken away, so it draws itself.
    func cardRow(bottom: CGFloat = 0) -> some View {
        listRowInsets(EdgeInsets(top: 0, leading: 0, bottom: bottom, trailing: 0))
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
    }
}
