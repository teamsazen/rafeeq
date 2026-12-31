import RafeeqCore
import SwiftUI

/// A day: its Hijri date, the Gregorian one, and that night's moon. The chosen day stands in the
/// night's colour, a main day of the year is tinted, and today is ringed in the app's colour.
struct CalendarDayCell: View {
    let day: Int
    let date: LocalDate?
    let special: Bool
    let today: Bool
    let selected: Bool
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        let night = Color(hex: p.dark ? 0x34457F : 0x25346A)
        let event = p.dark ? Color(hex: 0x3A2F16) : Color(hex: PictureCardArt.quran.light)
        let ink: Color = selected ? .white : today ? p.accent : .primary
        Button(action: action) {
            VStack(spacing: 0) {
                Text(localNumber(day))
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(ink)
                Text(verbatim: date.map { String($0.day) } ?? "")
                    .font(.system(size: 12))
                    .foregroundStyle(ink.opacity(0.62))
                if let date {
                    SmallMoon(phase: moonPhase(date),
                              dark: selected ? .white.opacity(0.25) : p.dark ? .white.opacity(0.14) : Color(hex: 0xDFE1E8),
                              lit: Color(hex: selected || p.dark ? 0xFFE9AE : 0xC8A24A))
                        .frame(width: 12, height: 12)
                        .padding(.top, 3)
                }
            }
            .monospacedDigit()
            .padding(.top, 5)
            .padding(.bottom, 6)
            .frame(maxWidth: .infinity)
            .background(selected ? night : special ? event : .clear, in: .rect(cornerRadius: 15, style: .continuous))
            .overlay {
                if today && !selected { RoundedRectangle(cornerRadius: 15, style: .continuous).strokeBorder(p.accent, lineWidth: 1.5) }
            }
            .contentShape(.rect)
        }
        .buttonStyle(HomePress(scale: 0.94))
        .animation(.smooth(duration: 0.2), value: selected)
        .haptic(.selection, trigger: selected) { _, now in now }
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// A night's moon, small under its day.
struct SmallMoon: View {
    let phase: Double
    let dark: Color
    let lit: Color

    var body: some View {
        Canvas { c, size in
            let mid = CGPoint(x: size.width / 2, y: size.height / 2)
            c.fill(Path(circle: mid, size.width / 2), with: .color(dark))
            c.fill(.lit(mid, size.width / 2, phase), with: .color(lit))
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }
}
