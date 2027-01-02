import RafeeqCore
import SwiftUI

/// The duas in a house: each room holds those said in it, the car those of a journey, the roof
/// those for rain. A tap goes into the room; a dua opens on a paper that unrolls.
struct DuaScreen: View {
    /// Opened straight into a part, or on a dua of it, from search.
    let part: String?
    let dua: Int?

    /// The part made of the duas saved.
    private static let saved = "saved"

    @State private var store = DuaStore.shared
    @State private var pictures = HousePictures()
    /// The part gone into; while the camera goes back, [shown] is still the one it leaves.
    @State private var inside: String?
    @State private var shown: String?
    @State private var near: CGFloat = 0
    @State private var drive: CGFloat = 0
    @State private var open: CGFloat = 0
    @State private var reading: Dua?
    @State private var paper = DuaPaperHand()
    @State private var sizing = false
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still

    init(part: String? = nil, dua: Int? = nil) {
        self.part = part
        self.dua = dua
        _inside = State(initialValue: part)
        _shown = State(initialValue: part)
        _near = State(initialValue: part == nil ? 0 : 1)
        _drive = State(initialValue: part == nil ? 0 : 1)
    }

    private var urdu: Bool { language.rtl }
    private var now: String { DuaBook.part(at: Calendar.current.component(.hour, from: .now)) }

    var body: some View {
        GeometryReader { geo in
            let top = geo.safeAreaInsets.top, foot = geo.safeAreaInsets.bottom
            let size = CGSize(width: geo.size.width, height: geo.size.height + top + foot)
            let heart = 158 + foot
            let roomTall = min(size.width * 0.87, size.height * 0.44)
            let from = place(size, top: top, heart: heart)
            let its = shown.flatMap(find)
            ZStack(alignment: .topLeading) {
                House(pictures: pictures, scene: its?.scene, from: from, to: its.flatMap { room($0.scene, size, roomTall) }, near: near, drive: drive, open: open)
                    .contentShape(.rect)
                    // Anywhere in a room opens it, not only its name.
                    .onTapGesture { at in
                        guard inside == nil, let it = DuaHouse.labels.min(by: { far(from.at($0.value), at) < far(from.at($1.value), at) }), far(from.at(it.value), at) < from.scale * 0.95 else { return }
                        enter(it.key)
                    }
                if its?.id == "rain", !still { Rain(dark: p.dark).frame(height: roomTall).opacity(min(max((near - 0.55) / 0.45, 0), 1)) }
                if let book = store.book {
                    names(book, from).opacity(1 - min(near * 4, 1)).allowsHitTesting(inside == nil)
                    forHeart(book, foot: foot)
                        .frame(width: size.width, height: heart)
                        .environment(\.layoutDirection, urdu ? .rightToLeft : .leftToRight)
                        .offset(y: size.height - heart + min(near * 2, 1) * heart)
                }
                if let its {
                    let tall = size.height - roomTall + 26
                    list(its, foot: foot)
                        .frame(width: size.width, height: tall)
                        .environment(\.layoutDirection, urdu ? .rightToLeft : .leftToRight)
                        .offset(y: size.height - tall + (1 - min(max((near - 0.25) / 0.75, 0), 1)) * tall)
                }
            }
            .frame(width: size.width, height: size.height, alignment: .topLeading)
            // Places are on the picture, which is never mirrored.
            .environment(\.layoutDirection, .leftToRight)
            .ignoresSafeArea()
        }
        .background { DuaHouse.ground(p.dark).ignoresSafeArea() }
        .overlay {
            if let reading {
                DuaPaper(duas: duas(reading), first: reading, hand: paper) { dua == nil ? self.reading = nil : nav.pop() }
            }
        }
        .navigationTitle(reading == nil && inside == nil ? tr("duasAtHome") : "")
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(reading != nil || (inside != nil && part == nil))
        .toolbar { bar }
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbarColorScheme(reading == nil ? nil : .dark, for: .navigationBar)
        .tint(reading == nil ? .primary : .white)
        .sheet(isPresented: $sizing) { DuaSizeSheet() }
        .haptic(.impact(flexibility: .soft, intensity: 0.5), trigger: inside) { _, now in now != nil }
        .task {
            await store.load()
            if let dua { reading = store.book?[dua] }
        }
        .task(id: p.dark) {
            await pictures.load(dark: p.dark)
            if let scene = shown.flatMap(find)?.scene { await pictures.enter(scene) }
            if drive == 0 {
                try? await Task.sleep(for: .milliseconds(350))
                withAnimation(still ? nil : .timingCurve(0.12, 0.7, 0.2, 1, duration: 1.9)) { drive = 1 }
            }
        }
        // The wood under the paper is dark whatever the theme.
        .onChange(of: reading != nil) { _, on in SkyUnderClock.shared.now = on }
        .onDisappear { SkyUnderClock.shared.now = false }
    }

