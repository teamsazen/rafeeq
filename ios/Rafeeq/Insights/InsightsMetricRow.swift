import SwiftUI

/// What is measured, its longest day, the last seven days as bars, today's last, and today's
/// time; its tile is filled when it is the one in the rings' middle.
struct InsightsMetricRow: View {
    let metric: InsightMetric
    let chosen: Bool
    let action: () -> Void
    @State private var insights = Insights.shared
    @Environment(\.palette) private var p

    var body: some View {
        let color = metric.color(p.dark)
        let week = (0..<7).reversed().map { back in insights.seconds(metric, on: Calendar.current.date(byAdding: .day, value: -back, to: .now) ?? .now) }
        let most = max(week.max() ?? 1, 1)
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: metric.symbol)
                    .font(.system(size: 17, weight: .medium))
                    .foregroundStyle(!chosen ? metric.ink(p.dark) : p.dark ? Color(hex: 0x10201E) : .white)
                    .frame(width: 40, height: 40)
                    .background(chosen ? metric.ink(p.dark) : color.opacity(0.15), in: .rect(cornerRadius: 14, style: .continuous))
                    .padding(.trailing, 4)
                VStack(alignment: .leading, spacing: 1) {
                    Text(tr(metric.titleKey)).homeFont(17, urdu: 18, .semibold, relativeTo: .body)
                    Text(tr("insightsBest", durationText(insights.best(metric)))).homeFont(14, urdu: 14, relativeTo: .footnote).foregroundStyle(Color.secondary)
                }
                Spacer(minLength: 0)
                HStack(alignment: .bottom, spacing: 4) {
                    ForEach(Array(week.enumerated()), id: \.offset) { i, seconds in
                        Capsule().fill(color.opacity(i == 6 ? 1 : 0.34)).frame(width: 8, height: 4 + 24 * CGFloat(seconds) / CGFloat(most))
                    }
                }
                .frame(height: 30, alignment: .bottom)
                .accessibilityHidden(true)
                Text(durationText(week.last ?? 0))
                    .homeFont(17, urdu: 16, .bold, relativeTo: .body)
                    .monospacedDigit()
                    .frame(width: 68, alignment: .trailing)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .padding(.horizontal, 14)
            .frame(minHeight: 68)
            .contentShape(.rect)
        }
        .buttonStyle(HomePress(scale: 0.98))
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }
}
