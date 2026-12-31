import Foundation
import RafeeqCore

/// Gregorian dates in words, in the app's language and always with the digits 0 to 9.
@MainActor
struct DateWords {
    private let formatter = DateFormatter()
    private let rtl: Bool

    init(_ language: AppLanguage) {
        rtl = language.rtl
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.timeZone = .gmt
        // Urdu's own digits are not used in the app.
        formatter.locale = Locale(identifier: "\(language.code)@numbers=latn")
    }

    /// "Monday 8 February".
    func weekday(_ date: LocalDate) -> String { write(date, "EEEE d MMMM") }
    /// "Mon 8 Feb".
    func short(_ date: LocalDate) -> String { write(date, rtl ? "EEEE d MMM" : "EEE d MMM") }
    /// "8 February – 8 March 2027".
    func span(_ from: LocalDate, _ to: LocalDate) -> String { "\(write(from, "d MMMM")) – \(write(to, "d MMMM yyyy"))" }

    private func write(_ date: LocalDate, _ pattern: String) -> String {
        formatter.dateFormat = pattern
        return formatter.string(from: Date(timeIntervalSince1970: Double(date.epochDay) * 86_400))
    }
}
