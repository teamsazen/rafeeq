import RafeeqCore
import SwiftUI

/// A day of Ramadan from suhoor to iftar: the night's moon, the two times, and the sun between
/// them, today's where it is now. As the page goes up the sun goes on to iftar, and the sky with it.
struct RamadanDayCard: View {
    let day: RamadanMonth.Day
    let now: LocalDateTime
    let motion: RamadanMotion
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        let phase = seenPhase(moonPhase(day.date)), gone = day.gone(now)
        // Where the sun is: today's place, from which it goes on.
        let along = gone + (1 - gone) * motion.passed, breaking = motion.passed > 0.5
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: language.rtl ? 7 : 2) {
                Text(verbatim: "\(localNumber(day.id)) \(hijriMonth(RamadanMonth.month))").homeFont(23, urdu: 25, .bold, relativeTo: .title2)
                Text(verbatim: DateWords(language).weekday(day.date)).homeFont(15, urdu: 16, relativeTo: .subheadline).opacity(0.85)
            }
            .contentTransition(.opacity)
            .padding(.trailing, 64)
            if let suhoor = day.suhoor, let iftar = day.iftar, let length = day.length {
                HStack(alignment: .bottom, spacing: 0) {
                    time(tr("filmSuhoorEnds"), suhoor, lit: gone == 0 && !breaking, .leading)
                    SunWay(gone: along, laid: motion.open ? 1 : 0, rtl: language.rtl)
                        .frame(height: 54)
                        .animation(still ? nil : .smooth(duration: 0.7), value: gone)
                        .animation(still ? nil : .smooth(duration: 1).delay(0.75), value: motion.open)
                        .accessibilityHidden(true)
                    time(tr("iftar"), iftar, lit: gone > 0 || breaking, .trailing)
                }
                .padding(.top, 14)
                Text(verbatim: about(length))
                    .homeFont(14, urdu: 16, relativeTo: .footnote)
                    .opacity(0.85)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 12)
            } else {
                Button(action: LocationSheet.shared.show) {
                    HStack(spacing: 12) {
                        Image(systemName: "location.fill")
                        Text(tr("ramadanNoLocation")).homeFont(16, urdu: 17, .medium, relativeTo: .callout).lineLimit(nil).multilineTextAlignment(.leading)
                        Spacer(minLength: 0)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 13)
                    .background(.white.opacity(0.16), in: .rect(cornerRadius: 18, style: .continuous))
                }
                .buttonStyle(HomePress())
                .padding(.top, 14)
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.75)
        .foregroundStyle(.white)
        .padding(EdgeInsets(top: 17, leading: 20, bottom: 17, trailing: 20))
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(alignment: .topTrailing) {
            NightMoon(phase: phase, settled: phase)
                .frame(width: 100, height: 100)
                .offset(x: 8, y: -8)
                .animation(still ? nil : .smooth(duration: 0.5), value: phase)
                // Pale while the sun is up.
                .opacity(day.suhoor == nil ? 1 : 1 - 0.6 * sin(.pi * along))
                .scaleEffect(motion.open ? 1 : 0.6)
                .animation(still ? nil : .smooth(duration: 0.7).delay(0.6), value: motion.open)
                .accessibilityHidden(true)
        }
        .background { DaySky(at: day.suhoor == nil ? 0 : along) }
        .clipShape(.rect(cornerRadius: 28, style: .continuous))
        // It grows from its foot as the page opens and, its day over, steps back as it goes under the bar.
        .scaleEffect(motion.open ? 1 : 0.82, anchor: .bottom)
        .opacity(motion.open ? 1 : 0)
        .animation(still ? nil : .smooth(duration: 0.8).delay(0.35), value: motion.open)
        .scaleEffect(1 - 0.07 * motion.away, anchor: .bottom)
    }

    private func about(_ length: Int) -> String {
        let fast = tr("ramadanFast", localNumber(length / 60), localNumber(length % 60))
        guard let city = RafeeqCore.Settings.shared.location?.city, !city.isEmpty else { return fast }
        return "\(fast) · \(city)"
    }

    private func time(_ name: String, _ at: LocalDateTime, lit: Bool, _ side: HorizontalAlignment) -> some View {
        let parts = at.written.split(separator: " ")
        return VStack(alignment: side, spacing: language.rtl ? 5 : 0) {
            Text(name).homeFont(14, urdu: 17, .medium, relativeTo: .footnote)
            // A time is read from the left in Urdu too: its AM or PM stays after it.
            HStack(alignment: .firstTextBaseline, spacing: 3) {
                Text(verbatim: String(parts[0])).font(.system(size: 26, weight: .bold)).monospacedDigit().tracking(-0.7)
                if parts.count > 1 { Text(verbatim: String(parts[1])).font(.system(size: 12.5, weight: .bold)) }
            }
            .environment(\.layoutDirection, .leftToRight)
            .contentTransition(.opacity)
        }
        .fixedSize()
        .opacity(lit ? 1 : 0.66)
        .animation(still ? nil : .easeOut(duration: 0.3), value: lit)
        .accessibilityElement(children: .combine)
    }
}

