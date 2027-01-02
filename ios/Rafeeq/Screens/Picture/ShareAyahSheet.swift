import RafeeqCore
import SwiftUI

/// The ayah or dua whose picture is being shared; the sheet is the root's, as the row that opened it can
/// scroll away behind it.
@MainActor @Observable
final class ShareAyah {
    struct Place: Identifiable {
        let surah: Int
        let ayah: Int
        var dua: Dua?
        var id: Int { dua.map { -$0.id } ?? surah * 1000 + ayah }
    }

    static let shared = ShareAyah()
    var place: Place?

    static func open(_ ayah: Ayah) { shared.place = Place(surah: ayah.surahNumber, ayah: ayah.numberInSurah) }
    static func open(_ dua: Dua) { shared.place = Place(surah: 0, ayah: 0, dua: dua) }
}

extension View {
    func shareAyahHost() -> some View { modifier(ShareAyahHost()) }
}

private struct ShareAyahHost: ViewModifier {
    @State private var share = ShareAyah.shared

    func body(content: Content) -> some View {
        content.sheet(item: $share.place) { ShareAyahSheet(place: $0).followsAppSettings() }
    }
}

/// An ayah's or a dua's picture, ready to send in the design chosen last for good or in the first one. A swipe
/// shows the next design; Customize opens the picture with everything that can be changed.
private struct ShareAyahSheet: View {
    let place: ShareAyah.Place
    @Environment(\.dismiss) private var dismiss
    @Environment(\.palette) private var p
    @State private var sender = PictureSender()
    @State private var words: ShareWords?
    @State private var look = ShareLook.kept ?? ShareLook()
    @State private var page: Int?
    @State private var height: CGFloat = 560
    @State private var width: CGFloat = 390

    // The designs go round without an end, so that there is one on either side of each.
    private static let designs = ShareDesign.allCases
    private static let rounds = 40

