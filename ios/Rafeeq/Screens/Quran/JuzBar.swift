import RafeeqCore
import SwiftUI

/// "Juz 3 · Tilkal Rusull", over the surahs that begin in it.
struct JuzBar: View {
    let juz: Int
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        HStack(spacing: 8) {
            Text(verbatim: "\(tr("juz")) \(localNumber(juz))")
                .homeFont(14, urdu: 17, .semibold, relativeTo: .subheadline)
            Spacer(minLength: 0)
            Text(language.rtl ? JuzNames.urdu[juz - 1] : JuzNames.english[juz - 1])
                .homeFont(14, urdu: 17, .medium, relativeTo: .subheadline)
        }
        .lineLimit(1)
        .foregroundStyle(p.dark ? NameTone.gold : Color(hex: 0x7E5511))
        .padding(.horizontal, 16)
        .padding(.vertical, 2)
        .frame(minHeight: 32)
        .background(p.dark ? NameTone.gold.opacity(0.1) : Color(hex: 0xF6EBD0))
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}
