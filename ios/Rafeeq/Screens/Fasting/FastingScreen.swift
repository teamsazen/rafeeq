import RafeeqCore
import SwiftUI

/// Ramadan's lanterns, one for each day of it: a fast kept lights its own. A tap on a lantern
/// brings up its day, and the card under them asks about it. Outside Ramadan the card asks about
/// a fast of one's own, and those to be made up are counted down the whole year.
struct FastingScreen: View {
    @State private var stage = LanternStage(room: Bundle.main.resourceURL!.appendingPathComponent("slabs/room.hdr"))
    @State private var store = FastStore.shared
    @State private var today = FastStore.shared.today
    @State private var year: Int
    /// The day whose lantern was tapped, from 1.
    @State private var chosen: Int?
    @State private var shown = false
    @State private var size = CGSize.zero
    @State private var area = CGRect.zero
    /// The camera is at one lantern: the words over them make way.
    @State private var close = false
    /// The whole month has just been kept: a word in place of the count.
    @State private var blessed = false
    @State private var flame = UIImpactFeedbackGenerator(style: .soft)
    @State private var touch = UIImpactFeedbackGenerator(style: .light)
    @State private var done = UINotificationFeedbackGenerator()
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still
    @Environment(\.scenePhase) private var phase

    init() { _year = State(initialValue: RamadanMonth.coming(FastStore.shared.today)) }

    private var month: RamadanMonth { RamadanMonth(year) ?? RamadanMonth(1448)! }
    private var length: Int { month.last.epochDay - month.first.epochDay + 1 }
    private var on: Bool { month.contains(today) }
    private var ahead: Bool { month.first > today }
    /// The lantern whose day the card is about: the one tapped, or today's.
    private var at: Int? { chosen ?? (on ? today.epochDay - month.first.epochDay + 1 : nil) }

