import RafeeqCore
import SwiftUI

/// Choices made in the picture's pickers, read back when it shows again.
@MainActor @Observable
final class PicturePick {
    static let shared = PicturePick()
    var surah: Int?
    var ayah: Int?
    var edition: String?
    /// The ones the pickers mark as chosen.
    var current = (surah: 1, ayah: 1, edition: "")
}

/// An ayah's picture with everything about it that can be changed: the picture stays in sight
/// above, and under it are its design, what it shows, its words and its shape. It opens from the
/// share sheet, or from Explore, where the ayah is chosen here.
struct AyahPictureScreen: View {
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p
    @State private var pick = PicturePick.shared
    @State private var sender = PictureSender()
    @State private var surah: Int
    @State private var first: Int
    @State private var last: Int
    @State private var edition = RafeeqCore.Settings.shared.quranView.translationEditionId
    @State private var look: ShareLook
    /// Nobody chose a look yet: it takes the shape the ayah reads well in.
    @State private var untouched: Bool
    @State private var keep = ShareLook.kept != nil
    @State private var words: ShareWords?
    @State private var tab = PictureTab.design

    init(surah: Int?, ayah: Int?, look: ShareLook?) {
        _surah = State(initialValue: surah ?? 1)
        _first = State(initialValue: ayah ?? 1)
        _last = State(initialValue: ayah ?? 1)
        _look = State(initialValue: look ?? ShareLook.kept ?? ShareLook())
        _untouched = State(initialValue: look == nil && ShareLook.kept == nil)
    }

    var body: some View {
        GeometryReader { geo in
            if geo.size.width > geo.size.height, geo.size.width > 600 {
                HStack(spacing: 0) {
                    picture.padding(.bottom, 12)
                    panel(corners: .init(topLeading: 30)).frame(width: 400)
                }
            } else {
                VStack(spacing: 0) {
                    picture
                    panel(corners: .init(topLeading: 30, topTrailing: 30))
                        .frame(maxWidth: 640)
                        .frame(height: min(364, geo.size.height * 0.52))
                }
                .frame(maxWidth: .infinity)
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .settingsPageTitle(tr("shareCustomize"), large: false)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    if let words { sender.share(look, words, dark: look.dark(p.dark)) }
                } label: {
                    HStack(spacing: 6) {
                        if sender.busy { ProgressView().tint(p.checkForeground).controlSize(.small) } else { Image(systemName: "square.and.arrow.up") }
                        Text(tr("share")).homeFont(15, urdu: 18, .semibold, relativeTo: .subheadline)
                    }
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(p.checkForeground)
                }
                .buttonStyle(.borderedProminent)
                .buttonBorderShape(.capsule)
                .disabled(words == nil)
            }
        }
        .sharesPicture(sender)
        .task(id: "\(surah) \(first) \(last) \(edition) \(language.code)") {
            let loaded = await ShareWords.load(surah: surah, first: first, last: last, edition: edition)
            guard !Task.isCancelled, let loaded else { return }
            if untouched {
                look.shape = await ShareCard.shape(for: look, loaded)
                untouched = false
            }
            words = loaded
        }
        .onChange(of: look) { if keep { ShareLook.kept = look } }
        .onAppear {
            // Picks made while away.
            if let s = pick.surah { surah = s; first = 1; last = 1 }
            if let a = pick.ayah { first = a; last = a }
            if let e = pick.edition { edition = e }
            pick.surah = nil
            pick.ayah = nil
            pick.edition = nil
        }
        .onChange(of: "\(surah)/\(first)/\(edition)", initial: true) { pick.current = (surah, first, edition) }
    }

    private var picture: some View {
        GeometryReader { geo in
            let size = look.shape.fit(CGSize(width: min(geo.size.width - 40, 560), height: geo.size.height - 32))
            SharePicture(look: look, words: words, width: size.width)
                .frame(width: size.width, height: size.height)
                .clipShape(.rect(cornerRadius: 18, style: .continuous))
                .shadow(color: .black.opacity(0.16), radius: 12, y: 5)
                .animation(.smooth(duration: 0.35), value: look.shape)
                .position(x: geo.size.width / 2, y: geo.size.height / 2)
        }
    }

    private func panel(corners: RectangleCornerRadii) -> some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                ForEach(PictureTab.allCases) { each in
                    Button { tab = each } label: {
                        Text(tr(each.title))
                            .homeFont(15, urdu: 19, each == tab ? .semibold : .medium, relativeTo: .subheadline)
                            .lineLimit(1)
                            .foregroundStyle(each == tab ? p.accent : Color.secondary)
                            .frame(maxWidth: .infinity, minHeight: 40)
                            .background(p.accent.opacity(each == tab ? 0.13 : 0), in: .capsule)
                            .contentShape(.rect)
                    }
                    .buttonStyle(HomePress(scale: 0.95))
                    .accessibilityAddTraits(each == tab ? .isSelected : [])
                }
            }
            .animation(.smooth(duration: 0.2), value: tab)
            .haptic(.selection, trigger: tab)
            .padding(.horizontal, 12)
            .padding(.top, 12)
            Group {
                switch tab {
                case .design: PictureDesignTab(look: $look, words: words)
                case .show: PictureShowTab(look: $look, words: words, surah: surah)
                case .text: PictureTextTab(look: $look, surah: surah, first: $first, last: $last, edition: edition)
                case .size: PictureSizeTab(look: $look, keep: $keep)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .transition(.opacity)
        }
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .background {
            UnevenRoundedRectangle(cornerRadii: corners, style: .continuous)
                .fill(HomeStyle.card)
                .shadow(color: .black.opacity(0.08), radius: 14, y: -2)
                .ignoresSafeArea(edges: .bottom)
        }
        .onChange(of: keep) { ShareLook.kept = keep ? look : nil }
    }
}

private enum PictureTab: String, CaseIterable, Identifiable {
    case design, show, text, size

    var id: String { rawValue }
    var title: String { "shareTab" + rawValue.prefix(1).uppercased() + rawValue.dropFirst() }
}