    var body: some View {
        let design = page.map { Self.designs[$0 % Self.designs.count] } ?? look.design
        VStack(spacing: 0) {
            HStack {
                Text(tr(place.dua == nil ? "shareAyah" : "shareDua")).homeFont(20, urdu: 25, .bold, relativeTo: .title3).lineLimit(1).accessibilityAddTraits(.isHeader)
                Spacer()
                Button { dismiss() } label: {
                    Image(systemName: "xmark").font(.system(size: 13, weight: .bold)).foregroundStyle(.secondary)
                        .frame(width: 32, height: 32).background(HomeStyle.track, in: .circle).contentShape(.circle.inset(by: -6))
                }
                .buttonStyle(HomePress(scale: 0.9))
                .accessibilityLabel(tr("shareClose"))
            }
            .padding(.horizontal, 20)
            .padding(.top, 22)
            pictures
            Text(tr(design.title))
                .homeFont(15, urdu: 19, .semibold, relativeTo: .subheadline)
                .contentTransition(.opacity)
                .animation(.easeOut(duration: 0.16), value: design)
            HStack(spacing: 6) {
                ForEach(Self.designs) { each in
                    Capsule().fill(each == design ? p.accent : Color.secondary.opacity(0.28)).frame(width: each == design ? 18 : 6, height: 6)
                }
            }
            .animation(.smooth(duration: 0.25), value: design)
            .padding(.top, 9)
            .padding(.bottom, 10)
            .accessibilityHidden(true)
            HStack(spacing: 10) {
                QuietAction(symbol: "square.and.arrow.down", title: "shareSavePhoto",
                            done: sender.done == .saved ? "sharePhotoSaved" : nil, failed: sender.done == .failed ? "sharePhotoFailed" : nil) {
                    if let words { sender.save(chosen(design), words, dark: look.dark(p.dark)) }
                }
                if sender.done != .failed, sender.done != .saved {
                    QuietAction(symbol: "square.on.square", title: "shareCopyText", done: sender.done == .copied ? "shareTextCopied" : nil) {
                        if let words { sender.copy(words, translated: look.translation) }
                    }
                }
            }
            HStack(spacing: 10) {
                if place.dua == nil {
                    PillButton(symbol: "slider.horizontal.3", title: tr("shareCustomize"), filled: false) {
                        dismiss()
                        Navigator.shared.push(.ayahPicture(surah: place.surah, ayah: place.ayah, look: chosen(design)))
                    }
                }
                PillButton(symbol: "square.and.arrow.up", title: tr("share"), filled: true, busy: sender.busy && sender.done == nil) {
                    if let words { sender.share(chosen(design), words, dark: look.dark(p.dark)) }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 12)
        }
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .fixedSize(horizontal: false, vertical: true)
        .onGeometryChange(for: CGSize.self) { $0.size } action: { height = $0.height; width = $0.width }
        .frame(maxHeight: .infinity, alignment: .top)
        .presentationDetents([.height(height)])
        .presentationDragIndicator(.visible)
        .presentationBackground(HomeStyle.card)
        .blursBehind()
        .haptic(.selection, trigger: design)
        .sharesPicture(sender)
        .task {
            if let dua = place.dua {
                // Its name stands where a surah's would.
                look.name = .plain
                look.number = true
                look.translation = true
                let loaded = ShareWords.of(dua)
                look.shape = await ShareCard.shape(for: look, loaded)
                words = loaded
                return
            }
            let loaded = await ShareWords.load(surah: place.surah, first: place.ayah, last: place.ayah, edition: RafeeqCore.Settings.shared.quranView.translationEditionId)
            if ShareLook.kept == nil, let loaded { look.shape = await ShareCard.shape(for: look, loaded) }
            words = loaded
        }
    }

    private func chosen(_ design: ShareDesign) -> ShareLook {
        var look = look
        look.design = design
        return look
    }

    private var pictures: some View {
        let wide = min(width - 88, 340)
        let tall = wide * (look.shape == .square || look.shape == .wide ? 1 : 1.15)
        let size = look.shape.fit(CGSize(width: wide, height: tall))
        return ScrollView(.horizontal) {
            LazyHStack(spacing: 14) {
                ForEach(0..<Self.designs.count * Self.rounds, id: \.self) { i in
                    SharePicture(look: chosen(Self.designs[i % Self.designs.count]), words: words, width: size.width)
                        .frame(width: size.width, height: size.height)
                        .clipShape(.rect(cornerRadius: 18, style: .continuous))
                        .shadow(color: .black.opacity(0.16), radius: 9, y: 4)
                        .frame(width: wide, height: tall)
                }
            }
            .scrollTargetLayout()
        }
        .contentMargins(.horizontal, max(0, (width - wide) / 2), for: .scrollContent)
        .scrollTargetBehavior(.viewAligned(limitBehavior: .always))
        .scrollPosition(id: $page, anchor: .center)
        .scrollIndicators(.hidden)
        .scrollClipDisabled()
        .frame(height: tall)
        .padding(.top, 16)
        .padding(.bottom, 16)
        .onAppear { page = Self.designs.count * Self.rounds / 2 + (Self.designs.firstIndex(of: look.design) ?? 0) }
    }
}

/// A picture's lesser action, in the app's colour; what it did takes its place for a moment.
private struct QuietAction: View {
    let symbol: String
    let title: String
    var done: String?
    var failed: String?
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        Button(action: action) {
            HStack(spacing: 7) {
                Image(systemName: done != nil ? "checkmark" : failed != nil ? "exclamationmark.triangle" : symbol)
                    .font(.system(size: 16, weight: .semibold)).contentTransition(.symbolEffect(.replace))
                Text(tr(done ?? failed ?? title)).homeFont(15, urdu: 18, .semibold, relativeTo: .subheadline).lineLimit(1).contentTransition(.opacity)
            }
            .foregroundStyle(p.accent)
            .padding(.horizontal, 12)
            .frame(height: 44)
            .contentShape(.rect)
        }
        .buttonStyle(HomePress(scale: 0.95))
        .haptic(trigger: done) { _, now in now != nil ? .success : nil }
    }
}

struct PillButton: View {
    let symbol: String
    let title: String
    let filled: Bool
    var busy = false
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if busy {
                    ProgressView().tint(filled ? p.checkForeground : p.accent)
                } else {
                    Image(systemName: symbol).font(.system(size: 18, weight: .semibold))
                }
                Text(title).homeFont(17, urdu: 20, .semibold, relativeTo: .body).lineLimit(1).minimumScaleFactor(0.7)
            }
            .foregroundStyle(filled ? p.checkForeground : Color.primary)
            .padding(.horizontal, 14)
            .frame(maxWidth: .infinity)
            .frame(height: 54)
            .background(filled ? p.accent : HomeStyle.track, in: .capsule)
            .contentShape(.capsule)
        }
        .buttonStyle(HomePress())
    }
}
