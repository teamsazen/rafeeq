import RafeeqCore
import SwiftUI

/*
 * The namaz guide: the five prayers with their rak'at, the complete guide to praying,
 * wudu, Janaza and the two Eid prayers, as the Android app's NamazScreens.kt and
 * NamazTabs.kt. Like there, the words are written in both languages in place.
 * This content needs a scholar's review before release.
 */

struct NamazStep: Sendable {
    let id: String
    let titleEn: String
    let titleUr: String
    let arabic: String?
    let urdu: String?
    let repeatCount: Int?
}

struct NamazPrayer: Sendable {
    let id: String
    let nameEn: String
    let nameUr: String
    let fard: Int
    let sunnah: Int
    let steps: [NamazStep]
}

struct WuduStep: Sendable {
    let step: Int
    let titleEn: String
    let titleUr: String
    let descriptionEn: String
    let descriptionUr: String
    let arabic: String?
    let repeatCount: Int?
}

/// namaz_prayers.json and wudu_steps.json, read once.
@MainActor @Observable
final class NamazStore {
    static let shared = NamazStore()
    private(set) var prayers: [NamazPrayer]?
    private(set) var wudu: [WuduStep]?

    func load() async {
        guard prayers == nil else { return }
        let loaded = await Task.detached { () -> ([NamazPrayer], [WuduStep]) in
            func read(_ name: String) -> [[String: Any]] {
                guard let url = Bundle.main.url(forResource: name, withExtension: "json"),
                      let data = try? Data(contentsOf: url) else { return [] }
                return (try? JSONSerialization.jsonObject(with: data)) as? [[String: Any]] ?? []
            }
            func text(_ o: [String: Any], _ key: String) -> String? { (o[key] as? String).flatMap { $0.isEmpty ? nil : $0 } }
            let prayers = read("namaz_prayers").map { o in
                NamazPrayer(
                    id: o["id"] as? String ?? "", nameEn: o["nameEn"] as? String ?? "", nameUr: o["nameUr"] as? String ?? "",
                    fard: o["rakaatFard"] as? Int ?? 0, sunnah: o["rakaatSunnah"] as? Int ?? 0,
                    steps: (o["components"] as? [[String: Any]] ?? []).map { c in
                        NamazStep(
                            id: c["id"] as? String ?? "", titleEn: c["titleEn"] as? String ?? "", titleUr: c["titleUr"] as? String ?? "",
                            arabic: text(c, "arabicText"), urdu: text(c, "urduTranslation"), repeatCount: c["repeatCount"] as? Int
                        )
                    }
                )
            }
            let wudu = read("wudu_steps").map { o in
                WuduStep(
                    step: o["step"] as? Int ?? 0, titleEn: o["titleEn"] as? String ?? "", titleUr: o["titleUr"] as? String ?? "",
                    descriptionEn: o["descriptionEn"] as? String ?? "", descriptionUr: o["descriptionUr"] as? String ?? "",
                    arabic: text(o, "arabicText"), repeatCount: o["repeatCount"] as? Int
                )
            }
            return (prayers, wudu)
        }.value
        prayers = loaded.0
        wudu = loaded.1
    }
}

/// Text in English and Urdu.
struct Bi: Sendable {
    let en: String
    let ur: String

    init(_ en: String, _ ur: String) {
        self.en = en
        self.ur = ur
    }

    @MainActor var get: String { RafeeqCore.Settings.shared.language == .urdu ? ur : en }
}

/// One step: a title, an optional Arabic text and its meaning or instruction.
struct PrayerStep: Sendable {
    let title: Bi
    let arabic: String?
    let text: Bi
    let repeatCount: Int?

    init(_ title: Bi, _ arabic: String?, _ text: Bi, repeat count: Int? = nil) {
        self.title = title
        self.arabic = arabic
        self.text = text
        repeatCount = count
    }

    init(_ title: Bi, text: Bi, repeat count: Int? = nil) {
        self.init(title, nil, text, repeat: count)
    }
}

private struct GuideStep {
    let id: String
    let titleEn: String
    let titleUr: String
    let english: String

    init(_ id: String, _ titleEn: String, _ titleUr: String, _ english: String) {
        self.id = id
        self.titleEn = titleEn
        self.titleUr = titleUr
        self.english = english
    }
}

private struct RakatPart {
    let type: String
    let count: Int

    func label(_ urdu: Bool) -> String {
        switch type {
        case "sunnah": urdu ? "سنت" : "Sunnah"
        case "fard": urdu ? "فرض" : "Fard"
        case "nafl": urdu ? "نفل" : "Nafl"
        case "witr": urdu ? "وتر" : "Witr"
        default: type
        }
    }
}

/// The rak'at of each prayer in order.
private func breakdown(_ prayer: NamazPrayer) -> [RakatPart] {
    switch prayer.id {
    case "fajr": [RakatPart(type: "sunnah", count: 2), RakatPart(type: "fard", count: 2)]
    case "duhr": [RakatPart(type: "sunnah", count: 4), RakatPart(type: "fard", count: 4), RakatPart(type: "sunnah", count: 2), RakatPart(type: "nafl", count: 2)]
    case "asr": [RakatPart(type: "sunnah", count: 4), RakatPart(type: "fard", count: 4)]
    case "maghrib": [RakatPart(type: "fard", count: 3), RakatPart(type: "sunnah", count: 2), RakatPart(type: "nafl", count: 2)]
    case "isha": [
        RakatPart(type: "sunnah", count: 4), RakatPart(type: "fard", count: 4), RakatPart(type: "sunnah", count: 2),
        RakatPart(type: "nafl", count: 2), RakatPart(type: "witr", count: 3), RakatPart(type: "nafl", count: 2),
    ]
    default: [prayer.sunnah > 0 ? RakatPart(type: "sunnah", count: prayer.sunnah) : nil, prayer.fard > 0 ? RakatPart(type: "fard", count: prayer.fard) : nil].compactMap { $0 }
    }
}

