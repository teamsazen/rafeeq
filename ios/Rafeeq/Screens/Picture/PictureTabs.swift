import RafeeqCore
import SwiftUI

/// The ten designs with the ayah itself on them, and their light and dark faces.
struct PictureDesignTab: View {
    @Binding var look: ShareLook
    let words: ShareWords?
    @Environment(\.palette) private var p

    var body: some View {
        ScrollView {
            ScrollViewReader { proxy in
                ScrollView(.horizontal) {
                    LazyHGrid(rows: [GridItem(.fixed(96), spacing: 2), GridItem(.fixed(96), spacing: 2)], spacing: 2) {
                        ForEach(ShareDesign.allCases) { design in thumb(design).id(design) }
                    }
                    .padding(.horizontal, 12)
                }
                .scrollIndicators(.hidden)
                .frame(height: 194)
                .onAppear { proxy.scrollTo(look.design, anchor: .center) }
            }
            .padding(.top, 10)
            HStack(spacing: 8) {
                ForEach(ShareTone.allCases) { tone in
                    let on = tone == look.tone
                    Button { look.tone = tone } label: {
                        Text(tr(tone.title))
                            .homeFont(15, urdu: 18, .semibold, relativeTo: .subheadline)
                            .foregroundStyle(on ? p.checkForeground : Color.primary)
                            .padding(.horizontal, 18)
                            .frame(height: 38)
                            .background(on ? p.accent : HomeStyle.track, in: .capsule)
                            .contentShape(.capsule)
                    }
                    .buttonStyle(HomePress(scale: 0.95))
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
                Spacer(minLength: 0)
            }
            .animation(.smooth(duration: 0.2), value: look.tone)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
        .scrollIndicators(.hidden)
        .haptic(.selection, trigger: look.design)
        .haptic(.selection, trigger: look.tone)
    }

    /// Small as it is, it shows only the ayah and the name.
    private func thumb(_ design: ShareDesign) -> some View {
        var small = look
        small.design = design
        small.translation = false
        small.number = false
        small.app = false
        small.arabicSize = 105
        small.shape = .square
        let on = design == look.design
        return Button { look.design = design } label: {
            SharePicture(look: small, words: words, width: 86)
                .frame(width: 86, height: 86)
                .clipShape(.rect(cornerRadius: 13, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 13, style: .continuous).strokeBorder(Color.primary.opacity(0.12), lineWidth: 0.5) }
                .padding(5)
                .overlay { ShareRing(on: on, corner: 18) }
        }
        .buttonStyle(HomePress(scale: 0.94))
        .accessibilityLabel(tr(design.title))
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// The surah's name in calligraphy, in plain letters or not at all, and what else the picture says.
struct PictureShowTab: View {
    @Binding var look: ShareLook
    let words: ShareWords?
    let surah: Int
    @Environment(\.palette) private var p

    var body: some View {
        PictureRows {
            Text(tr("shareSurahName")).homeFont(14, urdu: 18, .semibold, relativeTo: .footnote).foregroundStyle(.secondary)
            HStack(spacing: 9) {
                ForEach(ShareName.allCases) { option in
                    let on = option == look.name
                    Button { look.name = option } label: {
                        Group {
                            switch option {
                            case .calligraphy: SurahCalligraphy(surah: surah, size: 38, color: .primary)
                            case .plain: Text(words?.name ?? "").homeFont(17, urdu: 21, .semibold, relativeTo: .body).lineLimit(1).minimumScaleFactor(0.6).padding(.horizontal, 6)
                            case .none: Text(tr("shareNameNone")).homeFont(15, urdu: 18, .medium, relativeTo: .subheadline).foregroundStyle(.secondary)
                            }
                        }
                        .foregroundStyle(Color.primary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 62)
                        .background(on ? p.accent.opacity(0.1) : HomeStyle.track, in: .rect(cornerRadius: 17, style: .continuous))
                        .overlay { ShareRing(on: on, corner: 17) }
                        .contentShape(.rect)
                    }
                    .buttonStyle(HomePress(scale: 0.96))
                    .accessibilityLabel(option == .none ? tr("shareNameNone") : option == .plain ? words?.name ?? "" : tr("shareSurahName"))
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            .padding(.top, 8)
            .padding(.bottom, 6)
            toggle(tr("shareTranslation"), $look.translation)
            Divider()
            toggle(tr("shareAyahNumber"), $look.number)
            Divider()
            toggle(tr("shareAppName", tr("appTitle")), $look.app)
        }
        .haptic(.selection, trigger: look)
    }

    private func toggle(_ title: String, _ on: Binding<Bool>) -> some View {
        Toggle(isOn: on) { Text(title).homeFont(17, urdu: 20, relativeTo: .body) }.tint(p.accent).frame(minHeight: 50)
    }
}

/// The words' sizes, which ayahs, and whose translation.
struct PictureTextTab: View {
    @Binding var look: ShareLook
    let surah: Int
    @Binding var first: Int
    @Binding var last: Int
    let edition: String
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language
    @State private var quran: QuranText?
    @State private var editions = EditionList.shared

    /// The most ayahs one picture takes.
    private static let most = 10

    var body: some View {
        let urdu = language.rtl
        let count = quran?.surah(surah).ayahs.count ?? last
        PictureRows {
            slider(tr("shareArabicSize"), Text(verbatim: "ع"), { AppFont.khatt($0) }, $look.arabicSize)
            if look.translation { slider(tr("shareTranslationSize"), Text(verbatim: urdu ? "ا" : "A"), { urdu ? AppFont.urdu($0) : .system(size: $0) }, $look.translationSize) }
            Divider()
            HStack(spacing: 8) {
                Text(tr("ayahs")).homeFont(16, urdu: 20, .medium, relativeTo: .body).lineLimit(1)
                Spacer(minLength: 0)
                ShareStepper(value: first, range: 1...max(count, 1), open: { nav.push(.pictureAyahPicker) }) {
                    first = $0
                    last = min(max(last, $0), min($0 + Self.most - 1, count))
                }
                Text(tr("shareTo")).homeFont(15, urdu: 18, relativeTo: .subheadline).foregroundStyle(.secondary)
                ShareStepper(value: last, range: first...max(first, min(first + Self.most - 1, count))) { last = $0 }
            }
            .frame(minHeight: 50)
            Divider()
            link(tr("surah"), quran.map { urdu ? SurahNames.urdu[surah] : $0.surah(surah).englishName } ?? "") { nav.push(.pictureSurahPicker) }
            if look.translation {
                Divider()
                link(tr("shareTranslation"), editions.find(edition).map { urdu ? $0.name : $0.englishName } ?? edition) { nav.push(.translationPicker(forPicture: true)) }
            }
        }
        .task {
            quran = try? await AppData.shared.quran()
            await editions.load()
        }
    }

    /// From 70 to 150 percent, between a small letter and a large one.
    private func slider(_ title: String, _ letter: Text, _ font: (CGFloat) -> Font, _ value: Binding<Int>) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(title).homeFont(15, urdu: 19, .medium, relativeTo: .subheadline)
            Slider(value: Binding { Double(value.wrappedValue) } set: { value.wrappedValue = Int($0.rounded()) }, in: 70...150, step: 5) {
                Text(title)
            } minimumValueLabel: {
                letter.font(font(14))
            } maximumValueLabel: {
                letter.font(font(23))
            }
            .frame(height: 38)
            .padding(.bottom, 6)
        }
    }

    private func link(_ title: String, _ value: String, _ open: @escaping () -> Void) -> some View {
        Button(action: open) {
            HStack(spacing: 6) {
                Text(title).homeFont(16, urdu: 20, .medium, relativeTo: .body).foregroundStyle(Color.primary)
                Spacer(minLength: 10)
                Text(value).homeFont(16, urdu: 19, relativeTo: .body).foregroundStyle(.secondary)
                Image(systemName: "chevron.forward").font(.system(size: 13, weight: .semibold)).foregroundStyle(.tertiary)
            }
            .lineLimit(1)
            .frame(minHeight: 50)
            .contentShape(.rect)
        }
        .buttonStyle(HomePress(scale: 0.98))
    }
}

/// The shapes, by where they are for, and whether this look is for every time.
struct PictureSizeTab: View {
    @Binding var look: ShareLook
    @Binding var keep: Bool
    @Environment(\.palette) private var p

    var body: some View {
        PictureRows {
            HStack(spacing: 9) {
                ForEach(ShareShape.allCases) { shape in
                    let on = shape == look.shape, size = shape.fit(CGSize(width: 58, height: 58))
                    Button { withAnimation(.smooth(duration: 0.35)) { look.shape = shape } } label: {
                        VStack(spacing: 2) {
                            RoundedRectangle(cornerRadius: 7, style: .continuous)
                                .strokeBorder(on ? p.accent : Color.secondary, lineWidth: 2.2)
                                .frame(width: size.width, height: size.height)
                                .frame(height: 80)
                            Text(tr(shape.title)).homeFont(15, urdu: 18, .semibold, relativeTo: .subheadline).foregroundStyle(Color.primary)
                            Text(tr(shape.place)).homeFont(12, urdu: 14, relativeTo: .caption).foregroundStyle(.secondary)
                        }
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                        .padding(.bottom, 12)
                        .frame(maxWidth: .infinity)
                        .background(on ? p.accent.opacity(0.1) : HomeStyle.track, in: .rect(cornerRadius: 20, style: .continuous))
                        .overlay { ShareRing(on: on, corner: 20) }
                        .contentShape(.rect)
                    }
                    .buttonStyle(HomePress(scale: 0.96))
                    .accessibilityElement(children: .combine)
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            .padding(.top, 2)
            .padding(.bottom, 14)
            Divider()
            Toggle(isOn: $keep) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(tr("shareKeepLook")).homeFont(16, urdu: 20, .medium, relativeTo: .body)
                    Text(tr("shareKeepLookSubtitle")).homeFont(13, urdu: 16, relativeTo: .footnote).foregroundStyle(.secondary)
                }
            }
            .tint(p.accent)
            .padding(.top, 12)
        }
        .haptic(.selection, trigger: look.shape)
    }
}

// MARK: Parts

/// A tab's rows, scrolling when the panel is too low for them.
private struct PictureRows<Content: View>: View {
    @ViewBuilder let content: () -> Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0, content: content)
                .padding(.horizontal, 18)
                .padding(.top, 14)
                .padding(.bottom, 16)
        }
        .scrollIndicators(.hidden)
        .scrollBounceBehavior(.basedOnSize)
    }
}

/// The ring round what is chosen.
private struct ShareRing: View {
    let on: Bool
    let corner: CGFloat
    @Environment(\.palette) private var p