    var body: some View {
        ZStack {
            Color(hex: 0x0A1230).ignoresSafeArea()
            StageView(scene: stage.scene, camera: stage.camera, delegate: stage)
                .opacity(shown ? 1 : 0)
                .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0; fit() }
                .ignoresSafeArea()
                .accessibilityHidden(true)
            VStack(spacing: 0) {
                head.opacity(close ? 0 : 1)
                lanterns.frame(maxWidth: .infinity, maxHeight: .infinity)
                    .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { area = $0; fit() }
                card.padding(.top, 6)
            }
        }
        .foregroundStyle(.white)
        .environment(\.colorScheme, .dark)
        .navigationTitle(tr("fastTracker"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .principal) { years.opacity(close ? 0 : 1) }
            ToolbarItem(placement: .topBarTrailing) {
                Button(tr("fastInsights"), systemImage: "chart.bar.xaxis") { nav.push(.fastInsights) }
            }
        }
        .tint(.white)
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbarColorScheme(.dark, for: .navigationBar)
        .haptic(.selection, trigger: year)
        .onChange(of: year) { chosen = nil; blessed = false; show(wave: true) }
        .onChange(of: at) { show(wave: false) }
        .onChange(of: store.log) { show(wave: false) }
        .onChange(of: language) { fit(); show(wave: false) }
        .onChange(of: phase) { if phase == .active { today = store.today } }
        .onAppear {
            SkyUnderClock.shared.now = true
            stage.lively(!still)
            stage.onReady = { withAnimation(.easeOut(duration: 0.25)) { shown = true } }
            stage.onLight = { lit in if Haptics.on { flame.impactOccurred(intensity: lit ? 0.9 : 0.4) } }
            today = store.today
            show(wave: false)
        }
        .onDisappear {
            SkyUnderClock.shared.now = false
            stage.lively(false)
        }
    }

    // MARK: - Over the lanterns

    private var years: some View {
        let coming = RamadanMonth.coming(today)
        return Menu {
            Picker(tr("fastTracker"), selection: $year) {
                ForEach(Array((max(coming - 12, RamadanMonth.years.lowerBound)...coming).reversed()), id: \.self) { Text(tr("ramadanOfYear", localNumber($0))).tag($0) }
            }
        } label: {
            HStack(spacing: 5) {
                Text(tr("ramadanOfYear", localNumber(year))).settingsFont(.headline)
                Image(systemName: "chevron.down").font(.system(size: 11, weight: .bold)).opacity(0.75)
            }
            .foregroundStyle(.white)
            .lineLimit(1)
            .fixedSize()
            .padding(.vertical, 8)
            .contentShape(.rect)
        }
        .accessibilityHint(tr("ramadanEvery"))
    }

    private var head: some View {
        let n = store.kept(month), dates = DateWords(language)
        return HStack(alignment: .firstTextBaseline) {
            Text(ahead ? trCount("fastDaysToGo", month.first.epochDay - today.epochDay) : tr("fastKeptOf", localNumber(n.kept), localNumber(n.of)))
                .homeFont(29, urdu: 30, .semibold, relativeTo: .title)
                .monospacedDigit()
                .contentTransition(.numericText())
                .animation(still ? nil : .snappy(duration: 0.35), value: n.kept)
            Spacer(minLength: 10)
            Text(verbatim: on ? trCount("fastDaysToEid", month.last.epochDay - today.epochDay + 1) : dates.span(month.first, month.last))
                .homeFont(15, urdu: 17, relativeTo: .subheadline)
                .opacity(0.8)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        .opacity(blessed ? 0 : 1)
        .overlay {
            if blessed {
                Text(tr("fastWholeMonth"))
                    .homeFont(19, urdu: 21, .semibold, relativeTo: .title3)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .transition(.opacity.combined(with: .offset(y: 8)))
            }
        }
        .padding(.horizontal, 18)
        .frame(height: 56)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .accessibilityElement(children: .combine)
    }

    /// Nothing of them is seen: the lanterns are under them.
    private var lanterns: some View {
        let place = LanternPlace(area: CGRect(origin: .zero, size: area.size), count: length)
        return ZStack(alignment: .topLeading) {
            ForEach(1...length, id: \.self) { n in
                let hook = place.hook(n - 1, rtl: language.rtl), day = month.first.plusDays(n - 1)
                Button { tap(n) } label: { Color.clear.contentShape(.rect) }
                    .buttonStyle(.plain)
                    .frame(width: place.across, height: place.down)
                    .position(x: hook.x, y: hook.y + place.scale * 0.58)
                    .accessibilityLabel(Text(verbatim: "\(localNumber(n)), \(DateWords(language).weekday(day))"))
                    .accessibilityValue(store.log[day] == .ramadan ? tr("fastKept") : store.log[day] == .missed ? tr("fastMissed") : tr("prayerNotPrayed"))
                    .accessibilityAddTraits(n == at ? .isSelected : [])
            }
        }
        .environment(\.layoutDirection, .leftToRight)
    }

    private func tap(_ n: Int) {
        stage.nudge(n - 1)
        if Haptics.on { touch.impactOccurred(intensity: 0.6) }
        withAnimation(.smooth(duration: 0.25)) { chosen = n == chosen && !on ? nil : n }
    }

    // MARK: - The card

    private var card: some View {
        VStack(alignment: .leading, spacing: 0) {
            Group {
                if let at { about(at) } else if ahead { ownFast } else { past }
            }
            .transition(.opacity)
            Rectangle().fill(.white.opacity(0.16)).frame(height: 0.7).padding(.top, 14)
            owed
        }
        .padding(.horizontal, 18)
        .padding(.top, 16)
        .padding(.bottom, 6)
        .clearGlass(RoundedRectangle(cornerRadius: 32, style: .continuous))
        .frame(maxWidth: 520)
        .padding(.horizontal, 10)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
    }

    private func titles(_ over: String, _ title: String) -> some View {
        VStack(alignment: .leading, spacing: language.rtl ? 4 : 2) {
            Text(verbatim: over).homeFont(15, urdu: 17, relativeTo: .subheadline).opacity(0.75)
            Text(verbatim: title).homeFont(22, urdu: 25, .semibold, relativeTo: .title2)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }

    private func about(_ n: Int) -> some View {
        let day = month.first.plusDays(n - 1), fast = store.log[day]
        return VStack(spacing: 12) {
            titles("\(tr("fastDay", localNumber(n))) · \(DateWords(language).weekday(day))",
                   day > today ? trCount("fastInDays", day.epochDay - today.epochDay) : tr(day == today ? "fastAreYou" : "fastDidYou"))
            if day <= today {
                HStack(spacing: 8) {
                    answer(tr(day == today ? "fastYes" : "fastYesDid"), fast == .ramadan) { mark(fast == .ramadan ? nil : .ramadan, n) }
                    answer(tr(day == today ? "fastNotToday" : "fastNo"), fast == .missed) { mark(fast == .missed ? nil : .missed, n) }
                }
            }
        }
    }

    /// Before Ramadan: a fast of today's, if there is one.
    private var ownFast: some View {
        let fast = store.log[today], over = DateWords(language).weekday(today)
        return VStack(spacing: 12) {
            if store.barred(today) { titles(over, tr("fastNoneToday")) } else {
                titles(over, tr("fastAreYou"))
                HStack(spacing: 8) {
                    answer(tr("fastVoluntary"), fast == .voluntary) { store.set(fast == .voluntary ? nil : .voluntary, on: today); tick() }
                    if store.log.toMakeUp > 0 || fast == .madeUp {
                        answer(tr("fastMakingUp"), fast == .madeUp) { store.set(fast == .madeUp ? nil : .madeUp, on: today); tick() }
                    }
                }
            }
        }
    }

    private var past: some View {
        VStack(spacing: 12) {
            titles(DateWords(language).span(month.first, month.last), tr("fastTapLantern"))
            if (0..<length).contains(where: { store.log[month.first.plusDays($0)] == nil }) {
                answer(tr("fastKeptAll"), false) {
                    store.keepAll(month)
                    show(wave: true)
                    bless()
                }
            }
        }
    }

    private func answer(_ title: String, _ on: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if on { Image(systemName: "checkmark").font(.system(size: 14, weight: .bold)).transition(.scale.combined(with: .opacity)) }
                Text(verbatim: title).homeFont(16, urdu: 18, .semibold, relativeTo: .callout).lineLimit(1).minimumScaleFactor(0.7)
            }
            .foregroundStyle(on ? Color(hex: 0x101C40) : .white)
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .background(.white.opacity(on ? 0.95 : 0.16), in: .capsule)
            .contentShape(.capsule)
            .animation(.smooth(duration: 0.25), value: on)
        }
        .buttonStyle(HomePress())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private var owed: some View {
        HStack(spacing: 4) {
            Text(tr("fastToMakeUp")).homeFont(16, urdu: 18, relativeTo: .callout).lineLimit(1).minimumScaleFactor(0.7)
            Spacer(minLength: 8)
            step("minus", tr("fastOneLess"), store.log.toMakeUp > 0) { store.owe(-1) }
            Text(verbatim: localNumber(store.log.toMakeUp))
                .font(.system(size: 20, weight: .semibold))
                .monospacedDigit()
                .contentTransition(.numericText())
                .animation(still ? nil : .snappy(duration: 0.3), value: store.log.toMakeUp)
                .frame(minWidth: 34)
            step("plus", tr("fastOneMore"), true) { store.owe(1) }
        }
        .frame(height: 54)
    }

    private func step(_ symbol: String, _ label: String, _ on: Bool, _ action: @escaping () -> Void) -> some View {
        Button(label, systemImage: symbol) { action(); tick() }
            .labelStyle(.iconOnly)
            .font(.system(size: 15, weight: .bold))
            .frame(width: 34, height: 34)
            .background(.white.opacity(0.16), in: .circle)
            .opacity(on ? 1 : 0.4)
            .frame(width: 44, height: 44)
            .contentShape(.rect)
            .buttonStyle(.plain)
            .disabled(!on)
    }

    private func tick() { if Haptics.on { touch.impactOccurred(intensity: 0.7) } }

    // MARK: - Marking

    private func mark(_ fast: Fast?, _ n: Int) {
        blessed = false
        store.set(fast, on: month.first.plusDays(n - 1))
        if fast == .ramadan {
            if !still {
                stage.lookAt(n - 1)
                withAnimation(.easeOut(duration: 0.2)) { close = true } completion: { withAnimation(.easeIn(duration: 0.35).delay(1.35)) { close = false } }
            }
            bless()
        } else { tick() }
    }

    /// The last of the month's fasts was marked: all its lanterns swing.
    private func bless() {
        guard store.kept(month).kept == length else { return }
        Task {
            try? await Task.sleep(for: .seconds(still ? 0.2 : 2))
            guard store.kept(month).kept == length else { return }
            withAnimation(.smooth(duration: 0.4)) { blessed = true }
            if Haptics.on { done.notificationOccurred(.success) }
            UIAccessibility.post(notification: .announcement, argument: tr("fastWholeMonth"))
            if !still { for i in 0..<length { stage.nudge(i, i % 2 == 0 ? 0.9 : -0.9); try? await Task.sleep(for: .milliseconds(22)) } }
            try? await Task.sleep(for: .seconds(5))
            withAnimation(.smooth(duration: 0.4)) { blessed = false }
        }
    }

    // MARK: - The scene

    private func fit() {
        guard size.height > 0, area.height > 0 else { return }
        stage.fit(size, LanternPlace(area: area, count: length), rtl: language.rtl, sky: NightPicture.sky(size, ground: area.maxY + 34))
    }

    private func show(wave: Bool) {
        let its = (1...length).map { n -> LanternState in
            let day = month.first.plusDays(n - 1)
            return LanternState(kind: store.log[day] == .ramadan ? .lit : day > today ? .toCome : .dark, chosen: n == at)
        }
        stage.show(its, numbers: its.enumerated().map { NightPicture.number($0 + 1, $1) }, wave: wave, moving: !still)
    }
}

