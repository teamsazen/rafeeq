import RafeeqCore
import SwiftUI

/// One name a page, as a page of an old Quran, swiped through in the list it was opened from or
/// picked from the row of names under it; then the heart that keeps it and the button that
/// shares its page as a picture.
struct AsmaDetailScreen: View {
    let refs: [String]
    let start: Int
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @State private var store = AsmaStore.shared
    @State private var page: Int?
    @State private var shared: SharedPicture?

    var body: some View {
        // Favourites keep their order even if one is removed while open.
        let list = refs.compactMap(store.find)
        let current = min(max(page ?? start, 0), max(list.count - 1, 0))
        VStack(spacing: 0) {
            if list.isEmpty {
                ProgressView().frame(maxHeight: .infinity)
            } else {
                TabView(selection: Binding(get: { current }, set: { page = $0 })) {
                    ForEach(list.indices, id: \.self) { i in
                        GeometryReader { geo in
                            // A page of a book: never wider than it is tall.
                            let room = geo.size.width - 2 * HomeStyle.side
                            let width = max(room < 520 ? room : min(room, geo.size.height, 520), 0)
                            NamePage(item: list[i])
                                .frame(width: width, height: min(geo.size.height, width * 1.52))
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                        .tag(i)
                    }
                }
                .tabViewStyle(.page(indexDisplayMode: .never))
                .haptic(.selection, trigger: current)
                NameRail(list: list, current: current) { i in
                    withAnimation(abs(i - current) <= 3 ? .smooth : nil) { page = i }
                }
                .padding(.vertical, 8)
                buttons(list[current])
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color(uiColor: .systemGroupedBackground))
        // Read from the left in Urdu too.
        .settingsPageTitle(list.isEmpty ? "" : "\u{2066}\(localNumber(current + 1)) / \(localNumber(list.count))\u{2069}", large: false)
        .task { await store.load() }
        .sheet(item: $shared) { picture in
            ActivityView(items: [picture.file, pictureShareText]) { Insights.shared.countPicture() }.presentationDetents([.medium, .large])
        }
    }

    private func buttons(_ name: AsmaName) -> some View {
        let kept = RafeeqCore.Settings.shared.isAsmaFavourite(name.ref)
        return HStack(spacing: 8) {
            Button { RafeeqCore.Settings.shared.toggleAsmaFavourite(name.ref) } label: {
                pill(tr("asmaFavourite"), kept ? "heart.fill" : "heart", ink: p.accent, fill: HomeStyle.card)
                    .symbolEffect(.bounce, value: kept)
            }
            .accessibilityAddTraits(kept ? .isSelected : [])
            .haptic(trigger: kept) { _, now in now ? .impact(weight: .medium) : .selection }
            Button { share(name) } label: {
                pill(tr("share"), "square.and.arrow.up", ink: p.checkForeground, fill: p.accent)
            }
        }
        .buttonStyle(HomePress(scale: 0.96))
        .padding(.horizontal, HomeStyle.side)
        .padding(.top, 4)
        .padding(.bottom, 10)
        .frame(maxWidth: 520)
    }

    private func pill(_ title: String, _ symbol: String, ink: Color, fill: Color) -> some View {
        HStack(spacing: 8) {
            Image(systemName: symbol).font(.system(size: 18, weight: .semibold))
            Text(title).homeFont(16, urdu: 19, .semibold, relativeTo: .body).lineLimit(1)
        }
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .foregroundStyle(ink)
        .frame(maxWidth: .infinity, minHeight: 52)
        .background(fill, in: .capsule)
        .contentShape(.capsule)
    }

    /// Draws the page 1080 by 1350 pixels, whatever the phone's text size, and shares it.
    private func share(_ name: AsmaName) {
        let renderer = ImageRenderer(content: NamePage(item: name, corner: 0)
            .frame(width: 373, height: 466.25)
            .environment(\.palette, p)
            .environment(\.appLanguage, language)
            .environment(\.layoutDirection, language.rtl ? .rightToLeft : .leftToRight)
            .environment(\.dynamicTypeSize, .large))
        renderer.scale = 1080 / 373
        renderer.isOpaque = true
        guard let png = renderer.uiImage?.pngData() else { return }
        let url = FileManager.default.temporaryDirectory.appending(path: "\(Brand.quran ? "Quran" : "Rafeeq") Picture.png")
        try? png.write(to: url)
        shared = SharedPicture(file: url)
    }
}
