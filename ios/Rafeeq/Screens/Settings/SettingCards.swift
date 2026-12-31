import RafeeqCore
import SwiftUI

/// The four cards at the top of Settings, the things changed most, each showing what it opens: the
/// sky at the next prayer's time, the next reminder, a line of the Qur'an, and the place on a map
/// with the way from it to the Kaaba; and what is chosen now under its name.
struct SettingCards: View {
    let showLocation: () -> Void
    @Environment(Navigator.self) private var nav

    var body: some View {
        let s = RafeeqCore.Settings.shared
        let on = NotifKey.allCases.count(where: s.notifications.isEnabled)
        let reciter = QuranAudio.shared.selectedReciter
        // The method's own place, without its university: "Karachi · Hanafi".
        let method = tr(s.calcMethod.labelKey).components(separatedBy: s.language.rtl ? "، " : ", ").last ?? ""
        TimelineView(.everyMinute) { _ in
            let coming = comingTimes()
            let now = LocalDateTime.now()
            VStack(spacing: HomeStyle.gap) {
                HStack(spacing: HomeStyle.gap) {
                    DayCard(subtitle: "\(method) · \(tr(s.asrMethod.labelKey))", next: coming.first { $0.key.isDailyPrayer && now < $0.time }) { nav.push(.prayerAdvanced) }
                    ReminderCard(subtitle: tr("settingsNotificationsOn", localNumber(on)), next: comingReminder()) { nav.push(.notificationSettings) }
                }
                HStack(spacing: HomeStyle.gap) {
                    QuranCard(subtitle: s.language.rtl ? reciter.nativeName : reciter.englishName) { nav.push(.quranSettings) }
                    MapCard(subtitle: locationLabel(), east: (s.location?.longitude ?? 180) < 39.826206, action: showLocation)
                }
            }
        }
    }
}

private let liveCardHeight: CGFloat = 144

/// A card with its picture over all of it and its name and what is chosen at its foot, in [ink].
private struct LiveCard<Picture: View>: View {
    let title: String
    let subtitle: String
    let ink: Color
    let action: () -> Void
    @ViewBuilder let picture: Picture
    @ScaledMetric(relativeTo: .callout) private var scale: CGFloat = 1
    @Environment(\.appLanguage) private var language

    var body: some View {
        let height = liveCardHeight * min(max(scale, 1), 1.4)
        Button(action: action) {
            VStack(alignment: .leading, spacing: language.rtl ? 5 : 1) {
                Text(title).homeFont(16, urdu: 19, .semibold, relativeTo: .callout)
                Text(subtitle).homeFont(14, urdu: 15, relativeTo: .footnote).opacity(0.8)
            }
            .foregroundStyle(ink)
            .lineLimit(1)
            .minimumScaleFactor(0.75)
            .padding(EdgeInsets(top: 0, leading: 15, bottom: 12, trailing: 12))
            .frame(maxWidth: .infinity, minHeight: height, maxHeight: height, alignment: .bottomLeading)
            .background { picture.accessibilityHidden(true) }
            .homeCard()
        }
        .buttonStyle(HomePress(scale: 0.96))
    }
}

/// The sky at the next prayer's time, its moon as it is that day or its sun, with the time and the prayer's name.
private struct DayCard: View {
    let subtitle: String
    let next: (key: NotifKey, time: LocalDateTime)?
    let action: () -> Void
    @Environment(\.appLanguage) private var language

    var body: some View {
        let sky = LockSky(next?.key ?? .fajr)
        LiveCard(title: tr("prayerTimes"), subtitle: subtitle, ink: .white, action: action) {
            Canvas { c, size in draw(c, size, sky) }
                .overlay(alignment: .topLeading) {
                    if let next { time(next.key, next.time).padding(.leading, 15).padding(.top, 13) }
                }
        }
    }

    private func time(_ key: NotifKey, _ at: LocalDateTime) -> some View {
        let half = formatTime(at, RafeeqCore.Settings.shared.timeFormat, rtl: false).dropFirst(lockClock(at).count).trimmingCharacters(in: .whitespaces)
        return VStack(alignment: .leading, spacing: 1) {
            HStack(alignment: .firstTextBaseline, spacing: 3) {
                Text(verbatim: lockClock(at)).font(.system(size: 22, weight: .bold)).monospacedDigit().tracking(-0.6)
                if !half.isEmpty { Text(verbatim: half).font(.system(size: 12, weight: .semibold)) }
            }
            .environment(\.layoutDirection, .leftToRight)
            Text(tr("settingsNextPrayer", ReminderPlan.title(key, language, friday: at.date.isFriday)))
                .homeFont(13, urdu: 15, .medium, relativeTo: .footnote)
                .opacity(0.85)
        }
        .lineLimit(1)
        .foregroundStyle(.white)
        .dynamicTypeSize(...DynamicTypeSize.large)
    }

