import SwiftUI

/// Longer text on Home (the ayah, its meaning, the hadith) at one fixed size, its lines ending
/// where the words do, read from its own language's side whatever the app's language is.
struct HomeParagraph: View {
    enum Script {
        /// The Quran's Arabic, in PDMS Saleem.
        case arabic
        /// Urdu, in Jameel Noori Nastaleeq.
        case urdu
        /// Languages in the system's font, right to left or not.
        case rightToLeft, latin
    }

    let text: String
    let script: Script

    var body: some View {
        Text(words)
            .font(font)
            .lineSpacing(script == .arabic ? 6 : script == .urdu ? 0 : 3)
            .multilineTextAlignment(.leading)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .environment(\.layoutDirection, script == .latin ? .leftToRight : .rightToLeft)
    }

    /// The Arabic font's own space is so narrow that words touch: a little more, the same everywhere.
    private var words: AttributedString {
        var words = AttributedString(text)
        guard script == .arabic else { return words }
        for i in words.characters.indices where words.characters[i] == " " {
            words[i..<words.characters.index(after: i)].kern = 3
        }
        return words
    }

    private var font: Font {
        switch script {
        case .arabic: .custom("_PDMS_Saleem_QuranFont", size: 30, relativeTo: .title)
        case .urdu: .custom("Jameel Noori Nastaleeq", size: 20, relativeTo: .body)
        case .rightToLeft, .latin: .body
        }
    }
}
