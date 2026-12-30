import RafeeqCore
import SwiftUI

/// Looking out: the mosque round you turns with the phone, and the Kaaba stands among its rows
/// in its real direction, so it comes into view as you turn to it. Above it, how far to
/// turn and which way; on the Qibla the Kaaba stands in the middle, lit. By day in the light theme,
/// by night in the dark one.
struct QiblaView: View {
    let location: UserLocation
    let heading: Double
    let bearing: Double
    let facing: Bool
    /// The heading, counted on past 360 and below 0, so going over North never swings the view round.
    @State private var turned: Double?
    @Environment(\.palette) private var p

    var body: some View {
        let off = gap(heading, bearing)
        GeometryReader { geo in
            // On a short phone the sky gives way first.
            let horizon = max(geo.size.height - 230, geo.size.height * 0.56)
            VStack(spacing: 0) {
                ZStack(alignment: .top) {
                    QiblaScene(heading: turned ?? heading, bearing: bearing, facing: facing, size: CGSize(width: geo.size.width, height: horizon + 80), horizon: horizon)
                        .animation(.interactiveSpring(response: 0.22, dampingFraction: 0.95), value: turned)
                    QiblaReading(off: off, facing: facing, tall: horizon > 340, ink: p.dark ? .white : Color(hex: 0x0A3F3B))
                        .padding(.top, horizon > 340 ? 22 : 10)
                }
                .frame(height: horizon + 80)
                Spacer(minLength: 0)
                Divider().padding(.horizontal, 24)
                Spacer(minLength: 0)
                QiblaFacts(location: location, bearing: bearing)
                    .padding(.horizontal, 20)
                Spacer(minLength: 0)
            }
        }
        .homeCard(28)
        .onChange(of: heading, initial: true) { _, now in
            let last = turned ?? now
            turned = last + gap(last, now)
        }
    }
}

/// How far to turn and which way, large; a tick on the Qibla.
struct QiblaReading: View {
    let off: Double
    let facing: Bool
    let tall: Bool
    let ink: Color
    @Environment(\.palette) private var p
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        let left = off < 0
        let degrees = Int(abs(off).rounded())
        VStack(spacing: tall ? 4 : 2) {
            ZStack {
                if facing {
                    Image(systemName: "checkmark")
                        .font(.system(size: tall ? 30 : 25, weight: .bold))
                        .foregroundStyle(p.checkForeground)
                        .frame(width: tall ? 66 : 54, height: tall ? 66 : 54)
                        .background(p.accent, in: .circle)
                        .transition(still ? .opacity : .scale(scale: 0.4).combined(with: .opacity))
                } else {
                    HStack(spacing: 14) {
                        if left { arrow("arrow.left") }
                        Text(verbatim: "\(degrees)°")
                            .font(.system(size: tall ? 76 : 60, weight: .bold))
                            .tracking(-2)
                            .monospacedDigit()
                        if !left { arrow("arrow.right") }
                    }
                    .transition(.opacity)
                }
            }
            .frame(height: tall ? 86 : 66)
            Text(tr(facing ? "qiblaFacing" : left ? "qiblaTurnLeftShort" : "qiblaTurnRightShort"))
                .homeFont(24, urdu: 29, .semibold, relativeTo: .title2)
                .contentTransition(.opacity)
        }
        .foregroundStyle(ink)
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .padding(.horizontal, 16)
        .animation(.spring(response: 0.4, dampingFraction: 0.62), value: facing)
        .animation(still ? nil : .snappy(duration: 0.25), value: left)
        // Left is left in Urdu too.
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(facing ? tr("qiblaFacing") : tr(left ? "qiblaTurnLeft" : "qiblaTurnRight", localNumber(degrees)))
        .accessibilityAddTraits(.updatesFrequently)
    }

    private func arrow(_ name: String) -> some View {
        Image(systemName: name)
            .font(.system(size: tall ? 42 : 34, weight: .bold))
            .transition(.opacity)
    }
}