/// The pictures in the lanterns' night that are drawn: the sky, and the days' numbers.
@MainActor
private enum NightPicture {
    private static var numbers: [String: UIImage] = [:]

    static func number(_ n: Int, _ state: LanternState) -> UIImage {
        let key = "\(n)|\(state)"
        if let had = numbers[key] { return had }
        let size = CGSize(width: 128, height: 64), f = UIGraphicsImageRendererFormat()
        f.scale = 1
        f.opaque = false
        let picture = UIGraphicsImageRenderer(size: size, format: f).image { _ in
            if state.chosen {
                UIColor.white.setFill()
                UIBezierPath(roundedRect: CGRect(x: 30, y: 7, width: 68, height: 50), cornerRadius: 25).fill()
            }
            let ink = state.chosen ? UIColor(red: 0.06, green: 0.11, blue: 0.25, alpha: 1) : UIColor(white: 1, alpha: state.kind == .toCome ? 0.55 : 0.95)
            let words = NSAttributedString(string: localNumber(n), attributes: [.font: UIFont.monospacedDigitSystemFont(ofSize: 40, weight: .semibold), .foregroundColor: ink])
            let box = words.size()
            words.draw(at: CGPoint(x: (size.width - box.width) / 2, y: (size.height - box.height) / 2))
        }
        numbers[key] = picture
        return picture
    }