/// A page of the guides as a native inset grouped list, once the namaz data is read.
private struct NamazList<Content: View>: View {
    @ViewBuilder let content: () -> Content
    @State private var store = NamazStore.shared

    var body: some View {
        if store.prayers == nil {
            ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity).task { await store.load() }
        } else {
            List(content: content)
                .listStyle(.insetGrouped)
                .listSectionSpacing(.compact)
                .readableMargins()
                .modifier(GuideZoom())
        }
    }
}

/// The Namaz section's four pages.
private enum NamazTab: Int, CaseIterable, Identifiable {
    case namaz, janaza, fitr, adha

    var id: Int { rawValue }

    var label: Bi {
        switch self {
        case .namaz: Bi("Namaz", "نماز")
        case .janaza: Bi("Janaza", "جنازہ")
        case .fitr: Bi("Eid ul-Fitr", "عید الفطر")
        case .adha: Bi("Eid ul-Adha", "عید الاضحیٰ")
        }
    }
}

// ---------- The tabs ----------

/// The Namaz section under the system bar: daily prayers, Janaza, Eid ul-Fitr and Eid ul-Adha,
/// chosen with a tap at the top.
struct NamazScreen: View {
    @Environment(\.appLanguage) private var language
    @State private var page: NamazTab

    init(tab: Int = 0) { _page = State(initialValue: NamazTab(rawValue: tab) ?? .namaz) }