    private func draw(_ c: GraphicsContext, _ size: CGSize, _ sky: LockSky) {
        func x(_ at: CGFloat) -> CGFloat { language.rtl ? size.width - at : at }
        c.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(sky.card, startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))
        if sky.stars > 0 {
            // None behind the time.
            c.stars(sky.stars / 2, in: CGSize(width: size.width, height: size.height * 0.56)) { x($0.x) < 104 && $0.y < 66 }
        }
        let at = CGPoint(x: x(size.width - 36), y: 34)
        if sky.hasMoon {
            c.glow(at, 32, Color(hex: 0xFFEFC0).opacity(0.3))
            c.moon(at, 14, seenPhase(moonPhase(next?.time.date ?? LocalDateTime.now().date)))
        } else {
            c.glow(at, 34, Color(hex: 0xFFE7AE).opacity(0.5))
            c.fill(Path(circle: at, 12), with: .color(Color(hex: 0xFFE7AE)))
        }
        c.mosque(CGPoint(x: x(size.width - 31.5), y: size.height + 3), 0.3, Color(hex: 0x0A1026).opacity(0.75))
    }
}

/// The next reminder, small, on the card's own rose.
private struct ReminderCard: View {
    let subtitle: String
    let next: (key: NotifKey, time: LocalDateTime)?
    let action: () -> Void
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p

    var body: some View {
        LiveCard(title: tr("notification"), subtitle: subtitle, ink: p.dark ? .white : Color(hex: 0x111111), action: action) {
            LinearGradient(stops: [.init(color: Color(hex: p.dark ? 0x5A2B2A : 0xF9DEDB), location: 0), .init(color: Color(hex: p.dark ? 0x5A2B2A : 0xF9DEDB).opacity(0), location: 0.78)], startPoint: .top, endPoint: .bottom)
                .overlay(alignment: .top) { if let next { tile(next.key, next.time) } }
        }
    }

    private func tile(_ key: NotifKey, _ time: LocalDateTime) -> some View {
        HStack(spacing: 9) {
            AppLogo(size: 28, corner: 8)
            VStack(alignment: .leading, spacing: 0) {
                Text(ReminderPlan.title(key, language, friday: time.date.isFriday))
                    .homeFont(13, urdu: 14, .semibold, relativeTo: .caption)
                Text(ReminderPlan.body(key, language, city: nil, friday: time.date.isFriday).trimmingCharacters(in: CharacterSet(charactersIn: ".۔")))
                    .homeFont(12, urdu: 13, relativeTo: .caption)
                    .opacity(0.62)
            }
            .foregroundStyle(.black)
            .minimumScaleFactor(0.75)
            Spacer(minLength: 0)
        }
        .lineLimit(1)
        .padding(.horizontal, 10)
        .frame(height: 50)
        .background(.white.opacity(p.dark ? 0.93 : 1), in: .rect(cornerRadius: 16, style: .continuous))
        .padding(.horizontal, 12)
        .padding(.top, 16)
        .dynamicTypeSize(...DynamicTypeSize.large)
    }
}

/// The first words of Surah al-'Alaq as the reader writes them, on its page.
private struct QuranCard: View {
    let subtitle: String
    let action: () -> Void
    @Environment(\.palette) private var p

    /// The first three words of 96:1, letter for letter as in quran_indopak.json.
    private static let words = "\u{0627}\u{0650}\u{0642}\u{0652}\u{0631}\u{064E}\u{0627}\u{0652} \u{0628}\u{0650}\u{0627}\u{0633}\u{0652}\u{0645}\u{0650} \u{0631}\u{064E}\u{0628}\u{0651}\u{0650}\u{0643}\u{064E}"

