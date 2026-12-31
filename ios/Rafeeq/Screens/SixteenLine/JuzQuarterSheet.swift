import RafeeqCore
import SwiftUI

/// The juz's start, quarter, half and three quarter marks, each with its page, as a native sheet.
struct JuzQuarterSheet: View {
    let quran: SixteenLineQuran
    let juz: Int
    let pick: (SixteenLinePosition) -> Void
    @Environment(\.appLanguage) private var language

    var body: some View {
        let title = "\(tr("juz")) \(localNumber(juz)) · \(language.rtl ? JuzNames.urdu[juz - 1] : JuzNames.english[juz - 1])"
        NavigationStack {
            List(JuzQuarter.allCases, id: \.self) { quarter in
                let place = quran.juzQuarter(juz, quarter)
                Button { pick(place) } label: {
                    LabeledContent(tr(name(quarter)), value: tr("sixteenLinePageNumber", localNumber(place.page)))
                        .settingsFont(.body)
                        .foregroundStyle(Color.primary)
                }
            }
            .listStyle(.insetGrouped)
            .settingsPageTitle(title, large: false)
        }
    }

    private func name(_ quarter: JuzQuarter) -> String {
        switch quarter {
        case .start: "sixteenLineJuzStart"
        case .rub: "sixteenLineJuzRub"
        case .nisf: "sixteenLineJuzNisf"
        case .thalatha: "sixteenLineJuzSalasa"
        }
    }
}
