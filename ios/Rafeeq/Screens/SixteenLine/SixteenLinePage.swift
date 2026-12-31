import CoreText
import RafeeqCore
import SwiftUI

/// One page of the 16 line mushaf: cream paper inside the braid of the names' pages, ruled in
/// gold, in the DigitalKhatt IndoPak font. Its lines are drawn on one canvas, far lighter than a
/// text view per word, so pages turn without a hitch.
struct SixteenLinePage: View {
    let quran: SixteenLineQuran
    let page: Int
    /// The surah and page, read out for the drawing.
    let label: String
    /// The line a jump landed on, tinted for a moment.
    var highlightLine: Int?
    /// The ayah being recited, lit.
    var playing: Int?
    /// Gets the ayah tapped, as surah * 1000 + ayah.
    var onAyahTap: (Int) -> Void = { _ in }
    @Environment(\.palette) private var p

    var body: some View {
        let tone = p.name
        GeometryReader { geo in
            let places = PagePlacesCache.get(quran, page, geo.size)
            ZStack(alignment: .topLeading) {
                if let highlightLine, places.lines.indices.contains(highlightLine) {
                    LineGlow(landing: true)
                        .frame(height: places.lineHeight)
                        .offset(y: places.lineTop(highlightLine))
                        .id("\(page)-\(highlightLine)")
                }
                if let playing { recited(playing, places).id(playing) }
                PageCanvas(places: places)
                ForEach(Array(quran.pages[page - 1].enumerated()), id: \.offset) { index, line in
                    switch line {
                    case .surahName(let surah):
                        SurahBanner(surah: surah, bismillah: quran.bismillahInBanner(page, index), height: places.lineHeight)
                            .offset(y: places.lineTop(index))
                    case .bismillah:
                        BismillahShape(style: pageHand).fill(tone.text)
                            .padding(.horizontal, 60)
                            .padding(.vertical, 4)
                            .frame(height: places.lineHeight)
                            .offset(y: places.lineTop(index))
                            .allowsHitTesting(false)
                    case .ayahs: EmptyView()
                    }
                }
            }
            .frame(width: geo.size.width, height: geo.size.height, alignment: .topLeading)
            .contentShape(Rectangle())
            .onTapGesture(coordinateSpace: .local) { point in
                if let key = places.ayah(at: point) { onAyahTap(key) }
            }
        }
        // The page reads right to left by its own measure, whatever the app's language.
        .environment(\.layoutDirection, .leftToRight)
        .padding(.horizontal, 22)
        .padding(.vertical, 23)
        .background { NameBraid(tone: tone, edge: 12, band: 9) }
        .background(tone.paper)
        .clipShape(.rect(cornerRadius: 18, style: .continuous))
        .padding(.horizontal, 6)
        .padding(.bottom, 6)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label)
    }

    /// One band under the whole ayah on each of its lines, from its first word there to its last.
    private func recited(_ ayah: Int, _ places: PagePlaces) -> some View {
        ZStack(alignment: .topLeading) {
            ForEach(places.lines.indices, id: \.self) { i in
                if let band = places.lines[i]?.band(ayah) {
                    LineGlow(landing: false)
                        .frame(width: band.upperBound - band.lowerBound, height: places.lineHeight - 4)
                        .offset(x: band.lowerBound, y: places.lineTop(i) + 2)
                }
            }
        }
    }
}

/// A line's tint: where a jump landed, which fades away, or the ayah being recited, which fades in.
private struct LineGlow: View {
    let landing: Bool
    @State private var shown: Bool

    init(landing: Bool) {
        self.landing = landing
        _shown = State(initialValue: landing)
    }

    var body: some View {
        RoundedRectangle(cornerRadius: 7, style: .continuous)
            .fill(NameTone.gold.opacity(landing ? 0.3 : 0.26))
            .opacity(shown ? 1 : 0)
            .allowsHitTesting(false)
            .task {
                if landing {
                    try? await Task.sleep(for: .milliseconds(1540))
                    withAnimation(.easeInOut(duration: 1.26)) { shown = false }
                } else {
                    withAnimation(.easeOut(duration: 0.26)) { shown = true }
                }
            }
    }
}

/// The lines, ruled like a printed mushaf.
private struct PageCanvas: View {
    let places: PagePlaces
    @Environment(\.palette) private var p

    var body: some View {
        let ink = UIColor(p.name.text).cgColor, ring = UIColor(p.name.label).cgColor
        Canvas { context, size in
            for (index, line) in places.lines.enumerated() {
                let top = places.lineTop(index)
                // A hairline under every line but the last.
                if index < places.lines.count - 1 {
                    context.fill(Path(CGRect(x: 2, y: top + places.lineHeight - 0.35, width: size.width - 4, height: 0.7)), with: .color(NameTone.gold.opacity(0.38)))
                }
                guard let line else { continue }
                let baseline = top + places.lineHeight * 0.5 + places.fontSize * 0.29
                context.withCGContext { cg in
                    for (i, word) in line.words.enumerated() {
                        cg.saveGState()
                        cg.setFillColor(word.end ? ring : ink)
                        cg.translateBy(x: line.lefts[i], y: baseline)
                        cg.scaleBy(x: line.squeeze, y: -1)
                        cg.textPosition = .zero
                        CTLineDraw(line.set[i], cg)
                        cg.restoreGState()
                    }
                }
            }
        }
        .allowsHitTesting(false)
    }
}

/// The bismillah's hand here: the one chosen in the reader, but for the tall Nastaleeq, too small to read on one line.
@MainActor private var pageHand: BismillahStyle {
    let hand = RafeeqCore.Settings.shared.quranView.bismillah
    return hand == .nastaleeq ? .thuluth : hand
}

/// The surah's name in calligraphy on a green band with a gold line, beside its bismillah when
/// the page has no line for that.
private struct SurahBanner: View {
    let surah: Int
    let bismillah: Bool
    let height: CGFloat
    @Environment(\.palette) private var p

    var body: some View {
        HStack(spacing: 0) {
            if bismillah {
                Spacer(minLength: 0)
                written
                Spacer(minLength: 0)
                diamond.frame(width: 24)
                Spacer(minLength: 0)
                name
                Spacer(minLength: 0)
            } else {
                mark
                Spacer(minLength: 0)
                name
                Spacer(minLength: 0)
                mark
            }
        }
        .padding(.horizontal, bismillah ? 10 : 22)
        .frame(maxWidth: .infinity)
        .frame(height: height - 4)
        .background {
            Capsule().fill(p.name.band)
            Capsule().inset(by: 3).stroke(NameTone.gold, lineWidth: 1)
        }
        .padding(.horizontal, 4)
        .padding(.vertical, 2)
        .allowsHitTesting(false)
    }

    private var name: some View { SurahCalligraphy(surah: surah, size: height * 0.84, color: NameTone.starInk) }

    /// As tall as the band allows, or as wide as the name leaves room for.
    private var written: some View {
        let hand = pageHand, box = Calligraphy.bismillah(hand).box, tall = max(0, height - 15)
        return BismillahShape(style: hand).fill(NameTone.starInk)
            .frame(maxWidth: tall * box.width / box.height)
            .frame(height: tall)
            .layoutPriority(1)
    }

    private var diamond: some View {
        Rectangle().frame(width: 7, height: 7).rotationEffect(.degrees(45)).foregroundStyle(NameTone.gold)
    }

    private var mark: some View {
        HStack(spacing: 7) {
            Circle().frame(width: 3.2, height: 3.2)
            diamond
            Circle().frame(width: 3.2, height: 3.2)
        }
        .foregroundStyle(NameTone.gold)
    }
}