    var body: some View {
        VStack(spacing: 0) {
            Picker(Bi("Namaz", "نماز").get, selection: $page) {
                ForEach(NamazTab.allCases) { Text($0.label.get).tag($0) }
            }
            .pickerStyle(.segmented)
            .labelsHidden()
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .frame(maxWidth: ReadableWidth.list + 24)
            SegmentPager(selection: $page) { tab in
                switch tab {
                case .namaz: NamazList { dailyPrayers }
                case .janaza: NamazList { janaza }
                case .fitr: NamazList { eid(adha: false) }
                case .adha: NamazList { eid(adha: true) }
                }
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .settingsPageTitle(Bi("Namaz", "نماز").get)
    }

    @ViewBuilder private var dailyPrayers: some View {
        let prayers = NamazStore.shared.prayers ?? []
        Section { GuideCards().environment(\.textZoom, 1).cardRow() }
        Section {
            ForEach(prayers.indices, id: \.self) { i in
                PrayerTile(prayer: prayers[i])
            }
        } footer: {
            MihrabKey()
        }
    }

    @ViewBuilder private var janaza: some View {
        Note(text: janazaAbout.get)
        let darood = NamazStore.shared.prayers?.first?.steps.first { $0.id == "darood" }?.arabic
        Section {
            ForEach(janazaSteps.indices, id: \.self) { i in
                let step = janazaSteps[i]
                StepRow(number: i + 1, title: step.title.get, repeatCount: step.repeatCount,
                        arabic: step.arabic ?? (i == 2 ? darood : nil), words: step.text.get, arabicFirst: false)
            }
            DuaCard(number: janazaSteps.count + 1)
            ForEach(janazaEnd.indices, id: \.self) { i in
                let step = janazaEnd[i]
                StepRow(number: janazaSteps.count + 2 + i, title: step.title.get, repeatCount: step.repeatCount, arabic: step.arabic, words: step.text.get, arabicFirst: false)
            }
        }
    }

    @ViewBuilder private func eid(adha: Bool) -> some View {
        Note(text: eidAbout.get)
        let steps = eidSteps(adha)
        Section {
            ForEach(steps.indices, id: \.self) { i in
                let step = steps[i]
                StepRow(number: i + 1, title: step.title.get, repeatCount: step.repeatCount, arabic: step.arabic, words: step.text.get, arabicFirst: false)
            }
        }
        Sunnahs(items: eidSunnahs(adha))
        Section {
            StepRow(
                number: nil, title: adha ? Bi("Takbeer-e-Tashreeq", "تکبیرِ تشریق").get : Bi("Takbeer on the way", "راستے کی تکبیر").get,
                repeatCount: nil, arabic: TASHREEQ, words: (adha ? tashreeqAdha : tashreeqFitr).get, arabicFirst: false
            )
        }
    }
}

private let tashreeqAdha = Bi(
    "Said once after every fard prayer, from Fajr on 9 Dhul Hijjah to Asr on 13 Dhul Hijjah: men aloud, women quietly. Allah is the Greatest, Allah is the Greatest; there is no deity but Allah; Allah is the Greatest, Allah is the Greatest, and to Allah belongs all praise.",
    "9 ذوالحجہ کی فجر سے 13 ذوالحجہ کی عصر تک ہر فرض نماز کے بعد ایک بار کہنا: مرد بلند آواز سے، عورتیں آہستہ۔ اللہ سب سے بڑا ہے، اللہ سب سے بڑا ہے، اللہ کے سوا کوئی معبود نہیں، اللہ سب سے بڑا ہے، اللہ سب سے بڑا ہے، اور تمام تعریفیں اللہ ہی کے لیے ہیں۔"
)

private let tashreeqFitr = Bi(
    "Said quietly on the way to the Eid prayer: Allah is the Greatest, Allah is the Greatest; there is no deity but Allah; Allah is the Greatest, Allah is the Greatest, and to Allah belongs all praise.",
    "عید گاہ جاتے ہوئے آہستہ آواز سے کہیں: اللہ سب سے بڑا ہے، اللہ سب سے بڑا ہے، اللہ کے سوا کوئی معبود نہیں، اللہ سب سے بڑا ہے، اللہ سب سے بڑا ہے، اور تمام تعریفیں اللہ ہی کے لیے ہیں۔"
)

/// The complete guide: wudu, then each step of the prayer.
struct NamazGuideScreen: View {
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let urdu = language == .urdu
        NamazList {
            Section { GuideCards(prayer: false).environment(\.textZoom, 1).cardRow() }
            let components = Dictionary((NamazStore.shared.prayers?.first?.steps ?? []).map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
            let steps = guideSteps.compactMap { g in components[g.id].map { (g, $0) } }
            Section {
                ForEach(steps.indices, id: \.self) { i in
                    let (guide, step) = steps[i]
                    StepRow(number: i + 1, title: urdu ? guide.titleUr : guide.titleEn, repeatCount: step.repeatCount,
                            arabic: step.arabic, words: urdu ? (step.urdu ?? "") : guide.english)
                }
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .settingsPageTitle(urdu ? "مکمل نماز گائیڈ" : "Complete Namaz Guide")
    }
}

/// The steps of wudu.
struct WuduScreen: View {
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let urdu = language == .urdu
        NamazList {
            let steps = NamazStore.shared.wudu ?? []
            Section {
                ForEach(steps.indices, id: \.self) { i in
                    let step = steps[i]
                    StepRow(number: step.step, title: urdu ? step.titleUr : step.titleEn, repeatCount: step.repeatCount,
                            arabic: step.arabic, words: urdu ? step.descriptionUr : step.descriptionEn, arabicFirst: false, water: true)
                }
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .settingsPageTitle(urdu ? "وضو کا طریقہ" : "Wudu Guide")
    }
}

// ---------- Rows ----------

/// A prayer's row: its name and rak'at, and every rak'ah as a small mihrab, by kind and in the
/// order they are prayed.
private struct PrayerTile: View {
    let prayer: NamazPrayer
    @Environment(\.appLanguage) private var language

    var body: some View {
        let urdu = language == .urdu
        let parts = breakdown(prayer)
        let total = localNumber(parts.reduce(0) { $0 + $1.count })
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(urdu ? prayer.nameUr : prayer.nameEn)
                    .homeFont(18, urdu: 21, .semibold, relativeTo: .headline)
                Spacer(minLength: 8)
                Text(urdu ? "\(total) رکعت" : "\(total) rakat")
                    .homeFont(15, urdu: 17, relativeTo: .subheadline)
                    .foregroundStyle(Color.secondary)
            }
            WrapLayout(spacing: 16, lines: 12) {
                ForEach(parts.indices, id: \.self) { i in
                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 3) {
                            ForEach(0..<parts[i].count, id: \.self) { _ in Mihrab(type: parts[i].type) }
                        }
                        Text(verbatim: "\(localNumber(parts[i].count)) \(parts[i].label(urdu))")
                            .homeFont(14, urdu: 15, relativeTo: .footnote)
                            .foregroundStyle(Color.secondary)
                            .fixedSize()
                    }
                }
            }
        }
        .padding(.vertical, 5)
        .accessibilityElement(children: .combine)
    }
}

/// Views one after another, going on to a new line where the row is full.
private struct WrapLayout: Layout {
    let spacing: CGFloat
    let lines: CGFloat

    private func places(_ subviews: Subviews, _ width: CGFloat) -> ([CGPoint], CGSize) {
        var at = CGPoint.zero, tall: CGFloat = 0, wide: CGFloat = 0
        let points = subviews.map { view in
            let size = view.sizeThatFits(.unspecified)
            if at.x > 0, at.x + size.width > width { at = CGPoint(x: 0, y: at.y + tall + lines); tall = 0 }
            defer { at.x += size.width + spacing; tall = max(tall, size.height); wide = max(wide, at.x - spacing) }
            return at
        }
        return (points, CGSize(width: wide, height: at.y + tall))
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        places(subviews, proposal.width ?? .infinity).1
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (view, at) in zip(subviews, places(subviews, bounds.width).0) {
            view.place(at: CGPoint(x: bounds.minX + at.x, y: bounds.minY + at.y), proposal: .unspecified)
        }
    }
}

/// What the mihrabs' colours mean.
private struct MihrabKey: View {
    @Environment(\.appLanguage) private var language