    var body: some View {
        LiveCard(title: tr("settingsQuranReading"), subtitle: subtitle, ink: p.dark ? .white : Color(hex: 0x111111), action: action) {
            LinearGradient(stops: [.init(color: Color(hex: p.dark ? 0x4A3C1C : 0xF6E7C2), location: 0), .init(color: Color(hex: p.dark ? 0x211D14 : 0xFFFBF1), location: 0.55)], startPoint: .top, endPoint: .bottom)
                .overlay(alignment: .top) {
                    HStack(spacing: 9) {
                        ForEach(Self.words.split(separator: " "), id: \.self) { Text(verbatim: String($0)) }
                    }
                    .environment(\.layoutDirection, .rightToLeft)
                    .font(.custom(AppFont.khattName, fixedSize: 28))
                    .foregroundStyle(Color(hex: p.dark ? 0xF0DFB4 : 0x0A4A45))
                    .fixedSize()
                    .frame(height: 56)
                    .padding(.top, 15)
                }
        }
    }
}

/// The place on a map, with the way from it towards the Kaaba, on the map's left or, [east] of the place, its right.
private struct MapCard: View {
    let subtitle: String
    let east: Bool
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        LiveCard(title: tr("location"), subtitle: subtitle, ink: p.dark ? .white : Color(hex: 0x111111), action: action) {
            Canvas { c, size in draw(c, size) }
                .mask(LinearGradient(stops: [.init(color: .black, location: 0.46), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom))
        }
    }

    private func draw(_ c: GraphicsContext, _ size: CGSize) {
        let w = size.width, h = size.height, dark = p.dark
        func x(_ at: CGFloat) -> CGFloat { east ? w - at : at }
        func circle(_ at: CGPoint, _ r: CGFloat, _ color: Color) { c.fill(Path(circle: at, r), with: .color(color)) }
        c.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(hex: dark ? 0x1C2E30 : 0xDDF0EE)))
        var water = Path()
        water.move(to: CGPoint(x: -10, y: h * 0.86))
        water.addCurve(to: CGPoint(x: w + 10, y: h * 0.72), control1: CGPoint(x: w * 0.3, y: h * 0.6), control2: CGPoint(x: w * 0.45, y: h * 1.05))
        water.addLine(to: CGPoint(x: w + 10, y: h + 10))
        water.addLine(to: CGPoint(x: -10, y: h + 10))
        water.closeSubpath()
        c.fill(water, with: .color(Color(hex: dark ? 0x1D4450 : 0xA9D9E2)))
        let streets: [(CGFloat, CGFloat, CGFloat, CGFloat, CGFloat)] = [
            (7, -10, h * 0.3, w + 10, h * 0.5), (5, w * 0.3, -10, w * 0.42, h + 10), (5, w * 0.8, -10, w * 0.66, h + 10),
            (3, -10, h * 0.62, w * 0.38, h * 0.68), (3, w * 0.34, h * 0.12, w + 10, h * 0.16), (3, w * 0.1, -10, w * 0.14, h * 0.65),
        ]
        for (width, ax, ay, bx, by) in streets {
            var street = Path()
            street.addLines([CGPoint(x: ax, y: ay), CGPoint(x: bx, y: by)])
            c.stroke(street, with: .color(dark ? Color(hex: 0x34494C) : .white), style: StrokeStyle(lineWidth: width, lineCap: .round))
        }
        c.fill(Path(roundedRect: CGRect(x: w * 0.45, y: h * 0.2, width: w * 0.2, height: h * 0.17), cornerRadius: 4), with: .color(Color(hex: dark ? 0x2A5141 : 0xBFE3C6)))
        let here = CGPoint(x: w / 2, y: 46), kaaba = CGPoint(x: x(23), y: 23), green = dark ? p.accent : Color(hex: 0x0F7370)
        circle(here, 36, green.opacity(0.1))
        circle(here, 22, green.opacity(0.16))
        var way = Path()
        way.move(to: here)
        way.addQuadCurve(to: kaaba, control: CGPoint(x: x(w * 0.3), y: 6))
        c.stroke(way, with: .color(Color(hex: dark ? 0xE0B45C : 0xB8791C)), style: StrokeStyle(lineWidth: 2, lineCap: .round, dash: [0.1, 5.5]))
        circle(here, 9.5, .white)
        circle(here, 6.5, Color(hex: 0x0F7370))
        circle(kaaba, 13, .white)
        c.fill(Path(roundedRect: CGRect(x: kaaba.x - 6, y: kaaba.y - 5.5, width: 12, height: 11), cornerRadius: 2), with: .color(Color(hex: 0x111111)))
        c.fill(Path(CGRect(x: kaaba.x - 6, y: kaaba.y - 3, width: 12, height: 1.6)), with: .color(Color(hex: 0xD2A650)))
    }
}
