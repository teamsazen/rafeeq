import SwiftUI

/// "سورة يوسف" in calligraphy: QUL's surah name font draws "surah012" as it. The name is always
/// beside it in words, so it is not read out.
struct SurahCalligraphy: View {
    let surah: Int
    let size: CGFloat
    let color: Color

    var body: some View {
        Text(verbatim: String(format: "surah%03d", surah))
            .font(AppFont.surahNames(size))
            .foregroundStyle(color)
            .lineLimit(1)
            .fixedSize()
            .environment(\.layoutDirection, .leftToRight)
            .accessibilityHidden(true)
    }
}