    var body: some View {
        HStack(spacing: 16) {
            ForEach(["fard", "sunnah", "nafl", "witr"], id: \.self) { type in
                HStack(spacing: 6) {
                    Mihrab(type: type, width: 10)
                    Text(RakatPart(type: type, count: 1).label(language == .urdu))
                        .homeFont(14, urdu: 15, relativeTo: .footnote)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 8)
        .accessibilityHidden(true)
    }
}

/// One rak'ah: filled for a fard, light for a sunnah, dashed for a nafl and golden for a witr.
private struct Mihrab: View {
    let type: String
    var width: CGFloat = 13
    @Environment(\.palette) private var p

    var body: some View {
        let (fill, edge): (Color, Color) = switch type {
        case "fard": p.dark ? (Color(hex: 0x6CC4B8), Color(hex: 0x6CC4B8)) : (Color(hex: 0x0F5E59), Color(hex: 0x0F5E59))
        case "sunnah": p.dark ? (Color(hex: 0x24453F), Color(hex: 0x6CC4B8)) : (Color(hex: 0xCFE6E1), Color(hex: 0x0F7370))
        case "witr": (Color(hex: 0xE9C46A), Color(hex: p.dark ? 0xE9C46A : 0xB98A22))
        default: (.clear, p.dark ? .white.opacity(0.45) : Color(hex: 0x9AA5A3))
        }
        Canvas { c, size in
            let u = size.width / 15
            func at(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * u, y: y * u) }
            var arch = Path()
            arch.move(to: at(1, 24.4))
            arch.addLine(to: at(1, 11))
            arch.addCurve(to: at(7.5, 1), control1: at(1, 6), control2: at(5, 5))
            arch.addCurve(to: at(14, 11), control1: at(10, 5), control2: at(14, 6))
            arch.addLine(to: at(14, 24.4))
            arch.closeSubpath()
            c.fill(arch, with: .color(fill))
            c.stroke(arch, with: .color(edge), style: StrokeStyle(lineWidth: 1.3 * u, dash: type == "nafl" ? [2.4 * u, 1.9 * u] : []))
        }
        .frame(width: width, height: width * 1.72)
        .accessibilityHidden(true)
    }
}

/// The ways into the guides: how to pray, and wudu.
private struct GuideCards: View {
    var prayer = true
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language

    var body: some View {
        let urdu = language == .urdu
        HStack(spacing: HomeStyle.gap) {
            if prayer {
                PictureCard(title: urdu ? "نماز کا طریقہ" : "Namaz guide", subtitle: urdu ? "قدم بہ قدم" : "Step by step", art: .rug) { nav.push(.namazGuide) }
            }
            PictureCard(title: urdu ? "وضو کا طریقہ" : "Wudu guide", subtitle: urdu ? "نماز سے پہلے" : "Before prayer", art: .water, height: prayer ? 116 : 92) { nav.push(.wudu) }
        }
    }
}

/// A step's number on its star, its name, and how many times it is said or done: in drops of
/// water for wudu.
private struct StepTitle: View {
    let number: Int?
    let title: String
    var repeatCount: Int?
    var water = false
    @Environment(\.palette) private var p

    var body: some View {
        HStack(spacing: 10) {
            if let number { StarNumber(number: number) }
            Text(title)
                .homeFont(18, urdu: 21, .semibold, relativeTo: .headline)
                .foregroundStyle(p.name.text)
                .frame(maxWidth: .infinity, alignment: .leading)
            if let repeatCount, repeatCount > 1 {
                HStack(spacing: 5) {
                    if water {
                        HStack(spacing: 0) {
                            ForEach(0..<repeatCount, id: \.self) { _ in
                                Canvas { c, size in c.drop(CGPoint(x: size.width / 2, y: size.height / 2), size.height / 48, Color(hex: 0x2E93A8)) }
                                    .frame(width: 11, height: 15)
                            }
                        }
                        .accessibilityHidden(true)
                    }
                    Text(verbatim: "\(localNumber(repeatCount))×")
                        .font(.system(.subheadline, weight: .semibold))
                        .foregroundStyle(p.name.label)
                }
            }
        }
    }
}

/// What a step means, or how it is done.
private struct StepWords: View {
    let text: String
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        Text(text)
            .homeFont(17, urdu: 20, relativeTo: .body)
            .lineSpacing(language == .urdu ? 5 : 4)
            .foregroundStyle(p.name.text.opacity(0.8))
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 10)
    }
}

/// A row on the cream page the steps are written on, fine gold lines between them.
private struct PageRow: ViewModifier {
    @Environment(\.palette) private var p

    func body(content: Content) -> some View {
        content
            .padding(.vertical, 6)
            .listRowBackground(p.name.paper)
            .listRowSeparatorTint(NameTone.gold.opacity(0.4))
            .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
    }
}

/// A step of a prayer or of wudu on the page: its number and title, the Arabic and the meaning.
/// Wudu puts how it is done before the Arabic.
private struct StepRow: View {
    let number: Int?
    let title: String
    let repeatCount: Int?
    let arabic: String?
    let words: String
    var arabicFirst = true
    var water = false
    @Environment(\.palette) private var p

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            StepTitle(number: number, title: title, repeatCount: repeatCount, water: water)
            if arabicFirst { arabicText }
            if !words.isEmpty { StepWords(text: words) }
            if !arabicFirst { arabicText }
        }
        .modifier(PageRow())
    }

    @ViewBuilder private var arabicText: some View {
        if let arabic, !arabic.isEmpty {
            ArabicText(text: arabic, size: 29, color: p.name.ink).padding(.top, 10)
        }
    }
}

/// Arabic, right-aligned in the Quran font, never letter-spaced, with a little more room between
/// its words than the font leaves.
struct ArabicText: View {
    let text: String
    let size: CGFloat
    let color: Color
    var lineHeight: CGFloat = 1.75
    @Environment(\.textZoom) private var zoom