extension LocalDateTime {
    /// "05:27 AM", or "17:43" with the 24 hour clock, without a mark of direction.
    @MainActor var written: String { formatTime(self, RafeeqCore.Settings.shared.timeFormat, rtl: false) }
}

extension RamadanMonth.Day {
    /// How much of its fast is over [now]; 0 on another day.
    func gone(_ now: LocalDateTime) -> Double {
        guard date == now.date, let suhoor, let length, length > 0 else { return 0 }
        return min(max(Double(now.epochMillis() - suhoor.epochMillis()) / 60_000 / Double(length), 0), 1)
    }
}

/// The page's bar once its own sky is gone: the card's sky, as it is by then.
struct RamadanBar: View {
    let day: RamadanMonth.Day
    let now: LocalDateTime
    let motion: RamadanMotion

    var body: some View {
        let gone = day.gone(now)
        DaySky(at: day.suhoor == nil ? 0 : gone + (1 - gone) * motion.passed)
    }
}

/// The card's sky from suhoor through noon to iftar; its writing is read on all of them.
private struct DaySky: View {
    let at: Double

    var body: some View {
        ZStack {
            sky(0x231650, 0x5E3580, 0xA85A7A)
            sky(0x17457E, 0x2C67A6, 0x3F78A8).opacity(min(1, at * 2))
            sky(0x2A1650, 0x8A3A5E, 0xB85C38).opacity(max(0, at * 2 - 1))
        }
    }

    private func sky(_ top: UInt32, _ middle: UInt32, _ foot: UInt32) -> some View {
        LinearGradient(colors: [Color(hex: top), Color(hex: middle), Color(hex: foot)], startPoint: .top, endPoint: .bottom)
    }
}

/// The night's moon, which turns from one phase to the next.
private struct NightMoon: View, @MainActor Animatable {
    var phase: Double
    /// Where it stops.
    let settled: Double
    var animatableData: Double {
        get { phase }
        set { phase = newValue }
    }

    var body: some View {
        Canvas { c, size in
            let at = CGPoint(x: size.width / 2, y: size.height / 2)
            c.moon(at, 22, phase, turning: phase != settled)
        }
    }
}

/// The sun's way from suhoor to iftar, [gone] of it behind; it is [laid] dot by dot.
private struct SunWay: View, @MainActor Animatable {
    var gone: Double, laid: Double
    let rtl: Bool
    /// The sun's light goes this far out of its place.
    private static let light: CGFloat = 20
    var animatableData: AnimatablePair<Double, Double> {
        get { AnimatablePair(gone, laid) }
        set { (gone, laid) = (newValue.first, newValue.second) }
    }

    var body: some View {
        Canvas { c, size in
            let gone = min(max(gone * laid, 0), 1)
            func at(_ t: Double) -> CGPoint {
                let x = Self.light + 18 + t * (size.width - 2 * Self.light - 36)
                return CGPoint(x: rtl ? size.width - x : x, y: Self.light + 40 - 34 * 4 * t * (1 - t))
            }
            // Those behind the sun stay lit.
            for i in 0...Int((18 * min(max(laid, 0), 1)).rounded()) {
                let t = Double(i) / 18
                c.fill(Path(circle: at(t), t < gone ? 1.5 : 1), with: .color(.white.opacity(t < gone ? 0.95 : 0.5)))
            }
            c.glow(at(gone), 19, Color(hex: 0xFFE7AE).opacity(0.75))
            c.fill(Path(circle: at(gone), 7.5), with: .color(Color(hex: 0xFFEFC4)))
        }
        .padding(-Self.light)
    }
}
