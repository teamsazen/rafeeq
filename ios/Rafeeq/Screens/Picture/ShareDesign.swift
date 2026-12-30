import CoreGraphics

/// The ayah picture's designs. Each has a light and a dark face, and is drawn anew for every shape.
enum ShareDesign: String, CaseIterable, Identifiable, Sendable {
    case safha, jali, mehrab, zellige, sona, multani, ajrak, raat, shamsa, saada

    var id: String { rawValue }
    /// Its name's key in the strings: "designSafha".
    var title: String { "design" + rawValue.prefix(1).uppercased() + rawValue.dropFirst() }
}

/// Where a design leaves room for the words, and their colours. The shortest side of a picture is
/// 360 units.
struct ShareLayout {
    let ink: CGColor
    /// The translation and the foot.
    let quiet: CGColor
    let name: CGColor
    /// The surah's name: its top, its height and the most it may be wide.
    let nameTop: CGFloat
    let nameSize: CGFloat
    let nameRoom: CGFloat
    /// The room for the ayah, and its top once there is no name above it.
    let top: CGFloat
    let bareTop: CGFloat
    let side: CGFloat
    let bottom: CGFloat
    /// How far in the foot stands.
    let footSide: CGFloat
    let footBottom: CGFloat
    /// The name is written in gold rather than in [name].
    let gilded: Bool
}

let shareGold = 0xD2A650, sharePaleGold = 0xE3BE72

func shareColor(_ rgb: Int, _ alpha: CGFloat = 1) -> CGColor {
    CGColor(srgbRed: CGFloat((rgb >> 16) & 0xFF) / 255, green: CGFloat((rgb >> 8) & 0xFF) / 255, blue: CGFloat(rgb & 0xFF) / 255, alpha: alpha)
}

/// A picture's measures that both its ground and its words go by.
struct ShareMeasures {
    let w: CGFloat, h: CGFloat
    let named: Bool

    /// From [square] for a square or a wide picture to [tall] for a 9:16 one.
    func by(_ tall: CGFloat, _ square: CGFloat) -> CGFloat { square + (tall - square) * min(max((h / w - 1) / 0.7778, 0), 1) }

    /// The tiles of the width that come nearest to [size].
    func tiles(_ size: CGFloat) -> Int { Int((w / size).rounded()) }

    var zelligeEdge: CGFloat { w / CGFloat(tiles(36)) }
    var zelligeTop: CGFloat { h > w * 1.2 ? zelligeEdge - 2 : 14 }
    var zelligeSign: CGFloat { by(78, 56) }
    var archTop: CGFloat { by(92, 22) }
    var ajrakEdge: CGFloat { w / CGFloat(tiles(51.4)) * 0.96 }
    var shamsaMiddle: CGFloat { by(132, 46) }
    var shamsaRadius: CGFloat { by(92, 66) }
    var multaniTop: CGFloat { named ? by(120, 78) : by(76, 60) }
}