    var body: some View {
        let size = size * zoom
        Text(spaced(size))
            .font(AppFont.quran(size))
            .foregroundStyle(color)
            .lineSpacing(size * max(lineHeight - 1.5, 0))
            // In a right-to-left layout, leading is the right-hand edge.
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .environment(\.layoutDirection, .rightToLeft)
    }

    private func spaced(_ size: CGFloat) -> AttributedString {
        var words = AttributedString(text)
        for i in words.characters.indices where words.characters[i] == " " {
            words[i..<words.characters.index(after: i)].kern = size * 0.2
        }
        return words
    }
}

/// A note at the top of a tab.
private struct Note: View {
    let text: String
    @Environment(\.appLanguage) private var language

    var body: some View {
        Section {
            Text(text)
                .homeFont(16, urdu: 18, relativeTo: .callout)
                .lineSpacing(language == .urdu ? 4 : 3)
                .foregroundStyle(Color.secondary)
                .padding(.vertical, 6)
        }
    }
}

private struct Sunnahs: View {
    let items: [Bi]
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        Section {
            ForEach(items.indices, id: \.self) { i in
                Label {
                    Text(items[i].get)
                        .homeFont(16, urdu: 18, relativeTo: .callout)
                        .frame(maxWidth: .infinity, alignment: .leading)
                } icon: {
                    Image(systemName: "checkmark").fontWeight(.semibold).foregroundStyle(p.accent)
                }
            }
        } header: {
            SettingsSectionHeader(title: Bi("Sunnahs of Eid", "عید کی سنتیں").get)
        }
    }
}

/// Who the Janaza prayer is for; adult men and women share one dua.
private enum Deceased: Int, CaseIterable {
    case man, woman, boy, girl

    var label: Bi {
        switch self {
        case .man: Bi("Man", "مرد")
        case .woman: Bi("Woman", "عورت")
        case .boy: Bi("Boy", "لڑکا")
        case .girl: Bi("Girl", "لڑکی")
        }
    }
}

/// The third takbeer's dua, with a switch for who the prayer is for.
private struct DuaCard: View {
    let number: Int
    @Environment(\.palette) private var p
    @State private var who = Deceased.man

    var body: some View {
        // Man and woman share the dua, so it stays put between them.
        let shown: Deceased = who == .woman ? .man : who
        let (arabic, meaning, note): (String, Bi, Bi) = switch shown {
        case .boy: (DUA_BOY, boyMeaning, childNote)
        case .girl: (DUA_GIRL, girlMeaning, childNote)
        default: (DUA_ADULT, adultMeaning, adultNote)
        }
        VStack(alignment: .leading, spacing: 0) {
            StepTitle(number: number, title: Bi("3rd takbeer, then the dua for the deceased", "تیسری تکبیر، پھر میت کے لیے دعا").get)
            StepWords(text: Bi("Say Allahu Akbar without raising the hands, then read the dua:", "ہاتھ اٹھائے بغیر اللہ اکبر کہیں، پھر یہ دعا پڑھیں:").get)
            Spacer().frame(height: 12)
            Picker(Bi("For", "کس کے لیے").get, selection: $who.animation(.smooth)) {
                ForEach(Deceased.allCases, id: \.self) { Text($0.label.get).tag($0) }
            }
            .pickerStyle(.segmented)
            .labelsHidden()
            VStack(alignment: .leading, spacing: 0) {
                ArabicText(text: arabic, size: 29, color: p.name.ink, lineHeight: 1.9)
                StepWords(text: meaning.get)
                Text(note.get)
                    .homeFont(15, urdu: 17, .medium, relativeTo: .subheadline)
                    .foregroundStyle(p.accent)
                    .padding(.top, 8)
            }
            .padding(.top, 14)
            .id(shown)
            .transition(.asymmetric(insertion: .offset(y: 20).combined(with: .opacity), removal: .opacity))
        }
        .modifier(PageRow())
    }
}

// ---------- The words ----------

private let TAKBEER = "اللّٰهُ أَكْبَرُ"

private let SANA_JANAZA = "سُبْحَانَكَ اللّٰهُمَّ وَبِحَمْدِكَ وَتَبَارَكَ اسْمُكَ وَتَعَالٰى جَدُّكَ وَجَلَّ ثَنَاؤُكَ وَلَا إِلٰهَ غَيْرُكَ"

private let SANA = "سُبْحَانَكَ اللّٰهُمَّ وَبِحَمْدِكَ وَتَبَارَكَ اسْمُكَ وَتَعَالٰى جَدُّكَ وَلَا إِلٰهَ غَيْرُكَ"

private let SALAM = "السَّلَامُ عَلَيْكُمْ وَرَحْمَةُ اللّٰهِ"

private let TASHREEQ = "اللّٰهُ أَكْبَرُ اللّٰهُ أَكْبَرُ لَا إِلٰهَ إِلَّا اللّٰهُ وَاللّٰهُ أَكْبَرُ اللّٰهُ أَكْبَرُ وَلِلّٰهِ الْحَمْدُ"

private let janazaAbout = Bi(
    "Namaz-e-Janaza is Fard-e-Kifayah: if some Muslims offer it, the rest are freed of it. It is prayed standing, with four takbeers, without ruku or sajdah, and without Azan or Iqamah. The hands are raised only at the first takbeer.",
    "نمازِ جنازہ فرضِ کفایہ ہے: کچھ مسلمان ادا کر لیں تو باقی سب سے ذمہ داری ختم ہو جاتی ہے۔ یہ کھڑے ہو کر چار تکبیروں کے ساتھ پڑھی جاتی ہے، اس میں رکوع، سجدہ، اذان اور اقامت نہیں۔ ہاتھ صرف پہلی تکبیر پر اٹھائے جاتے ہیں۔",
)

