import RafeeqCore
import SwiftUI

/// All the days of a Ramadan with their times, those that are over fainter while it is on, and the
/// odd nights of the last ten starred.
struct RamadanDays: View {
    let days: [RamadanMonth.Day]
    let chosen: Int
    /// Today, while this Ramadan is on.
    let today: LocalDate?
    let motion: RamadanMotion
    let choose: (Int) -> Void
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p
    @ScaledMetric(relativeTo: .callout) private var timeWide: CGFloat = 64
    @ScaledMetric(relativeTo: .callout) private var numberWide: CGFloat = 32
    @ScaledMetric(relativeTo: .callout) private var figures: CGFloat = 16

    var body: some View {
        let dates = DateWords(language)
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                Text(tr("filmDay"))
                Spacer(minLength: 0)
                Text(tr("suhoor")).frame(width: timeWide, alignment: .trailing)
                Text(tr("iftar")).frame(width: timeWide, alignment: .trailing)
            }
            .homeFont(13, urdu: 15, relativeTo: .footnote)
            .foregroundStyle(Color.secondary)
            .padding(EdgeInsets(top: 12, leading: 22, bottom: 5, trailing: 22))
            .accessibilityHidden(true)
            // The first of them follow the card in; the rest come as they are reached.
            ForEach(days) { day in
                Rising(motion: motion, wait: 0.5 + 0.06 * Double(min(day.id, 11))) { come in row(day, dates, come) }
            }
            HStack(spacing: 8) {
                NightStar()
                Text(tr("ramadanOddNights")).homeFont(14, urdu: 15, relativeTo: .footnote).foregroundStyle(Color.secondary)
                Spacer(minLength: 0)
            }
            .padding(EdgeInsets(top: 9, leading: 22, bottom: 15, trailing: 22))
        }
        .homeCard()
    }

    private func row(_ day: RamadanMonth.Day, _ dates: DateWords, _ come: Bool) -> some View {
        let on = day.id == chosen
        return Button { choose(day.id) } label: {
            HStack(spacing: 0) {
                Text(verbatim: localNumber(day.id)).fontWeight(.bold).foregroundStyle(p.accent).frame(width: numberWide, alignment: .leading)
                HStack(spacing: 8) {
                    Text(verbatim: dates.short(day.date)).homeFont(16, urdu: 17, on ? .semibold : .regular, relativeTo: .callout).minimumScaleFactor(0.75)
                    if day.afterOddNight { NightStar().rotationEffect(.degrees(come ? 0 : -180)).scaleEffect(come ? 1 : 0.01) }
                }
                Spacer(minLength: 0)
                time(day.suhoor)
                time(day.iftar)
            }
            .font(.system(size: figures, weight: .medium))
            .monospacedDigit()
            .lineLimit(1)
            .foregroundStyle(Color.primary)
            .opacity(!on && today.map { day.date.epochDay < $0.epochDay } ?? false ? 0.5 : 1)
            .padding(.horizontal, 14)
            .frame(minHeight: 44)
            .background(p.accent.opacity(on ? 0.12 : 0), in: .rect(cornerRadius: 14, style: .continuous))
            .contentShape(.rect)
        }
        .buttonStyle(HomePress(scale: 0.985))
        .padding(.horizontal, 8)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func time(_ at: LocalDateTime?) -> some View {
        Text(verbatim: at.map { String($0.written.prefix(5)) } ?? "–").frame(width: timeWide, alignment: .trailing)
    }
}

/// The eight pointed star of an odd night of the last ten.
private struct NightStar: View {
    var body: some View {
        Path { p in
            p.addLines((0..<16).map { i in
                let a = Double(i) * .pi / 8 - .pi / 2, r = i % 2 == 0 ? 6 : 4.14
                return CGPoint(x: 6 + r * cos(a), y: 6 + r * sin(a))
            })
            p.closeSubpath()
        }
        .fill(Color(hex: 0xD2A650))
        .frame(width: 12, height: 12)
        .accessibilityHidden(true)
    }
}