    // MARK: - Going about the house

    private func far(_ a: CGPoint, _ b: CGPoint) -> CGFloat { hypot(a.x - b.x, a.y - b.y) }

    private func place(_ size: CGSize, top: CGFloat, heart: CGFloat) -> HousePlace {
        let end = size.height - heart
        return HousePlace(on: DuaHouse.middle, scale: min(size.width / DuaHouse.wide, (end - top) / DuaHouse.tall), x: size.width / 2, y: (top + end) / 2)
    }

    private func room(_ scene: String, _ size: CGSize, _ tall: CGFloat) -> HousePlace? {
        DuaHouse.rooms[scene].map { HousePlace(on: $0.at, scale: tall / ($0.wide * 0.87), x: size.width / 2, y: tall * 0.53) }
    }

    private func find(_ id: String) -> DuaPart? {
        guard let book = store.book else { return nil }
        guard id == Self.saved else { return book.part(id) }
        let name = tr("duasSaved")
        return DuaPart(id: id, name: name, urduName: name, scene: "prayer", duas: store.saved.compactMap { book[$0] })
    }

    private func enter(_ id: String) {
        guard inside == nil, let its = find(id) else { return }
        inside = id
        shown = id
        Task {
            await pictures.enter(its.scene)
            guard inside == id else { return }
            withAnimation(still ? nil : .timingCurve(0.45, 0, 0.15, 1, duration: 0.82)) { near = 1 }
            if id == "home", !still { withAnimation(.easeInOut(duration: 0.9).delay(0.62)) { open = 1 } }
        }
    }

    private func leave() {
        inside = nil
        withAnimation(still ? nil : .timingCurve(0.45, 0, 0.15, 1, duration: 0.62)) { near = 0 } completion: {
            guard inside == nil else { return }
            shown = nil
            open = 0
        }
    }

    /// Those its paper goes through: the part's, as they were when it was opened.
    private func duas(_ reading: Dua) -> [Dua] {
        let all = shown.flatMap(find)?.duas ?? []
        return all.contains(reading) ? all : [reading]
    }

    // MARK: - What is over it

    @ToolbarContentBuilder
    private var bar: some ToolbarContent {
        if reading != nil {
            ToolbarItem(placement: .topBarLeading) { Button(tr("duasRollUp"), systemImage: "xmark") { paper.close() } }
            ToolbarItem(placement: .principal) { DuaPaperTitle(hand: paper) }
            ToolbarItem(placement: .topBarTrailing) { Button(tr("duasTextSize"), systemImage: "textformat.size") { sizing = true } }
        } else {
            if inside != nil, part == nil {
                ToolbarItem(placement: .topBarLeading) { Button(tr("back"), systemImage: "chevron.backward") { leave() } }
            }
            ToolbarItem(placement: .topBarTrailing) {
                Button(tr("search"), systemImage: "magnifyingglass") {
                    nav.go(.tab(.home))
                    nav.searchRequests += 1
                }
            }
        }
    }

    private func names(_ book: DuaBook, _ from: HousePlace) -> some View {
        ForEach(DuaBook.rooms, id: \.self) { id in
            if let its = book.part(id), let label = DuaHouse.labels[id] {
                RoomName(name: its.name(urdu: urdu), count: its.duas.count, now: id == now) { enter(id) }
                    .position(from.at(label))
            }
        }
    }

    /// What belongs to no room.
    private func forHeart(_ book: DuaBook, foot: CGFloat) -> some View {
        let others = book.parts.filter { !DuaBook.rooms.contains($0.id) }
        let all = others.filter { $0.id == now } + others.filter { $0.id != now }
        return VStack(alignment: .leading, spacing: 10) {
            Text(tr("duasForHeart")).homeFont(17, urdu: 20, .semibold, relativeTo: .headline).padding(.horizontal, 18).accessibilityAddTraits(.isHeader)
            ScrollView(.horizontal) {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 8) {
                        if !store.saved.isEmpty { HeartChip(name: tr("duasSaved"), count: store.saved.count, heart: true) { enter(Self.saved) } }
                        chips(all, 0)
                    }
                    HStack(spacing: 8) { chips(all, 1) }
                }
                .padding(.horizontal, HomeStyle.side)
            }
            .scrollIndicators(.hidden)
        }
        .padding(.top, 16)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Color(uiColor: .systemGroupedBackground), in: .rect(topLeadingRadius: 28, topTrailingRadius: 28, style: .continuous))
    }

    private func chips(_ all: [DuaPart], _ row: Int) -> some View {
        ForEach(Array(all.enumerated()).filter { $0.offset % 2 == row }, id: \.element.id) { _, its in
            HeartChip(name: its.name(urdu: urdu), count: its.duas.count, now: its.id == now) { enter(its.id) }
        }
    }

    private func list(_ its: DuaPart, foot: CGFloat) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .firstTextBaseline) {
                    Text(its.name(urdu: urdu)).homeFont(24, urdu: 27, .bold, relativeTo: .title2).accessibilityAddTraits(.isHeader)
                    Spacer()
                    Text(localNumber(its.duas.count)).homeFont(17, urdu: 17, relativeTo: .body).monospacedDigit().foregroundStyle(.secondary)
                }
                .padding(.horizontal, 10)
                .padding(.top, 18)
                .padding(.bottom, 12)
                if its.duas.isEmpty {
                    Text(tr("duasNoneSaved")).homeFont(16, urdu: 18, relativeTo: .body).foregroundStyle(.secondary).padding(.horizontal, 10)
                }
                LazyVStack(spacing: 0) {
                    ForEach(Array(its.duas.enumerated()), id: \.element.id) { i, dua in
                        DuaRow(number: i + 1, dua: dua, saved: store.saved.contains(dua.id), last: i == its.duas.count - 1, urdu: urdu) { reading = dua }
                    }
                }
                .background(HomeStyle.card, in: .rect(cornerRadius: HomeStyle.corner, style: .continuous))
                .clipShape(.rect(cornerRadius: HomeStyle.corner, style: .continuous))
            }
            .padding(.horizontal, HomeStyle.side)
            .padding(.bottom, foot + 24)
            .frame(maxWidth: HomeStyle.width)
            .frame(maxWidth: .infinity)
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .clipShape(.rect(topLeadingRadius: 28, topTrailingRadius: 28, style: .continuous))
    }
}