private let janazaSteps = [
    PrayerStep(
        Bi("Niyyat (intention)", "نیت"),
        text: Bi(
            "Intend in the heart: \"I am offering the Janaza prayer with four takbeers, for Allah, as a dua for this deceased, behind this imam, facing the Qibla.\"",
            "دل میں نیت کریں: \"میں نمازِ جنازہ ادا کرتا ہوں چار تکبیروں کے ساتھ، واسطے اللہ تعالیٰ کے، دعا اس میت کے لیے، پیچھے اس امام کے، منہ کعبہ شریف کی طرف۔\"",
        ),
    ),
    PrayerStep(
        Bi("1st takbeer, then Sana", "پہلی تکبیر، پھر ثناء"),
        SANA_JANAZA,
        Bi(
            "Raise the hands to the ears, say Allahu Akbar and fold them. Then read Sana: Glory and praise be to You, O Allah. Blessed is Your name, exalted is Your majesty, sublime is Your praise, and there is no deity besides You.",
            "کانوں تک ہاتھ اٹھا کر اللہ اکبر کہیں اور ہاتھ باندھ لیں۔ پھر ثناء پڑھیں: اے اللہ! تو پاک ہے اور تیری ہی تعریف ہے، تیرا نام بابرکت ہے، تیری شان بلند ہے، تیری ثنا بڑی ہے، اور تیرے سوا کوئی معبود نہیں۔",
        ),
    ),
    // The Durood comes from the daily prayer's own step (namaz_prayers.json).
    PrayerStep(
        Bi("2nd takbeer, then Durood Ibrahimi", "دوسری تکبیر، پھر درودِ ابراہیمی"),
        nil,
        Bi(
            "Say Allahu Akbar without raising the hands, then read the Durood Ibrahimi, the same as in the daily prayer.",
            "ہاتھ اٹھائے بغیر اللہ اکبر کہیں، پھر وہی درودِ ابراہیمی پڑھیں جو نماز میں پڑھتے ہیں۔",
        ),
    ),
]

private let janazaEnd = [
    PrayerStep(
        Bi("4th takbeer, then Salam", "چوتھی تکبیر، پھر سلام"),
        SALAM,
        Bi(
            "Say Allahu Akbar, then turn the face to the right and to the left, saying Assalamu alaikum wa rahmatullah each time. The prayer is complete.",
            "اللہ اکبر کہیں، پھر دائیں اور بائیں جانب منہ پھیرتے ہوئے ہر بار السلام علیکم ورحمۃ اللہ کہیں۔ نماز مکمل ہو گئی۔",
        ),
    ),
]

private let DUA_ADULT = "اللّٰهُمَّ اغْفِرْ لِحَيِّنَا وَمَيِّتِنَا وَشَاهِدِنَا وَغَائِبِنَا وَصَغِيرِنَا وَكَبِيرِنَا وَذَكَرِنَا وَأُنْثَانَا، اللّٰهُمَّ مَنْ أَحْيَيْتَهُ مِنَّا فَأَحْيِهِ عَلَى الْإِسْلَامِ، وَمَنْ تَوَفَّيْتَهُ مِنَّا فَتَوَفَّهُ عَلَى الْإِيمَانِ"

private let DUA_BOY = "اللّٰهُمَّ اجْعَلْهُ لَنَا فَرَطًا وَاجْعَلْهُ لَنَا أَجْرًا وَذُخْرًا وَاجْعَلْهُ لَنَا شَافِعًا وَمُشَفَّعًا"

private let DUA_GIRL = "اللّٰهُمَّ اجْعَلْهَا لَنَا فَرَطًا وَاجْعَلْهَا لَنَا أَجْرًا وَذُخْرًا وَاجْعَلْهَا لَنَا شَافِعَةً وَمُشَفَّعَةً"

private let adultMeaning = Bi(
    "O Allah, forgive our living and our dead, those present and those absent, our young and our old, our men and our women. O Allah, whoever of us You keep alive, keep alive upon Islam, and whoever of us You take, take upon faith.",
    "اے اللہ! ہمارے زندوں اور مُردوں کو، حاضر اور غائب کو، چھوٹوں اور بڑوں کو، مردوں اور عورتوں کو بخش دے۔ اے اللہ! ہم میں سے جسے تو زندہ رکھے اسے اسلام پر زندہ رکھ، اور جسے موت دے اسے ایمان پر موت دے۔",
)

private let adultNote = Bi(
    "For an adult, man or woman, the same dua is read.",
    "بالغ مرد اور بالغ عورت دونوں کے لیے یہی دعا پڑھی جاتی ہے۔",
)

private let boyMeaning = Bi(
    "O Allah, make him a forerunner for us, make him a reward and a treasure for us, and make him one who intercedes for us and whose intercession is accepted.",
    "اے اللہ! اس بچے کو ہمارے لیے آگے جا کر سامان کرنے والا بنا، اسے ہمارے لیے اجر اور ذخیرہ بنا، اور اسے ہماری سفارش کرنے والا اور مقبول سفارش والا بنا۔",
)

