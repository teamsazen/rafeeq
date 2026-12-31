import RafeeqCore
import SwiftUI

/// The time left until Ramadan, Eid or another Islamic day, or the greeting once it has begun: a
/// small night at the foot of the prayer card, its seconds rolling, a crescent glowing at the end.
/// A tap opens the Islamic calendar, or Ramadan's.
struct HomeCountdownFoot: View {
    let state: Countdown.State
    /// False when the clock jumps (back on Home after a while): the time is then set at once.
    let ticked: Bool
    @Environment(Navigator.self) private var nav
    @Environment(\.accessibilityReduceMotion) private var still
    @Environment(\.appLanguage) private var language
    @ScaledMetric(relativeTo: .title2) private var figure: CGFloat = 23

    var body: some View {
        Button { nav.push(state.occasion.kind == .ramadan ? .ramadan : .hijriCalendar) } label: {
            HStack(spacing: 0) {
                if let left = state.leftMillis {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(tr("timeUntilPrayer", tr(state.nameKey)))
                            .homeFont(13, urdu: 14, .semibold, relativeTo: .footnote)
                            .foregroundStyle(HomeStyle.cream.opacity(0.76))
                        remaining(left / 1000)
                    }
                } else {
                    Text(tr(state.greetingKey))
                        .settingsFont(.title2)
                        .bold()
                        .foregroundStyle(HomeStyle.gold)
                }
                Spacer(minLength: 96)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .padding(.horizontal, 16)
            .padding(.vertical, 6)
            .frame(minHeight: 56)
            .overlay(alignment: .trailing) { HomeMoon().frame(width: 90, height: 56) }
            .background(HomeStyle.night)
            .clipped()
            .contentShape(.rect)
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(.plain)
    }

    private func remaining(_ seconds: Int) -> some View {
        let days = seconds / 86_400
        let clock = String(format: "%02d:%02d:%02d", seconds % 86_400 / 3_600, seconds % 3_600 / 60, seconds % 60)
        let rolls = ticked && !still
        return HStack(alignment: .firstTextBaseline, spacing: 0) {
            if days > 0 {
                Text(verbatim: String(days))
                    .foregroundStyle(HomeStyle.gold)
                    .contentTransition(rolls ? .numericText(countsDown: true) : .identity)
                Text(tr(days == 1 ? "homeDay" : "homeDays"))
                    .homeFont(15, urdu: 20, .semibold, relativeTo: .subheadline)
                    .foregroundStyle(HomeStyle.gold)
                    // Nastaleeq hangs under the line: raised to the middle of the figures.
                    .offset(y: language == .urdu ? -3 : 0)
                    .padding(.leading, 3)
                    .padding(.trailing, 8)
            }
            Text(verbatim: clock)
                .foregroundStyle(HomeStyle.cream)
                .contentTransition(rolls ? .numericText(countsDown: true) : .identity)
        }
        .font(.system(size: figure, weight: .bold))
        .monospacedDigit()
        .tracking(-0.4)
        .animation(rolls ? .snappy(duration: 0.32, extraBounce: 0.12) : nil, value: seconds)
        .frame(height: figure + 5)
    }
}

extension Countdown.State {
    /// The occasion's name, for "Time until Ramadan".
    var nameKey: String {
        switch occasion.kind {
        case .newYear: "islamicNewYear"
        case .ashura: "ashura"
        case .rabiulAwwal: "rabiulAwwal12"
        case .shabeBarat: "shabeBarat"
        case .ramadan: "ramadan"
        case .eidUlFitr: "eidUlFitr"
        case .arafah: "dayOfArafah"
        case .eidUlAdha: "eidUlAdha"
        }
    }

    /// What it says once the day has begun.
    var greetingKey: String {
        switch occasion.kind {
        case .ramadan: "greetRamadan"
        case .eidUlFitr, .eidUlAdha: "greetEid"
        default: nameKey
        }
    }
}

/// The countdown's crescent, its glow breathing slowly, and three small stars that twinkle in turn.
private struct HomeMoon: View {
    var body: some View {
        ZStack {
            Circle()
                .fill(RadialGradient(colors: [HomeStyle.gold.opacity(0.42), .clear], center: .center, startRadius: 0, endRadius: 36))
                .frame(width: 72, height: 72)
                .modifier(Breath(seconds: 2.8, scale: 0.92...1.12, opacity: 0.6...1))
                .position(x: 58, y: 28)
            Image(.homeMoon)
                .position(x: 59, y: 27)
            star(x: 24, y: 16, size: 2, seconds: 1.9)
            star(x: 32, y: 40, size: 1.6, seconds: 2.6)
            star(x: 80, y: 14, size: 2, seconds: 1.4)
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
        .allowsHitTesting(false)
    }

    private func star(x: CGFloat, y: CGFloat, size: CGFloat, seconds: Double) -> some View {
        Circle()
            .fill(.white)
            .frame(width: size, height: size)
            .modifier(Breath(seconds: seconds, scale: 1...1, opacity: 0.2...0.95))
            .position(x: x, y: y)
    }
}

/// Swells and fades back, over and over; at rest with Reduce Motion on.
private struct Breath: ViewModifier {
    let seconds: Double
    let scale: ClosedRange<CGFloat>
    let opacity: ClosedRange<Double>
    @Environment(\.accessibilityReduceMotion) private var still

    func body(content: Content) -> some View {
        if still {
            content.opacity((opacity.lowerBound + opacity.upperBound) / 2)
        } else {
            content.phaseAnimator([false, true]) { view, full in
                view.scaleEffect(full ? scale.upperBound : scale.lowerBound).opacity(full ? opacity.upperBound : opacity.lowerBound)
            } animation: { _ in .easeInOut(duration: seconds) }
        }
    }
}
