import RafeeqCore
import SwiftUI

/// The ayah reciters from A to Z, each a photo over a name, found by either name; choosing one
/// carries on from the same ayah.
struct ChooseReciterScreen: View {
    @Environment(\.appLanguage) private var language
    @State private var audio = QuranAudio.shared
    @State private var query = ""

    /// The photos' heights against their width, one after another, so that no two neighbours end level.
    private static let heights: [CGFloat] = [1.24, 1, 1.13, 0.95, 1.3, 1.08, 1.26, 1.04, 1.18]
    private static let english = Reciter.allCases.sorted { $0.englishName < $1.englishName }
    private static let arabic = Reciter.allCases.sorted { $0.nativeName.compare($1.nativeName, locale: Locale(identifier: "ar")) == .orderedAscending }

    var body: some View {
        let sorted = language.rtl ? Self.arabic : Self.english
        let wanted = query.trimmingCharacters(in: .whitespaces).lowercased()
        let shown = sorted.indices.filter {
            wanted.isEmpty || sorted[$0].englishName.lowercased().contains(wanted) || sorted[$0].nativeName.contains(wanted)
        }
        ScrollView {
            if shown.isEmpty {
                ContentUnavailableView.search(text: query).padding(.top, 40)
            }
            StaggeredGrid {
                ForEach(shown, id: \.self) { i in
                    let reciter = sorted[i]
                    ReciterCard(
                        reciter: reciter, name: language.rtl ? reciter.nativeName : reciter.englishName,
                        chosen: reciter == audio.selectedReciter, height: Self.heights[i % Self.heights.count]
                    ) { Task { await audio.chooseReciter(reciter) } }
                }
            }
            .padding(.horizontal, HomeStyle.side)
            .padding(.vertical, 6)
            .frame(maxWidth: ReadableWidth.list)
            .frame(maxWidth: .infinity)
            .animation(.smooth(duration: 0.3), value: shown)
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: tr("search"))
        .settingsPageTitle(tr("chooseReciter"), large: false)
    }
}

/// A reciter: the photo to the card's own edges and round corners, the name under it. The chosen
/// one is outlined and ticked.
private struct ReciterCard: View {
    let reciter: Reciter
    let name: String
    let chosen: Bool
    let height: CGFloat
    let choose: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        Button(action: choose) {
            VStack(spacing: 0) {
                ReciterPicture(reciter: reciter).aspectRatio(1 / height, contentMode: .fit)
                Text(name)
                    .homeFont(15, urdu: 17, chosen ? .semibold : .medium, relativeTo: .subheadline)
                    .foregroundStyle(Color.primary)
                    .multilineTextAlignment(.center)
                    .lineLimit(3)
                    .padding(.horizontal, 8)
                    .padding(.top, 9)
                    .padding(.bottom, 12)
                    .frame(maxWidth: .infinity)
            }
            .homeCard()
            .overlay {
                RoundedRectangle(cornerRadius: HomeStyle.corner, style: .continuous)
                    .strokeBorder(p.accent, lineWidth: 2.5)
                    .opacity(chosen ? 1 : 0)
            }
            .overlay(alignment: .topTrailing) {
                if chosen {
                    Image(systemName: "checkmark")
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(p.checkForeground)
                        .frame(width: 24, height: 24)
                        .background(p.accent, in: .circle)
                        .padding(9)
                        .transition(.scale(scale: 0.6).combined(with: .opacity))
                }
            }
            .animation(.snappy(duration: 0.25), value: chosen)
        }
        .buttonStyle(ReciterPress())
        .accessibilityLabel(name)
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }
}

private struct ReciterPress: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}