private let girlMeaning = Bi(
    "O Allah, make her a forerunner for us, make her a reward and a treasure for us, and make her one who intercedes for us and whose intercession is accepted.",
    "اے اللہ! اس بچی کو ہمارے لیے آگے جا کر سامان کرنے والی بنا، اسے ہمارے لیے اجر اور ذخیرہ بنا، اور اسے ہماری سفارش کرنے والی اور مقبول سفارش والی بنا۔",
)

private let childNote = Bi(
    "For a child who had not reached puberty.",
    "نابالغ بچے کے لیے۔",
)

private let eidAbout = Bi(
    "The Eid prayer is two rak'at, Wajib, prayed in congregation with six extra takbeers: three in the first rak'ah and three in the second. There is no Azan or Iqamah. Its time is from about 20 minutes after sunrise until just before Zawal, and the khutbah comes after the prayer.",
    "عید کی نماز دو رکعت واجب ہے، جو جماعت کے ساتھ چھ زائد تکبیروں کے ساتھ پڑھی جاتی ہے: تین پہلی رکعت میں اور تین دوسری میں۔ اس کے لیے اذان اور اقامت نہیں۔ اس کا وقت طلوعِ آفتاب کے تقریباً بیس منٹ بعد سے زوال سے پہلے تک ہے، اور خطبہ نماز کے بعد ہوتا ہے۔",
)

private func eidSteps(_ adha: Bool) -> [PrayerStep] { [
    PrayerStep(
        Bi("Niyyat (intention)", "نیت"),
        text: adha ? Bi(
            "Intend in the heart: \"I am offering two rak'at Wajib of Eid ul-Adha with six extra takbeers, for Allah, behind this imam, facing the Qibla.\"",
            "دل میں نیت کریں: \"میں دو رکعت نمازِ عید الاضحیٰ واجب، چھ زائد تکبیروں کے ساتھ، واسطے اللہ تعالیٰ کے، پیچھے اس امام کے، منہ کعبہ شریف کی طرف ادا کرتا ہوں۔\"",
        ) : Bi(
            "Intend in the heart: \"I am offering two rak'at Wajib of Eid ul-Fitr with six extra takbeers, for Allah, behind this imam, facing the Qibla.\"",
            "دل میں نیت کریں: \"میں دو رکعت نمازِ عید الفطر واجب، چھ زائد تکبیروں کے ساتھ، واسطے اللہ تعالیٰ کے، پیچھے اس امام کے، منہ کعبہ شریف کی طرف ادا کرتا ہوں۔\"",
        ),
    ),
    PrayerStep(
        Bi("Takbeer-e-Tahreema, then Sana", "تکبیرِ تحریمہ، پھر ثناء"),
        SANA,
        Bi("Raise the hands to the ears, say Allahu Akbar, fold them and read Sana.", "کانوں تک ہاتھ اٹھا کر اللہ اکبر کہیں، ہاتھ باندھیں اور ثناء پڑھیں۔"),
    ),
    PrayerStep(
        Bi("Three extra takbeers", "تین زائد تکبیریں"),
        TAKBEER,
        Bi(
            "With the imam, say Allahu Akbar three times, raising the hands to the ears each time. After the first and second, let the hands hang at the sides; after the third, fold them.",
            "امام کے ساتھ تین بار اللہ اکبر کہیں اور ہر بار کانوں تک ہاتھ اٹھائیں۔ پہلی اور دوسری کے بعد ہاتھ چھوڑ دیں، تیسری کے بعد باندھ لیں۔",
        ),
        repeat: 3,
    ),
    PrayerStep(
        Bi("First rak'ah", "پہلی رکعت"),
        text: Bi(
            "Listen quietly as the imam recites Al-Fatiha and a surah, then do ruku and both sajdahs as in any prayer.",
            "امام سورۃ الفاتحہ اور کوئی سورت پڑھے گا، خاموشی سے سنیں، پھر عام نماز کی طرح رکوع اور دونوں سجدے کریں۔",
        ),
    ),
    PrayerStep(
        Bi("Second rak'ah: recitation, then three extra takbeers", "دوسری رکعت: قراءت، پھر تین زائد تکبیریں"),
        TAKBEER,
        Bi(
            "After the imam's recitation, say Allahu Akbar three times, raising the hands each time and letting them hang. At the fourth Allahu Akbar, go into ruku without raising the hands.",
            "امام کی قراءت کے بعد تین بار اللہ اکبر کہیں، ہر بار ہاتھ اٹھا کر چھوڑ دیں۔ چوتھی بار اللہ اکبر کہہ کر ہاتھ اٹھائے بغیر رکوع میں چلے جائیں۔",
        ),
        repeat: 3,
    ),
    PrayerStep(
        Bi("Complete the prayer", "نماز مکمل کریں"),
        SALAM,
        Bi(
            "Do both sajdahs, sit for Tashahhud, Durood and dua, and finish with salam to the right and to the left, as in any prayer.",
            "دونوں سجدے کریں، تشہد، درود اور دعا کے لیے بیٹھیں، اور عام نماز کی طرح دائیں اور بائیں سلام پھیر کر نماز مکمل کریں۔",
        ),
    ),
    PrayerStep(
        Bi("Khutbah", "خطبہ"),
        text: Bi(
            "After the prayer the imam gives the khutbah. Stay and listen to it in silence.",
            "نماز کے بعد امام خطبہ دیتا ہے۔ بیٹھے رہیں اور خاموشی سے سنیں۔",
        ),
    ),
]
}

