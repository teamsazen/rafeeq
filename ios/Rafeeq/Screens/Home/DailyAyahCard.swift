import RafeeqCore
import SwiftUI

/// The ayah of the day: where it is in the Quran and its surah, the Arabic, and its meaning in
/// the translation picked for the reader. A tap reads it in its place; [glow] lights the card for a moment when the notification led here.
struct DailyAyahCard: View {
    let date: LocalDate
    let glow: Double
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @State private var shown: Shown?

    private struct Shown: Equatable {
        let arabic: String
        let meaning: String
        let script: HomeParagraph.Script
        let surah: String
    }

    var body: some View {
        let pick = DailyAyah.of(date)
        let edition = RafeeqCore.Settings.shared.quranView.translationEditionId
        Button(action: read) {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    Text(verbatim: "\(tr("quran")) \(localNumber(pick.surah)):\(localNumber(pick.ayah))")
                        .fontWeight(.semibold)
                        .foregroundStyle(p.accent)
                    Spacer(minLength: 8)
                    Text(shown?.surah ?? "")
                        .foregroundStyle(Color.secondary)
                }
                .settingsFont(.subheadline)
                .lineLimit(1)
                if let shown {
                    VStack(spacing: -2) {
                        HomeParagraph(text: shown.arabic, script: .arabic)
                            .foregroundStyle(Color.primary)
                        HomeParagraph(text: shown.meaning, script: shown.script)
                            .foregroundStyle(Color.secondary)
                    }
                    .padding(.top, 10)
                    .transition(.opacity)
                } else {
                    Color.clear.frame(height: 130)
                }
            }
            .padding(.horizontal, 18)
            .padding(.top, language == .urdu ? 10 : 15)
            .padding(.bottom, 17)
            .background { p.accent.opacity(0.14 * glow) }
            .homeCard()
        }
        .buttonStyle(HomePress(scale: 0.98))
        .task(id: "\(pick.index)|\(edition)|\(language.rawValue)") { await load(pick, edition) }
    }

    private func read() {
        let pick = DailyAyah.of(date)
        nav.push(.quranReader(surah: pick.surah, ayah: pick.ayah, juz: nil))
    }

    private func load(_ pick: DailyAyah.Pick, _ edition: String) async {
        guard let quran = try? await AppData.shared.quran() else { return }
        // The app's own translation until the picked one is here (it may have to be downloaded).
        let own = DailyAyah.edition(language)
        if shown == nil || Editions.bundledIDs.contains(edition), let text = await DailyAyah.text(pick, language), edition != own {
            show(pick, text, own, quran)
        }
        if let text = await DailyAyah.text(pick, edition: edition) {
            show(pick, text, edition, quran)
        } else if let text = await DailyAyah.text(pick, language) {
            show(pick, text, own, quran)
        }
    }

    private func show(_ pick: DailyAyah.Pick, _ meaning: String, _ edition: String, _ quran: QuranText) {
        let code = edition.split(separator: ".").first.map { $0.lowercased() } ?? ""
        let script: HomeParagraph.Script = code == "ur" ? .urdu : rtlLanguages.contains(code) ? .rightToLeft : .latin
        let name = language == .urdu ? SurahNames.urdu[pick.surah] : quran.surah(pick.surah).englishName
        withAnimation(.smooth(duration: 0.35)) {
            shown = Shown(arabic: quran.ayahs[pick.index].withoutBismillah, meaning: meaning, script: script, surah: name)
        }
    }
}