    var body: some View {
        RoundedRectangle(cornerRadius: corner, style: .continuous).strokeBorder(p.accent, lineWidth: 2.5).opacity(on ? 1 : 0).animation(.smooth(duration: 0.2), value: on)
    }
}

/// A number between two buttons; a tap on the number itself [open]s a list.
private struct ShareStepper: View {
    let value: Int
    let range: ClosedRange<Int>
    var open: (() -> Void)?
    let change: (Int) -> Void
    @Environment(\.palette) private var p

    var body: some View {
        HStack(spacing: 0) {
            step("minus", -1, "shareFewer")
            Button { open?() } label: {
                Text(verbatim: "\(value)").font(.system(size: 16, weight: .semibold)).monospacedDigit().foregroundStyle(Color.primary)
                    .contentTransition(.numericText(value: Double(value)))
                    .frame(minWidth: 26, minHeight: 38)
                    .contentShape(.rect)
            }
            .allowsHitTesting(open != nil)
            step("plus", 1, "shareMore")
        }
        .buttonStyle(HomePress(scale: 0.88))
        .background(HomeStyle.track, in: .capsule)
        .animation(.smooth(duration: 0.2), value: value)
        .haptic(.selection, trigger: value)
    }

    private func step(_ symbol: String, _ by: Int, _ label: String) -> some View {
        let can = range.contains(value + by)
        return Button { change(value + by) } label: {
            Image(systemName: symbol).font(.system(size: 14, weight: .bold)).foregroundStyle(can ? p.accent : Color.secondary.opacity(0.4))
                .frame(width: 38, height: 38)
                .contentShape(.rect)
        }
        .disabled(!can)
        .accessibilityLabel(tr(label))
    }
}
