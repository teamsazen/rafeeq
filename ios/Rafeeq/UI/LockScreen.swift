import RafeeqCore
import SwiftUI

/*
 * A reminder as the phone will show it: over the lock screen, the sky of its own time of the
 * day behind it. On the notifications' pages and, smaller, on Settings' cards. As the Android
 * app's LockScreen.kt, but for the clock, which is each phone's own.
 */

/// The sky when a reminder comes: [page] down a whole page to its pale foot, [card] down a small
/// card with white words on it, and the [hills].
enum LockSky {
    case dawn, day, afternoon, dusk, night

    init(_ key: NotifKey) {
        self = switch key {
        case .suhoor, .fajr, .sunrise: .dawn
        case .eid, .noon, .dhuhr: .day
        case .asr: .afternoon
        case .sunset, .iftar, .maghrib: .dusk
        case .isha, .tahajjud: .night
        }
    }

    var page: Gradient { Gradient(colors: pageColors.map { Color(hex: $0) }) }
    var card: Gradient { Gradient(colors: cardColors.map { Color(hex: $0) }) }
    var hills: Color { Color(hex: hillColor) }
    /// What the words at a card's foot are written in.
    var foot: Color { self == .night ? .white : Color(hex: 0x111111) }
    var hasMoon: Bool { self == .dawn || self == .night }

    private var pageColors: [UInt32] {
        switch self {
        case .dawn: [0x1B2A5A, 0x7A6FA8, 0xF2B48C, 0xFBE3BE]
        case .day: [0x1F5FA8, 0x4C8FCB, 0xA9D0EA, 0xF3E3C4]
        case .afternoon: [0x2B5C9A, 0x7F8FC0, 0xF3B98A, 0xFBDDB0]
        case .dusk: [0x2C2F6B, 0x8D5C93, 0xF0956B, 0xFAC98A]
        case .night: [0x0A1030, 0x1E2A5C, 0x444C88, 0x7A78B0]
        }
    }
    private var cardColors: [UInt32] {
        switch self {
        case .dawn: [0x0C1330, 0x2B3A74, 0x8A78AE]
        case .day: [0x184E8F, 0x2F74B5, 0x4A8BC2]
        case .afternoon: [0x264F88, 0x5F6FA6, 0xB0694A]
        case .dusk: [0x23265A, 0x7D4F86, 0xC0664F]
        case .night: [0x0A1030, 0x1E2A5C, 0x4C5490]
        }
    }
    private var hillColor: UInt32 {
        switch self {
        case .dawn: 0x7A5C7C
        case .day: 0x6D8FA8
        case .afternoon: 0x9A6A5C
        case .dusk: 0x6E3F5E
        case .night: 0x262C5C
        }
    }
    var stars: Int {
        switch self {
        case .dawn: 44
        case .day, .afternoon: 0
        case .dusk: 16
        case .night: 60
        }
    }
}

/// "05:35", as a lock screen's clock has it: in the chosen format, without AM or PM.
@MainActor func lockClock(_ at: LocalDateTime) -> String {
    String(formatTime(at, RafeeqCore.Settings.shared.timeFormat, rtl: false).prefix { $0 != " " && $0 != "\u{202F}" })
}

/// How far a page under the lock screen's sky has scrolled, kept apart so that only the sky and the title follow it.
@MainActor @Observable
final class LockScroll {
    /// The date's own place on the screen, and the foot of the bar over it.
    var row: CGFloat?
    var bar: CGFloat = 0
    /// How far up the page has gone, as the list itself says it (from iOS 18).
    var offset: CGFloat?
    /// The same however it is known; under 0 while it is pulled down.
    var up: CGFloat { offset ?? row.map { bar + 4 - $0 } ?? 0 }
    /// From 0 at the top to 1 once the sky has left the bar.
    var gone: CGFloat { min(max(up / 80, 0), 1) }
}

/// The sky at the top of a page, gone by its foot, where the page's own ground is.
private struct LockScreenSky: View {
    let sky: LockSky
    let date: LocalDate
    let scroll: LockScroll

