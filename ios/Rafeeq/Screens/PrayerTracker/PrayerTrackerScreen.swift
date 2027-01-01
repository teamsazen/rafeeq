import RafeeqCore
import SwiftUI

/// The day's five prayers as marble slabs on a wall: a tap turns one to its green side, prayed.
/// Under them the weeks, a day's bars each; a tap on a day brings its slabs up.
struct PrayerTrackerScreen: View {
    @State private var stage = SlabStage(assets: Bundle.main.resourceURL!.appendingPathComponent("slabs"))
    @State private var store = PrayerTrackerStore.shared
    @State private var today = PrayerTrackerStore.shared.today
    @State private var day = PrayerTrackerStore.shared.today
    @State private var shown = false
    /// All five have just been prayed: a word in place of the count.
    @State private var blessed = false
    @State private var size = CGSize.zero
    @State private var area = CGRect.zero
    @State private var thud = UIImpactFeedbackGenerator(style: .rigid)
    @State private var done = UINotificationFeedbackGenerator()
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still
    @Environment(\.scenePhase) private var phase

    private static let space = "prayerTracker"
    private var ink: Color { p.dark ? .white : Color(hex: 0x12332D) }
    private var place: SlabPlace { SlabPlace(area: area) }

    var body: some View {
        ZStack {
            Color(hex: p.dark ? 0x1B201F : 0xC9C8C4).ignoresSafeArea()
            StageView(scene: stage.scene, camera: stage.camera, delegate: stage)
                .opacity(shown ? 1 : 0)
                .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0; fit() }
                .ignoresSafeArea()
                .accessibilityHidden(true)
            VStack(spacing: 0) {
                head
                buttons.frame(maxWidth: .infinity, maxHeight: .infinity)
                    .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { area = $0; fit() }
                PrayerWeeks(today: today, day: $day, ink: ink)
            }
            .foregroundStyle(ink)
        }
        .navigationTitle(tr("prayerTracker"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button(tr("prayerInsights"), systemImage: "chart.bar.xaxis") { nav.push(.prayerInsights) }
            }
            ToolbarItem(placement: .topBarTrailing) { rest }
        }
        .tint(ink)
        .toolbarBackground(.hidden, for: .navigationBar)
        .haptic(.selection, trigger: day)
        .onChange(of: day) { blessed = false; show(wave: true) }
        .onChange(of: language) { show(wave: false) }
        .onChange(of: p.dark, initial: true) { stage.dim(p.dark) }
        .onChange(of: store.log) { show(wave: false) }
        .onChange(of: phase) { if phase == .active { turnDay() } }
        .onAppear {
            stage.lively(!still)
            stage.onReady = { withAnimation(.easeOut(duration: 0.2)) { shown = true } }
            stage.onLand = { _ in if Haptics.on { thud.impactOccurred(intensity: 0.8) } }
            turnDay()
            show(wave: false)
        }
        .onDisappear { stage.lively(false) }
        // The day turns at Fajr, even with the page left open.
        .task { while !Task.isCancelled { try? await Task.sleep(for: .seconds(20)); turnDay() } }
    }

    /// For a woman's days without prayer, told plainly only to whoever opens it.
    private var rest: some View {
        let resting = store.rests(day), now = day == today
        return Menu {
            Section(tr("prayerRestNote")) {
                Button(tr(resting ? (now ? "prayerRestEnd" : "prayerRestDayOff") : (now ? "prayerRest" : "prayerRestDay")), systemImage: resting ? "play" : "pause") {
                    store.rest(!resting, on: day)
                }
            }
        } label: { Label(tr("prayerOptions"), systemImage: "ellipsis") }
    }

    private var head: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(store.rests(day) && store.log.count(on: day) == 0 ? tr("prayerResting") : tr("prayerOfFive", localNumber(store.log.count(on: day))))
                .homeFont(34, urdu: 34, .semibold, relativeTo: .largeTitle)
                .monospacedDigit()
                .contentTransition(.numericText())
                .animation(still ? nil : .snappy(duration: 0.35), value: store.log.count(on: day))
            Spacer(minLength: 12)
            Text(verbatim: written)
                .homeFont(16, urdu: 18, relativeTo: .callout)
                .opacity(0.75)
                .contentTransition(.opacity)
                .animation(.easeOut(duration: 0.2), value: day)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .opacity(blessed ? 0 : 1)
        .overlay {
            if blessed {
                Text(tr("prayerAllFive"))
                    .homeFont(19, urdu: 21, .semibold, relativeTo: .title3)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.8)
                    .transition(.opacity.combined(with: .offset(y: 8)))
            }
        }
        .padding(.horizontal, 18)
        .frame(height: 60)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .accessibilityElement(children: .combine)
    }

    private var written: String {
        let f = DateFormatter()
        f.locale = Locale(identifier: language.code)
        f.setLocalizedDateFormatFromTemplate("EEEEdMMMM")
        return f.string(from: day.date)
    }

    /// Nothing of them is seen: the slabs are under them.
    private var buttons: some View {
        VStack(spacing: place.pitch - place.size.height) {
            ForEach(MarkedPrayer.allCases, id: \.self) { prayer in
                let prayed = store.log.has(prayer, on: day)
                Button { mark(prayer) } label: { Color.clear.contentShape(.rect) }
                    .buttonStyle(SlabPress { stage.press(prayer.rawValue, $0) })
                    .frame(width: place.size.width, height: place.size.height)
                    .accessibilityLabel(Text(verbatim: "\(store.name(prayer, on: day)) \(time(store.at(prayer, on: day)))"))
                    .accessibilityValue(tr(prayed ? "prayerPrayed" : "prayerNotPrayed"))
                    .accessibilityAddTraits(prayed ? .isSelected : [])
            }
        }
    }

    private func mark(_ prayer: MarkedPrayer) {
        let prayed = store.log.has(prayer, on: day)
        guard prayed || store.open(prayer, on: day) else {
            stage.rock(prayer.rawValue)
            if Haptics.on { thud.impactOccurred(intensity: 0.4) }
            Toast.show(tr("prayerNotYet", store.name(prayer, on: day), time(store.at(prayer, on: day))))
            return
        }
        if blessed { withAnimation(.smooth(duration: 0.25)) { blessed = false } }
        store.set(prayer, on: day, !prayed)
        guard store.log.count(on: day) == 5 else { return }
        Task {
            try? await Task.sleep(for: .milliseconds(still ? 100 : 620))
            guard store.log.count(on: day) == 5 else { return }
            if !still { stage.sweep() }
            if Haptics.on { done.notificationOccurred(.success) }
            withAnimation(.smooth(duration: 0.4)) { blessed = true }
            UIAccessibility.post(notification: .announcement, argument: tr("prayerAllFive"))
            try? await Task.sleep(for: .seconds(4))
            withAnimation(.smooth(duration: 0.4)) { blessed = false }
        }
    }

    private func turnDay() {
        let now = store.today
        guard now != today else { return }
        if day == today { day = now }
        today = now
    }

    private func fit() {
        guard size.height > 0, area.height > 0 else { return }
        stage.fit(size, place)
    }

    private func show(wave: Bool) {
        func face(_ prayer: MarkedPrayer, _ prayed: Bool) -> SlabFace {
            SlabFace(slab: prayer.rawValue, name: store.name(prayer, on: day), time: time(store.at(prayer, on: day)), done: prayed, urdu: language.rtl)
        }
        stage.show(MarkedPrayer.allCases.map { face($0, store.log.has($0, on: day)) }, wave: wave, turning: !still)
        stage.ready(MarkedPrayer.allCases.map { face($0, !store.log.has($0, on: day)) })
    }
}

