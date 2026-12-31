import RafeeqCore
import SwiftUI

/// A bookmarked ayah: where it is, its first two lines, and its bookmark, which a tap takes off.
/// It opens in place: the ayah in full, as the reader shows it, and its actions.
struct BookmarkRow: View {
    let surah: Surah
    let ayah: Ayah
    @State private var expanded = false
    @State private var removed = 0
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let tone = p.name
        let name = Text(language.rtl ? SurahNames.urdu[surah.number] : surah.englishName).fontWeight(.semibold).foregroundStyle(tone.text)
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                Button(action: toggle) {
                    Text(verbatim: "\(name)  ·  \(tr("ayahNumber", localNumber(ayah.numberInSurah)))")
                        .homeFont(15, urdu: 18, relativeTo: .subheadline)
                        .foregroundStyle(tone.text.opacity(0.66))
                        .lineLimit(1)
                        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                Button(tr("removeBookmark"), systemImage: "bookmark.fill", action: remove)
                    .labelStyle(.iconOnly)
                    .font(.system(size: 17))
                    .foregroundStyle(tone.label)
                    .frame(width: 44, height: 44)
                    .contentShape(.rect)
                    .buttonStyle(HomePress(scale: 0.85))
            }
            if expanded {
                BookmarkDetail(ayah: ayah).padding(.trailing, 12).transition(.opacity)
            } else {
                Button(action: toggle) {
                    QuranArabic(ayah: ayah, size: 23, color: tone.ink, lines: 2)
                        .padding(.trailing, 12)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .transition(.opacity)
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 4)
        .padding(.top, 2)
        .padding(.bottom, 12)
        .haptic(.impact(weight: .light), trigger: removed)
    }

    private func toggle() { withAnimation(.snappy(duration: 0.25)) { expanded.toggle() } }

    private func remove() {
        removed += 1
        withAnimation(.snappy(duration: 0.25)) {
            RafeeqCore.Settings.shared.toggleBookmark(surah: surah.number, ayah: ayah.numberInSurah)
        }
    }
}
