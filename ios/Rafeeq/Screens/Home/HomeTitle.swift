import RafeeqCore
import SwiftUI

/// The top of Home: the app's name, and the day under it in both calendars with the place. A
/// tap on them offers the Hijri correction and the location.
struct HomeTitle: View {
    let date: LocalDate
    let correctHijri: () -> Void
    @Environment(\.appLanguage) private var language

    static let height: CGFloat = 52

    var body: some View {
        let settings = RafeeqCore.Settings.shared
        let place = settings.location.map { $0.city.flatMap { $0.isEmpty ? nil : $0 } ?? $0.country } ?? tr("locationNotSet")
        VStack(alignment: .leading, spacing: 0) {
            Text(tr("appTitle"))
                .homeFont(30, urdu: 27, .bold, relativeTo: .title)
                .accessibilityAddTraits(.isHeader)
            Menu {
                Button(tr("hijriCorrection"), systemImage: "calendar", action: correctHijri)
                Button(tr("location"), systemImage: "location", action: LocationSheet.shared.show)
            } label: {
                Text([weekday, hijri(settings), place].compactMap { $0 }.joined(separator: " · "))
                    .homeFont(14, urdu: 14, relativeTo: .subheadline)
                    .foregroundStyle(Color.secondary)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.75)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .frame(maxWidth: .infinity, minHeight: Self.height, alignment: .leading)
        // Room for the two round buttons that stay beside it.
        .padding(.trailing, 112)
        .padding(.leading, 8)
        .padding(.bottom, 6)
    }

    /// "Tue 29 Dec".
    private var weekday: String {
        let calendar = Calendar(identifier: .gregorian)
        let day = calendar.date(from: DateComponents(year: date.year, month: date.month, day: date.day)) ?? Date()
        let style = Date.FormatStyle(locale: Locale(identifier: language.code), calendar: calendar)
        return "\(day.formatted(style.weekday(.abbreviated))) \(localNumber(date.day)) \(day.formatted(style.month(.abbreviated)))"
    }

    /// "20 Rajab 1448".
    private func hijri(_ settings: RafeeqCore.Settings) -> String? {
        settings.hijriCorrection.hijri(date).map { "\(localNumber($0.day)) \(hijriMonth($0.month)) \(localNumber($0.year))" }
    }
}

/// Home's two round buttons, search and Insights, in the system's glass: beside the title, and
/// still there once it has scrolled away, when the small title joins them on the bar's fade.
struct HomeTopBar: View {
    let collapsed: Bool
    let search: () -> Void
    let insights: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Text(tr("appTitle"))
                .settingsFont(.headline)
                .opacity(collapsed ? 1 : 0)
                .offset(y: collapsed ? 0 : 6)
                .accessibilityHidden(true)
            Spacer(minLength: 0)
            GlassIconButton(item: InlineBarButton(title: tr("search"), symbol: "magnifyingglass", action: search))
            GlassIconButton(item: InlineBarButton(title: tr("insights"), symbol: "chart.bar.xaxis", action: insights))
        }
        .padding(.horizontal, HomeStyle.side + 8)
        .frame(height: HomeTitle.height)
        .frame(maxWidth: HomeStyle.width + 2 * HomeStyle.side)
        .frame(maxWidth: .infinity)
        .padding(.bottom, collapsed ? 10 : 0)
        .background {
            Rectangle()
                .fill(.bar)
                .mask(LinearGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.7), .init(color: .clear, location: 1)],
                                     startPoint: .top, endPoint: .bottom))
                .ignoresSafeArea(edges: .top)
                .opacity(collapsed ? 1 : 0)
                .allowsHitTesting(false)
        }
        .animation(.smooth(duration: 0.25), value: collapsed)
    }
}
