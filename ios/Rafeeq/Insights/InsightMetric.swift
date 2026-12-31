import SwiftUI

/// What Insights measures over time: time in the app, listening to the Quran (open or not),
/// and reading it in the reader.
enum InsightMetric: String, CaseIterable, Identifiable {
    case app, listening, reading

    var id: String { rawValue }

    var titleKey: String {
        switch self {
        case .app: "insightsApp"
        case .listening: "insightsListening"
        case .reading: "insightsReading"
        }
    }

    var symbol: String {
        switch self {
        case .app: "iphone"
        case .listening: "headphones"
        case .reading: "book.fill"
        }
    }

    /// Its ring's colour: deep green, soft green and gold.
    func color(_ dark: Bool) -> Color {
        switch self {
        case .app: Color(hex: dark ? 0x2F9A90 : 0x0F6460)
        case .listening: Color(hex: dark ? 0x9CC9BB : 0x86B3A6)
        case .reading: Color(hex: dark ? 0xE0C486 : 0xD8BA78)
        }
    }

    /// The same, deep enough for an icon on its light tile.
    func ink(_ dark: Bool) -> Color {
        if dark { return color(true) }
        return switch self {
        case .app: Color(hex: 0x0F6460)
        case .listening: Color(hex: 0x4C8576)
        case .reading: Color(hex: 0xA17D2E)
        }
    }
}
