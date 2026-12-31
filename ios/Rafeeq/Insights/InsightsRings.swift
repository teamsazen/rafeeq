import SwiftUI

/// Today's three half rings, one within another, each full at its longest day so far and filling
/// as the page opens; [metric]'s time is in the middle, against yesterday's.
struct InsightsRings: View {
    let metric: InsightMetric
    @State private var insights = Insights.shared
    @State private var opened = false
    @Environment(\.palette) private var p
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        let now = insights.seconds(metric, on: .now)
        let before = insights.seconds(metric, on: Calendar.current.date(byAdding: .day, value: -1, to: .now) ?? .now)
        ZStack(alignment: .bottom) {
            ForEach(Array(InsightMetric.allCases.enumerated()), id: \.element) { i, each in
                let radius = 141 - CGFloat(i) * 26
                let share = Double(insights.seconds(each, on: .now)) / Double(max(insights.best(each), 1))
                let line = StrokeStyle(lineWidth: 19, lineCap: .round)
                ZStack {
                    HalfRing().stroke(each.color(p.dark).opacity(0.16), style: line)
                    // Drawn from the side the language reads from.
                    if share > 0 { HalfRing().trim(from: 0, to: opened || still ? share : 0.001).stroke(each.color(p.dark), style: line) }
                }
                .frame(width: radius * 2, height: radius)
                .padding(.bottom, 28)
            }
            VStack(spacing: 1) {
                Text(durationText(now))
                    .homeFont(32, urdu: 27, .bold, relativeTo: .largeTitle)
                    .monospacedDigit()
                    .contentTransition(.numericText())
                Text(before == 0 ? tr("homeToday") : changeText(now, before))
                    .homeFont(14, urdu: 16, relativeTo: .footnote)
                    .foregroundStyle(Color.secondary)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.6)
            .frame(width: 150)
            .padding(.bottom, 20)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 206, alignment: .bottom)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .animation(still ? nil : .timingCurve(0.23, 1, 0.32, 1, duration: 1.1).delay(0.15), value: opened)
        .onAppear { opened = true }
        .accessibilityElement(children: .combine)
    }
}

/// The upper half of a circle, from the leading side to the trailing one.
private struct HalfRing: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.addArc(center: CGPoint(x: rect.midX, y: rect.maxY), radius: rect.width / 2, startAngle: .degrees(180), endAngle: .degrees(360), clockwise: false)
        return path
    }

    var layoutDirectionBehavior: LayoutDirectionBehavior { .mirrors }
}

/// How [now] stands against [before]: "26m more", "5m less" or the same.
@MainActor func changeText(_ now: Int, _ before: Int) -> String {
    let minutes = now / 60 - before / 60
    return minutes == 0 ? tr("insightsSame") : tr(minutes > 0 ? "insightsMore" : "insightsLess", durationText(abs(minutes) * 60))
}