extension ShareDesign {
    func layout(_ m: ShareMeasures, dark: Bool) -> ShareLayout {
        let w = m.w
        func by(_ tall: CGFloat, _ square: CGFloat) -> CGFloat { m.by(tall, square) }
        func pick(_ day: Int, _ night: Int) -> CGColor { shareColor(dark ? night : day) }
        // Without the name the ayah has its room too.
        func open(
            _ ink: CGColor, _ quiet: CGColor, _ name: CGColor, nameTop: CGFloat, nameSize: CGFloat, top: CGFloat, side: CGFloat, bottom: CGFloat,
            footSide: CGFloat, footBottom: CGFloat, gilded: Bool = false, bareTop: CGFloat? = nil, nameRoom: CGFloat? = nil
        ) -> ShareLayout {
            ShareLayout(ink: ink, quiet: quiet, name: name, nameTop: nameTop, nameSize: nameSize, nameRoom: nameRoom ?? w - 2 * side, top: top,
                        bareTop: bareTop ?? max(side, top - 56), side: side, bottom: bottom, footSide: footSide, footBottom: footBottom, gilded: gilded)
        }
        switch self {
        case .safha:
            return open(pick(0x0A3F3B, 0xF6EEDC), pick(0x5B4A2E, 0xCFC7B2), pick(0x0A4A45, sharePaleGold), nameTop: by(72, 42), nameSize: by(92, 62),
                        top: by(172, 102), side: 42, bottom: 62, footSide: 42, footBottom: 41)
        case .jali:
            return open(pick(0x3B2611, 0xFFF1D2), pick(0x5A3D1E, 0xDCD3BF), pick(0x3B2611, 0xFFF1D2), nameTop: by(80, 26), nameSize: by(92, 64),
                        top: by(190, 88), side: 28, bottom: 46, footSide: 20, footBottom: 18)
        case .mehrab:
            let arch = m.archTop, top = arch + by(178, 104)
            return open(pick(0x0A3F3B, 0xFBF0D6), pick(0x5B4A2E, 0xCDC5B0), pick(0x8A5A14, sharePaleGold), nameTop: arch + by(84, 52), nameSize: by(84, 54),
                        top: top, side: 42, bottom: 60, footSide: 44, footBottom: 42, bareTop: top - 34, nameRoom: w * 0.5)
        case .zellige:
            let edge = m.zelligeEdge
            return open(pick(0x14354D, 0xF7F1E2), pick(0x47606F, 0xC2CBD0), shareColor(0xFFF6DF), nameTop: m.zelligeTop + 4, nameSize: by(62, 46),
                        top: m.zelligeTop + m.zelligeSign + 6, side: edge + 14, bottom: edge + 30, footSide: edge + 15, footBottom: edge + 12,
                        bareTop: edge + 16, nameRoom: by(150, 134))
        case .sona:
            return open(shareColor(0xFFF4DA), shareColor(0xD8CBAE), shareColor(sharePaleGold), nameTop: by(82, 26), nameSize: by(96, 70),
                        top: by(200, 96), side: 30, bottom: 48, footSide: 22, footBottom: 18, gilded: true)
        case .multani:
            let top = m.multaniTop + 8
            return open(pick(0x0F2F70, 0xF2F7FF), pick(0x3F5688, 0xB9C7E2), shareColor(0xFFFFFF), nameTop: by(28, 14), nameSize: by(80, 58),
                        top: top, side: 45, bottom: 62, footSide: 47, footBottom: 44, bareTop: top, nameRoom: w - 170)
        case .ajrak:
            let edge = m.ajrakEdge
            return open(shareColor(0xFFF6E8), shareColor(0xD9D3DC), shareColor(0xFFF6E8), nameTop: edge + by(26, 11), nameSize: by(80, 48),
                        top: edge + by(120, 62), side: edge + 13, bottom: edge + 30, footSide: edge + 14, footBottom: edge + 13)
        case .raat:
            // The moon stands beside the name in a square.
            let top = by(200, 84)
            return open(shareColor(0xFFF8E6), shareColor(0xC9D2EA), shareColor(0xF6E6BA), nameTop: by(92, 20), nameSize: by(92, 64),
                        top: top, side: 26, bottom: 92, footSide: 18, footBottom: 10, bareTop: top, nameRoom: w - by(60, 190))
        case .shamsa:
            let top = m.shamsaMiddle + m.shamsaRadius * 1.36 + by(34, 4)
            return open(shareColor(0xFFF6DF), shareColor(0xCBD3EA), shareColor(0xFBE7B2), nameTop: m.shamsaMiddle - by(34, 22), nameSize: by(68, 46),
                        top: top, side: 28, bottom: 44, footSide: 20, footBottom: 17, bareTop: top, nameRoom: m.shamsaRadius * 1.5)
        case .saada:
            return open(pick(0x1C2A28, 0xF4F0E6), pick(0x66706C, 0xB8B8B0), pick(0x0A4A45, sharePaleGold), nameTop: by(90, 30), nameSize: by(96, 70),
                        top: by(205, 100), side: 30, bottom: 46, footSide: 20, footBottom: 18)
        }
    }
}
