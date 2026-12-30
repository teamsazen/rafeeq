import RafeeqCore
import SwiftUI

/// A name's row: its number on a star, its transliteration and meaning, a heart when kept, and
/// the name in Arabic at the end.
struct NameRow: View {
    let item: AsmaName
    let action: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let tone = p.name
        let kept = RafeeqCore.Settings.shared.isAsmaFavourite(item.ref)
        Button(action: action) {
            HStack(spacing: 13) {
                StarNumber(number: item.number)
                VStack(alignment: .leading, spacing: language == .urdu ? 5 : 2) {
                    Text(item.transliteration)
                        .font(.headline)
                        .foregroundStyle(tone.text)
                    Text(item.meaning(urdu: language == .urdu))
                        .homeFont(14, urdu: 17, relativeTo: .subheadline)
                        .foregroundStyle(tone.text.opacity(0.72))
                }
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                if kept {
                    Image(systemName: "heart.fill")
                        .font(.system(size: 13))
                        .foregroundStyle(tone.label)
                        .transition(.scale.combined(with: .opacity))
                }
                NameInk(name: item.name, largest: 46)
                    .fill(tone.ink)
                    .frame(width: 108, height: 60)
            }
            .padding(.leading, 14)
            .padding(.trailing, 18)
            .padding(.vertical, 8)
            .frame(minHeight: 86)
            .contentShape(.rect)
            .animation(.bouncy, value: kept)
        }
        .buttonStyle(HomePress(scale: 0.98))
        .accessibilityElement(children: .combine)
    }
}

/// A name's, surah's or juz's number on the eight-pointed star that marks the ayahs in a mushaf.
struct StarNumber: View {
    let number: Int
    @Environment(\.palette) private var p

    var body: some View {
        let band = p.name.band
        ZStack {
            ForEach([0.0, 45], id: \.self) { turn in
                RoundedRectangle(cornerRadius: 2)
                    .fill(band)
                    .stroke(NameTone.gold, lineWidth: 1)
                    .frame(width: 26, height: 26)
                    .rotationEffect(.degrees(turn))
            }
            Circle().fill(band).frame(width: 26.6, height: 26.6)
            Text(localNumber(number))
                .font(.system(size: number > 99 ? 12 : 13, weight: .semibold))
                .foregroundStyle(NameTone.starInk)
        }
        .frame(width: 40, height: 40)
    }
}