    var body: some View {
        let up = scroll.up
        Canvas { c, size in draw(c, size) }
            .frame(height: scroll.bar + 292 + max(-up, 0))
            .mask(LinearGradient(stops: [.init(color: .black, location: 0.62), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom))
            .offset(y: -max(up, 0))
            .accessibilityHidden(true)
    }

    private func draw(_ c: GraphicsContext, _ size: CGSize) {
        c.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(sky.page, startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))
        if sky.stars > 0 { c.stars(sky.stars, in: CGSize(width: size.width, height: size.height * 0.36)) { _ in false } }
        if sky.hasMoon {
            let at = CGPoint(x: size.width * 0.85, y: size.height * 0.33)
            c.glow(at, 36, Color(hex: 0xFFEFC0).opacity(0.22))
            c.moon(at, 15, seenPhase(moonPhase(date)))
        }
        let w = size.width / 393
        func hill(_ up: CGFloat, _ alpha: Double, _ curves: [(CGFloat, CGFloat, CGFloat, CGFloat, CGFloat, CGFloat)]) {
            let y = size.height - up
            var path = Path()
            path.move(to: CGPoint(x: -5 * w, y: size.height))
            path.addLine(to: CGPoint(x: -5 * w, y: y))
            for (ax, ay, bx, by, x, dy) in curves {
                path.addCurve(to: CGPoint(x: x * w, y: y + dy), control1: CGPoint(x: ax * w, y: y + ay), control2: CGPoint(x: bx * w, y: y + by))
            }
            path.addLine(to: CGPoint(x: 400 * w, y: size.height))
            path.closeSubpath()
            c.fill(path, with: .color(sky.hills.opacity(alpha)))
        }
        hill(74, 0.4, [(70, -32, 120, 6, 200, -12), (280, -30, 330, -40, 400, -12)])
        hill(46, 0.5, [(80, -28, 170, 6, 260, -14), (350, -34, 360, -22, 400, -10)])
    }
}

/// The notification itself, the same on both phones: the app's chosen icon, its title and words.
private struct ReminderTile: View {
    let key: NotifKey
    let time: LocalDateTime
    @Environment(\.appLanguage) private var language

    var body: some View {
        HStack(spacing: 12) {
            AppLogo(size: 40, corner: 10)
            VStack(alignment: .leading, spacing: language.rtl ? 5 : 1) {
                HStack {
                    Text(ReminderPlan.title(key, language, friday: time.date.isFriday))
                        .homeFont(16, urdu: 18, .semibold, relativeTo: .callout)
                    Spacer(minLength: 8)
                    Text(tr("homeNow"))
                        .homeFont(13, urdu: 14, relativeTo: .footnote)
                        .foregroundStyle(.black.opacity(0.55))
                }
                .lineLimit(1)
                Text(ReminderPlan.body(key, language, city: RafeeqCore.Settings.shared.location?.city, friday: time.date.isFriday))
                    .homeFont(16, urdu: 17, relativeTo: .callout)
                    .lineLimit(2)
            }
        }
        .foregroundStyle(.black)
        .padding(EdgeInsets(top: 13, leading: 14, bottom: 13, trailing: 15))
        .background(.white.opacity(0.93), in: .rect(cornerRadius: HomeStyle.corner, style: .continuous))
    }
}

/// The date, the clock at the minute the reminder comes ([at]), and the reminder under them.
private struct ReminderOnLock: View {
    let key: NotifKey
    let time: LocalDateTime
    let at: LocalDateTime
    @Environment(\.appLanguage) private var language

