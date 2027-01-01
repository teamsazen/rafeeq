import Foundation

/// What the beads are cut from; the raw value is how the choice is kept.
nonisolated enum BeadStone: String, CaseIterable, Identifiable, Sendable {
    case amber, jade, lapis, carnelian, turquoise, tiger, rose, pearl, onyx, olive

    var id: Self { self }
    var nameKey: String { "bead_\(rawValue)" }

    /// The page's own light takes a little of the stone's colour.
    var tint: UInt32 {
        switch self {
        case .amber: 0xD98A1C
        case .jade: 0x3C8F68
        case .lapis: 0x2E4FB8
        case .carnelian: 0xB5391F
        case .turquoise: 0x2BA3A2
        case .tiger: 0xA8691F
        case .rose: 0xD98399
        case .pearl: 0xB9A98C
        case .onyx: 0x5A5A66
        case .olive: 0xA57B42
        }
    }
}
