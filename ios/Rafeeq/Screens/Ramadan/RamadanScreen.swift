import RafeeqCore
import SwiftUI

/// Ramadan's page, there the whole year: the coming one first (or the one that is on, at today),
/// and any other, past or to come, from the years at its top. Over a dusk with its lanterns: a day
/// from suhoor to iftar, then all its days with their times, the duas, and the Hijri correction. A
/// tap on a day brings it to the top. RamadanMotion is how it moves. As the Android app's RamadanScreen.kt.
struct RamadanScreen: View {
    /// Nothing chosen is the coming year, and its day that is today or its first.
    @State private var chosenYear: Int?
    @State private var chosenDay: Int?
    /// How tall the names and years over the card are, for the sky behind them.
    @State private var above: CGFloat = 0
    @State private var onSky = true
    @State private var listing = false
    @State private var correcting: SettingSheet?
    @State private var motion = RamadanMotion()
    @Environment(\.accessibilityReduceMotion) private var still

    private static let widest: CGFloat = 620

    var body: some View {
        // On the minute, so the sun of today's fast moves on while the page is open.
        TimelineView(.everyMinute) { _ in page(.now()) }
    }

    @ViewBuilder
    private func page(_ now: LocalDateTime) -> some View {
        let coming = RamadanMonth.coming(now.date)
        let year = chosenYear ?? coming
        if let month = RamadanMonth(year) {
            let days = month.days(), on = month.contains(now.date)
            let day = days.first { $0.id == chosenDay } ?? days.first { $0.date == now.date } ?? days[0]
            GeometryReader { geo in
                ScrollViewReader { scroll in
                    ScrollView {
                        VStack(spacing: 0) {
                            VStack(spacing: 14) {
                                RamadanTitles(month: month) { listing = true }.modifier(Leaving(motion: motion, wait: 0.2))
                                RamadanYears(year: year, width: geo.size.width, choose: choose).modifier(Leaving(motion: motion, wait: 0.34))
                            }
                            .padding(.top, 2)
                            .padding(.bottom, 92)
                            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { above = $0 }
                            .onGeometryChange(for: Bool.self) { $0.frame(in: .global).maxY > geo.safeAreaInsets.top + 24 } action: { onSky = $0 }
                            .onGeometryChange(for: CGFloat.self) { geo.safeAreaInsets.top - $0.frame(in: .global).minY } action: { motion.moved(to: $0) }
                            .zIndex(1)
                            .id("top")
                            RamadanDayCard(day: day, now: now, motion: motion)
                                .background(alignment: .top) { RamadanSky(width: geo.size.width, above: above + geo.safeAreaInsets.top, motion: motion) }
                                .modifier(Column())
                            RamadanDays(days: days, chosen: day.id, today: on ? now.date : nil, motion: motion) { id in
                                withAnimation(still ? nil : .smooth(duration: 0.4)) {
                                    chosenDay = id
                                    scroll.scrollTo("top", anchor: .bottom)
                                }
                            }
                            .modifier(Column())
                            .padding(.top, HomeStyle.gap)
                            RamadanDuasCard(motion: motion, correct: { correcting = .hijriCorrection })
                                .modifier(Column())
                                .padding(.bottom, 28)
                        }
                    }
                }
                .modifier(ClearTop())
                .overlay(alignment: .top) {
                    RamadanBar(day: day, now: now, motion: motion)
                        .frame(height: geo.safeAreaInsets.top)
                        .offset(y: -geo.safeAreaInsets.top)
                        .opacity(onSky ? 0 : 1)
                        .animation(.easeOut(duration: 0.18), value: onSky)
                        .allowsHitTesting(false)
                }
            }
            .background { Color(uiColor: .systemGroupedBackground).ignoresSafeArea() }
            .haptic(.selection, trigger: year)
            .haptic(.selection, trigger: chosenDay) { $1 != nil }
            .navigationTitle(tr("ramadanCalendarTitle"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    // The page's own name is in its sky until it has gone up.
                    Text(tr("ramadanOfYear", localNumber(year)))
                        .settingsFont(.headline)
                        .foregroundStyle(.white)
                        .opacity(onSky ? 0 : 1)
                        .animation(.easeOut(duration: 0.15), value: onSky)
                }
            }
            .toolbarBackground(.hidden, for: .navigationBar)
            .toolbarColorScheme(.dark, for: .navigationBar)
            .onAppear {
                SkyUnderClock.shared.now = true
                motion.start(still: still)
            }
            .onDisappear { SkyUnderClock.shared.now = false }
            .sheet(isPresented: $listing) { RamadanYearsSheet(year: year, coming: coming, on: month.contains(now.date), choose: choose) }
            .sheet(item: $correcting) { SettingSheetView(sheet: $0) }
        }
    }

    private func choose(_ year: Int) {
        guard year != chosenYear else { return }
        withAnimation(still ? nil : .smooth(duration: 0.3)) {
            chosenYear = year
            chosenDay = nil
        }
    }

    /// As wide as the screen but for its sides, and no wider than reads well.
    private struct Column: ViewModifier {
        func body(content: Content) -> some View {
            content.frame(maxWidth: widest - 2 * HomeStyle.side).padding(.horizontal, HomeStyle.side)
        }
    }
}

/// The year's name and its first and last days; a tap opens the list of every year.
private struct RamadanTitles: View {
    let month: RamadanMonth
    let action: () -> Void
    @Environment(\.appLanguage) private var language

    var body: some View {
        Button(action: action) {
            VStack(spacing: language.rtl ? 6 : 1) {
                Text(tr("ramadanOfYear", localNumber(month.year)))
                    .homeFont(32, urdu: 35, .bold, relativeTo: .largeTitle)
                    .overlay(alignment: .trailing) {
                        Image(systemName: "chevron.down").font(.system(size: 14, weight: .bold)).opacity(0.8).offset(x: 22).accessibilityHidden(true)
                    }
                Text(verbatim: DateWords(language).span(month.first, month.last))
                    .homeFont(16, urdu: 17, relativeTo: .callout)
                    .opacity(0.92)
            }
            .lineLimit(1)
            .foregroundStyle(.white)
            .contentTransition(.opacity)
            .padding(.horizontal, 30)
            .contentShape(.rect)
        }
        .buttonStyle(HomePress())
        .accessibilityElement(children: .combine)
        .accessibilityHint(tr("ramadanEvery"))
    }
}

/// No haze of the system's own under the bar: the page draws what is there.
private struct ClearTop: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 26, *) { content.scrollEdgeEffectHidden(true, for: .top) } else { content }
    }
}