    var body: some View {
        VStack(spacing: 0) {
            Text(verbatim: day)
                .homeFont(15, urdu: 18, .medium, relativeTo: .subheadline)
                .foregroundStyle(.white.opacity(0.92))
            Text(verbatim: lockClock(at))
                .font(.system(size: 66, weight: .bold))
                .monospacedDigit()
                .tracking(-1.5)
                .foregroundStyle(.white)
                .padding(.bottom, 16)
            ReminderTile(key: key, time: time)
        }
        .lineLimit(1)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    private var day: String {
        let calendar = Calendar(identifier: .gregorian)
        let date = calendar.date(from: DateComponents(year: at.date.year, month: at.date.month, day: at.date.day)) ?? .now
        let style = Date.FormatStyle(locale: Locale(identifier: language.code), calendar: calendar)
        return "\(date.formatted(style.weekday(.wide)))\(language.rtl ? "، " : ", ")\(at.date.day) \(date.formatted(style.month(.wide)))"
    }
}

/// A list of notifications' settings under the sky one of them comes in, whose bar turns to the
/// page's own colour as it scrolls; a plain list when there is none to show.
struct ReminderPage<Content: View>: View {
    let title: String
    let next: (key: NotifKey, time: LocalDateTime)?
    @ViewBuilder let content: Content
    @State private var scroll = LockScroll()
    @State private var onSky = true

    var body: some View {
        if let next {
            let at = next.time.plusMinutes(-RafeeqCore.Settings.shared.notifications.timing.minutesEarlier)
            List {
                Section {
                    ReminderOnLock(key: next.key, time: next.time, at: at)
                        .onGeometryChange(for: CGFloat.self) { $0.frame(in: .global).minY } action: { scroll.row = $0 }
                        .cardRow(bottom: 16)
                }
                content
            }
            .listSectionSpacing(.compact)
            .readableMargins()
            .contentMargins(.top, 4, for: .scrollContent)
            .modifier(ListOffset { scroll.offset = $0 })
            .onChange(of: scroll.gone < 0.5) { onSky = $1 }
            .onGeometryChange(for: CGFloat.self) { $0.safeAreaInsets.top } action: { scroll.bar = $0 }
            .scrollContentBackground(.hidden)
            .background(alignment: .top) {
                ZStack(alignment: .top) {
                    Color(uiColor: .systemGroupedBackground)
                    LockScreenSky(sky: LockSky(next.key), date: at.date, scroll: scroll)
                }
                .ignoresSafeArea()
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .principal) { LockTitle(title: title, scroll: scroll) } }
            .toolbarColorScheme(onSky ? .dark : nil, for: .navigationBar)
            .onChange(of: onSky, initial: true) { SkyUnderClock.shared.now = onSky }
            .onAppear { SkyUnderClock.shared.now = onSky }
            .onDisappear { SkyUnderClock.shared.now = false }
        } else {
            List { content }
                .listSectionSpacing(.compact)
                .readableMargins()
                .settingsPageTitle(title)
        }
    }
}

/// Tells [action] how far the list has gone up: its first row's own place is no longer told once
/// a quick scroll has taken it off the screen.
private struct ListOffset: ViewModifier {
    let action: (CGFloat) -> Void

    func body(content: Content) -> some View {
        if #available(iOS 18, *) {
            content.onScrollGeometryChange(for: CGFloat.self) { $0.contentOffset.y + $0.contentInsets.top } action: { action($1) }
        } else {
            content
        }
    }
}

/// Whether a sky lies under the phone's own clock, which is then white: the app's own light theme
/// otherwise keeps it black (RootView lets go of it meanwhile; the window still has it).
@MainActor @Observable
final class SkyUnderClock {
    static let shared = SkyUnderClock()
    var now = false
}

/// The page's name in the bar: white over the sky, then the page's own ink.
private struct LockTitle: View {
    let title: String
    let scroll: LockScroll
    @Environment(\.palette) private var p

    var body: some View {
        ZStack {
            Text(title).foregroundStyle(.white).opacity(scroll.gone < 0.5 ? 1 : 0).accessibilityHidden(true)
            Text(title).foregroundStyle(p.dark ? .white : .black).opacity(scroll.gone < 0.5 ? 0 : 1)
        }
        .animation(.easeOut(duration: 0.15), value: scroll.gone < 0.5)
        .settingsFont(.headline)
        .lineLimit(1)
    }
}
