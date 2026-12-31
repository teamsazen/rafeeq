import SwiftUI

/// A title with its time on the trailing side and, when there was any in the period [before], how
/// it stands against that.
struct InsightsValueRow: View {
    let title: String
    let seconds: Int
    var before = 0

    var body: some View {
        LabeledContent {
            HStack(alignment: .firstTextBaseline, spacing: 9) {
                Text(durationText(seconds))
                    .settingsFont(.body)
                    .fontWeight(.semibold)
                    .foregroundStyle(Color.primary)
                if before > 0 {
                    Text(changeText(seconds, before)).homeFont(14, urdu: 15, relativeTo: .footnote)
                }
            }
            .monospacedDigit()
        } label: {
            Text(title).settingsFont(.body)
        }
    }
}