private struct RoomName: View {
    let name: String
    let count: Int
    let now: Bool
    let action: () -> Void
    @Environment(\.appLanguage) private var language

    var body: some View {
        Button(action: action) {
            HStack(spacing: 5) {
                Text(name).homeFont(14, urdu: 17, .semibold, relativeTo: .footnote)
                Text(localNumber(count)).homeFont(13, urdu: 13, relativeTo: .caption).monospacedDigit().opacity(0.62)
            }
            .environment(\.layoutDirection, language.rtl ? .rightToLeft : .leftToRight)
            .lineLimit(1)
            .fixedSize()
            .foregroundStyle(now ? .white : .primary)
            .padding(.horizontal, 11)
            .frame(height: 30)
            .background { if now { Capsule().fill(Color(hex: 0x125E5C)) } else { Color.clear.glassSurface(Capsule()) } }
            // What the finger finds is taller than what the eye does.
            .padding(.vertical, 7)
            .contentShape(.rect)
        }
        .buttonStyle(HomePress(scale: 0.93))
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .accessibilityElement(children: .combine)
    }
}

private struct HeartChip: View {
    let name: String
    let count: Int
    var now = false
    var heart = false
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if heart { Image(systemName: "heart.fill").font(.system(size: 14)).foregroundStyle(p.accent) }
                Text(name).homeFont(15, urdu: 18, .medium, relativeTo: .subheadline)
                Text(localNumber(count)).homeFont(14, urdu: 14, relativeTo: .footnote).monospacedDigit().opacity(0.62)
            }
            .lineLimit(1)
            .fixedSize()
            .foregroundStyle(now ? .white : .primary)
            .padding(.horizontal, 15)
            .frame(height: 42)
            .background(now ? Color(hex: 0x125E5C) : HomeStyle.card, in: .capsule)
            .contentShape(.capsule)
        }
        .buttonStyle(HomePress(scale: 0.95))
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .accessibilityElement(children: .combine)
    }
}

private struct DuaRow: View {
    let number: Int
    let dua: Dua
    let saved: Bool
    let last: Bool
    let urdu: Bool
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Text(localNumber(number)).homeFont(15, urdu: 15, .semibold, relativeTo: .subheadline).monospacedDigit().foregroundStyle(.secondary).frame(width: 30)
                Text(dua.title(urdu: urdu)).homeFont(17, urdu: 19, relativeTo: .body).lineLimit(2).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                if dua.times > 1 { Text(verbatim: "\(localNumber(dua.times))×").homeFont(15, urdu: 15, relativeTo: .subheadline).monospacedDigit().foregroundStyle(.secondary) }
                if saved { Image(systemName: "heart.fill").font(.system(size: 14)).foregroundStyle(p.accent) }
                Image(systemName: "chevron.forward").font(.system(size: 13, weight: .semibold)).foregroundStyle(.tertiary)
            }
            .foregroundStyle(.primary)
            .padding(.leading, 8)
            .padding(.trailing, 16)
            .padding(.vertical, 8)
            .frame(minHeight: 56)
            .contentShape(.rect)
        }
        .buttonStyle(DuaRowPress())
        .overlay(alignment: .bottom) { if !last { Divider().padding(.leading, 50) } }
        .accessibilityElement(children: .combine)
    }
}

private struct DuaRowPress: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.background(configuration.isPressed ? Color.primary.opacity(0.06) : .clear)
    }
}