    /// A clear night down to [ground], where a mosque stands.
    static func sky(_ size: CGSize, ground: CGFloat) -> UIImage {
        let f = UIGraphicsImageRendererFormat()
        f.scale = 2
        f.opaque = true
        return UIGraphicsImageRenderer(size: size, format: f).image { its in
            let c = its.cgContext
            let night = CGGradient(colorsSpace: nil, colors: [0x070C22, 0x0F1B45, 0x1E3A6E, 0x3F6E95].map { UIColor(Color(hex: $0)).cgColor } as CFArray, locations: [0, 0.4, 0.78, 1])!
            c.drawLinearGradient(night, start: .zero, end: CGPoint(x: 0, y: ground), options: .drawsAfterEndLocation)
            var q = 7
            func next() -> CGFloat { q = q * 16_807 % 2_147_483_647; return CGFloat(q % 10_007) / 10_007 }
            for _ in 0..<150 {
                let a = 0.2 + 0.55 * next(), r = 0.4 + 0.7 * next(), x = next() * size.width, y = next() * ground * 0.8
                c.setFillColor(UIColor(white: 1, alpha: a).cgColor)
                c.fillEllipse(in: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r))
            }
            func mosque(_ x: CGFloat, _ scale: CGFloat, _ color: UInt32) {
                var t = CGAffineTransform(translationX: x, y: ground).scaledBy(x: scale, y: scale)
                if let path = FilmArt.mosque.cgPath.copy(using: &t) { c.addPath(path); c.setFillColor(UIColor(Color(hex: color)).cgColor); c.fillPath() }
            }
            let k = max(1, size.width / 420)
            mosque(size.width * 0.14, 0.75 * k, 0x1C3560)
            mosque(size.width * 0.88, 0.8 * k, 0x1C3560)
            mosque(size.width * 0.5, 1.1 * k, 0x0B1838)
            c.setFillColor(UIColor(Color(hex: 0x0B1838)).cgColor)
            c.fill(CGRect(x: 0, y: ground - 1, width: size.width, height: size.height - ground + 1))
        }
    }
}