private func eidSunnahs(_ adha: Bool) -> [Bi] { [
    Bi("Take a bath (ghusl) and use miswak", "غسل کرنا اور مسواک کرنا"),
    Bi("Wear your best clean clothes and use perfume", "اپنے بہترین صاف کپڑے پہننا اور خوشبو لگانا"),
    adha ? Bi("Eat nothing before the prayer; eat first from your qurbani", "نماز سے پہلے کچھ نہ کھانا، پہلے قربانی کا گوشت کھانا")
    : Bi("Eat something sweet, such as an odd number of dates, before leaving", "نماز کے لیے جانے سے پہلے کوئی میٹھی چیز، جیسے طاق کھجوریں، کھانا"),
    adha ? Bi("Say the takbeer aloud on the way to the prayer", "عید گاہ جاتے ہوئے بلند آواز سے تکبیر کہنا")
    : Bi("Pay Sadaqat-ul-Fitr before the prayer", "نماز سے پہلے صدقۂ فطر ادا کرنا"),
    adha ? Bi("Offer the qurbani after the Eid prayer", "عید کی نماز کے بعد قربانی کرنا")
    : Bi("Say the takbeer quietly on the way to the prayer", "عید گاہ جاتے ہوئے آہستہ آواز سے تکبیر کہنا"),
    Bi("Go early, and come back by a different way", "جلدی جانا اور واپسی پر دوسرا راستہ اختیار کرنا"),
]
}

private let FATIHA_EN = "All praise belongs to Allah, Lord of all worlds, the Most Compassionate, the Most Merciful, Master of the Day of Judgment. You alone we worship and You alone we ask for help. Guide us to the straight path, the path of those You have blessed, not those who earned anger nor those who went astray."

private let IKHLAS_EN = "Say: He is Allah, the One. Allah, the Eternal Refuge. He neither begets nor is born, and none is comparable to Him."

private let guideSteps = [
    GuideStep("takbeer", "Takbeer", "تکبیر", "Allah is the Greatest."),
    GuideStep("thana", "Sana", "ثناء", "Glory and praise are Yours, O Allah. Blessed is Your name, exalted is Your majesty, and there is no deity besides You."),
    GuideStep("tauz", "Ta'awwuz", "تعوذ", "I seek refuge in Allah from Satan, the rejected."),
    GuideStep("tasmiah", "Tasmiah", "تسمیہ", "In the name of Allah, the Most Compassionate, the Most Merciful."),
    GuideStep("fatiha", "Al-Fatiha", "الفاتحہ", FATIHA_EN),
    GuideStep("ameen", "Aameen", "آمین", "O Allah, accept this prayer."),
    GuideStep("surah_ikhlas", "Al-Ikhlas", "الاخلاص", IKHLAS_EN),
    GuideStep("ruku", "Ruku", "رکوع", "Glory be to my Lord, the Magnificent."),
    GuideStep("qiyam_ruku", "Standing From Ruku", "رکوع سے قیام", "Allah hears the one who praises Him."),
    GuideStep("response_qiyam", "Response", "جواب", "Our Lord, all praise belongs to You."),
    GuideStep("sajdah_1", "First Sajdah", "پہلا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep("jalsa_1", "Jalsa", "جلسہ", "Allah is the Greatest."),
    GuideStep("sajdah_2", "Second Sajdah", "دوسرا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep("second_rakat", "Second Raka - Standing", "دوسری رکعت کے لیے قیام", "Allah is the Greatest."),
    GuideStep("fatiha_2", "Al-Fatiha", "الفاتحہ", FATIHA_EN),
    GuideStep("surah_ikhlas", "Al-Ikhlas", "الاخلاص", IKHLAS_EN),
    GuideStep("ruku_2", "Ruku", "رکوع", "Glory be to my Lord, the Magnificent."),
    GuideStep("qiyam_ruku_2", "Standing From Ruku", "رکوع سے قیام", "Allah hears the one who praises Him."),
    GuideStep("response_qiyam_2", "Response", "جواب", "Our Lord, all praise belongs to You."),
    GuideStep("sajdah_1_2", "First Sajdah", "پہلا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep("jalsa_2", "Jalsa", "جلسہ", "Allah is the Greatest."),
    GuideStep("sajdah_2_2", "Second Sajdah", "دوسرا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep(
        "tashahhud", "Tashahhud", "تشہد",
        "All greetings, prayers, and pure words belong to Allah. Peace, mercy, and blessings of Allah be upon you, O Prophet. Peace be upon us and upon the righteous servants of Allah. I testify that there is no deity but Allah, and Muhammad ﷺ is His servant and messenger.",
    ),
    GuideStep(
        "darood", "Darood Sharif", "درود شریف",
        "O Allah, send mercy and blessings upon Muhammad ﷺ and the family of Muhammad ﷺ as You sent mercy and blessings upon Ibrahim and the family of Ibrahim. Surely You are Praiseworthy and Glorious.",
    ),
    GuideStep(
        "dua", "Dua", "دعا",
        "O Allah, I seek refuge in You from the punishment of Hell, the punishment of the grave, the trials of life and death, and the evil trial of the Dajjal.",
    ),
    GuideStep("salam_right", "Salam - Turn Right", "سلام - دائیں جانب", "Peace and the mercy of Allah be upon you."),
    GuideStep("salam_left", "Salam - Turn Left", "سلام - بائیں جانب", "Peace and the mercy of Allah be upon you."),
]