/// Tells when a finger is on it, and for a moment after a quick tap.
private struct SlabPress: ButtonStyle {
    let pressed: (Bool) -> Void

    func makeBody(configuration: Configuration) -> some View {
        configuration.label.onChange(of: configuration.isPressed) { _, on in pressed(on) }
    }
}

/// The weeks up to this one, side by side, the last one shown first.
private struct PrayerWeeks: View {
    let today: LocalDate
    @Binding var day: LocalDate
    let ink: Color
    @State private var store = PrayerTrackerStore.shared
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    private static let weeks = 52

    var body: some View {
        let words = names
        ScrollView(.horizontal) {
            LazyHStack(spacing: 0) {
                ForEach(0..<Self.weeks, id: \.self) { week in
                    HStack(spacing: 0) {
                        ForEach(0..<7, id: \.self) { i in
                            one(today.minusDays((Self.weeks - 1 - week) * 7 + 6 - i), words)
                        }
                    }
                    .padding(.horizontal, 8)
                    .containerRelativeFrame(.horizontal)
                }
            }
            .scrollTargetLayout()
        }
        .scrollIndicators(.hidden)
        .scrollTargetBehavior(.paging)
        // The end is at the left in Urdu.
        .defaultScrollAnchor(language.rtl ? .leading : .trailing)
        .frame(height: 74)
        .frame(maxWidth: 640)
        .padding(.bottom, 6)
        .dynamicTypeSize(...DynamicTypeSize.large)
    }

    private var names: [String] {
        let f = DateFormatter()
        f.locale = Locale(identifier: language.code)
        // Monday first, as the days are numbered.
        let its = f.shortWeekdaySymbols ?? []
        return its.count == 7 ? Array(its[1...]) + [its[0]] : Array(repeating: "", count: 7)
    }

    private func one(_ date: LocalDate, _ words: [String]) -> some View {
        let chosen = date == day, resting = store.rests(date)
        return Button { day = date } label: {
            VStack(spacing: 7) {
                Text(date == today ? tr("homeToday") : words[date.dayOfWeek - 1])
                    .homeFont(13, urdu: 14, chosen ? .semibold : .regular, relativeTo: .footnote)
                    .opacity(chosen ? 1 : 0.72)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                HStack(spacing: 2.5) {
                    ForEach(MarkedPrayer.allCases, id: \.self) { prayer in
                        let prayed = store.log.has(prayer, on: date)
                        Capsule().fill(prayed ? (p.dark ? Color(hex: 0x35B598) : Color(hex: 0x0E7462)) : ink.opacity(resting ? 0 : 0.16))
                            .overlay { if resting, !prayed { Capsule().strokeBorder(ink.opacity(0.3), lineWidth: 1) } }
                            .frame(width: 5, height: 22)
                            .animation(.smooth(duration: 0.3), value: prayed)
                    }
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: 64)
            .background { if chosen { RoundedRectangle(cornerRadius: 14, style: .continuous).fill(ink.opacity(0.09)) } }
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(verbatim: "\(date == today ? tr("homeToday") : words[date.dayOfWeek - 1]) \(localNumber(date.day))"))
        .accessibilityValue(tr("prayerOfFive", localNumber(store.log.count(on: date))))
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }
}

extension LocalDate {
    /// Its noon, for writing it out.
    var date: Date { Date(timeIntervalSince1970: Double(atTime(12, 0).epochMillis()) / 1000) }
}
