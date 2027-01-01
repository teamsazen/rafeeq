import RafeeqCore
import SwiftUI

/// The tasbih: what is read, how many, and the beads. A tap anywhere counts one, and so does
/// pulling a bead past the thumb; pulled the other way it is taken back.
struct TasbihScreen: View {
    @State private var store = TasbihStore.shared
    @State private var motion = CordMotion(total: TasbihStore.shared.total)
    @State private var haptics = TasbihHaptics()
    @State private var sheet: Sheet?
    /// What was there before a reset, while it can be brought back.
    @State private var before: Int?
    @State private var beats = 0
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.layoutDirection) private var direction
    @Environment(\.accessibilityReduceMotion) private var still

    private enum Sheet: Identifiable { case dhikr, options; var id: Self { self } }

    var body: some View {
        let vertical = store.vertical
        let rtl = direction == .rightToLeft
        GeometryReader { geo in
            let whole = geo.size.height + geo.safeAreaInsets.top + geo.safeAreaInsets.bottom
            ZStack(alignment: .top) {
                TasbihCord(dhikr: store.dhikr, goal: store.goal, stone: store.stone, set: BeadBox.set(store.stone), vertical: vertical,
                           thumb: vertical ? UnitPoint(x: rtl ? 0.24 : 0.76, y: 0.56) : UnitPoint(x: 0.5, y: 0.72), motion: motion)
                    .environment(\.layoutDirection, .leftToRight)
                    .frame(height: whole)
                    // Hung down the page, the cord comes out from under the bar and goes behind the foot.
                    .mask {
                        let top = geo.safeAreaInsets.top, foot = geo.safeAreaInsets.bottom
                        LinearGradient(stops: vertical ? [.init(color: .clear, location: max(0, top - 46) / whole), .init(color: .black, location: (top + 30) / whole),
                                                          .init(color: .black, location: 1 - (foot + 70) / whole), .init(color: .clear, location: 1 - foot / whole)] : [.init(color: .black, location: 0)],
                                       startPoint: .top, endPoint: .bottom)
                    }
                    .ignoresSafeArea()
                CordTouch(vertical: vertical, bead: TasbihCord.step(vertical: vertical), motion: motion, count: count, undo: takeBack)
                    .frame(height: whole)
                    .ignoresSafeArea()
                    .accessibilityElement()
                    .accessibilityLabel(title)
                    .accessibilityValue(localNumber(store.place.count))
                    .accessibilityHint(tr("tasbihCountHint"))
                    .accessibilityAddTraits(.isButton)
                    .accessibilityAction { count() }
                    .accessibilityAction(named: tr("tasbihTakeBack")) { takeBack() }
                words(geo.size)
                    .frame(width: vertical ? geo.size.width * 0.58 : geo.size.width, alignment: .center)
                    .frame(maxWidth: .infinity, alignment: vertical ? .leading : .center)
                    .padding(.top, vertical ? geo.size.height * 0.1 : 10)
            }
        }
        .safeAreaInset(edge: .bottom) { foot }
        .background { ground.ignoresSafeArea() }
        .navigationTitle(tr("tasbih"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button(tr("tasbihOptions"), systemImage: "slider.horizontal.3") { sheet = .options }
            }
        }
        .sheet(item: $sheet) { which in
            switch which {
            case .dhikr: TasbihDhikrSheet()
            case .options: TasbihOptionsSheet()
            }
        }
        .task { await BeadBox.openAll() }
        .onChange(of: store.dhikr) { before = nil; motion.jump(to: store.total) }
        .onChange(of: store.vertical) { motion.jump(to: store.total) }
        .onChange(of: still, initial: true) { motion.still = still }
        .onAppear {
            motion.start()
            haptics.ready()
        }
        .onDisappear { motion.stop() }
    }

    // MARK: - Counting

    private func count() {
        before = nil
        let signal = store.count()
        beats += 1
        motion.follow(store.total)
        motion.nudge(beats.isMultiple(of: 2) ? 0.55 : -0.55)
        switch signal {
        case .tick: haptics.bead()
        case .set:
            haptics.ended(round: false)
            motion.nudge(1.2)
        case .round:
            haptics.ended(round: true)
            motion.nudge(1.9)
            motion.shine()
        }
    }

    private func takeBack() {
        if let before, store.total == 0 {
            store.set(before)
            self.before = nil
            motion.follow(before)
            haptics.takenBack()
        } else if store.takeBack() {
            motion.follow(store.total)
            motion.nudge(-0.5)
            haptics.takenBack()
        } else {
            haptics.stop()
        }
    }

    private func reset() {
        guard store.total > 0 else { return haptics.stop() }
        before = store.total
        store.set(0)
        motion.follow(0)
        motion.nudge(-1.4)
        haptics.takenBack()
    }

    // MARK: - The words

    private var place: TasbihPlace { store.place }
    private var phrase: TasbihPhrase? { store.dhikr.sets(goal: store.goal).isEmpty ? nil : store.dhikr.sets(goal: store.goal)[place.set].phrase }
    private var title: String { phrase.map { tr("dhikr_\($0.rawValue)") } ?? tr("dhikr_free") }

    private func words(_ size: CGSize) -> some View {
        let vertical = store.vertical, place = place
        return VStack(spacing: 0) {
            Button { sheet = .dhikr } label: {
                VStack(spacing: 4) {
                    if let phrase {
                        Text(verbatim: phrase.arabic)
                            .font(AppFont.khatt(vertical ? 32 : 40))
                            .lineSpacing(6)
                            .multilineTextAlignment(.center)
                            .lineLimit(vertical ? 3 : 2)
                            .minimumScaleFactor(0.6)
                            .environment(\.layoutDirection, .rightToLeft)
                            .padding(.vertical, 4)
                    }
                    HStack(spacing: 5) {
                        Text(title).homeFont(19, urdu: 21, .semibold, relativeTo: .headline).lineLimit(1).minimumScaleFactor(0.7)
                        Image(systemName: "chevron.down").font(.system(size: 12, weight: .bold)).foregroundStyle(.secondary)
                    }
                    Text(phrase.map { tr("dhikrMeaning_\($0.rawValue)") } ?? tr("dhikrMeaning_free"))
                        .homeFont(15, urdu: 16, relativeTo: .subheadline)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .lineLimit(2)
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 16)
                .contentShape(.rect)
                .id(title)
                .transition(.opacity.combined(with: .offset(y: still ? 0 : 10)))
            }
            .buttonStyle(HomePress())
            .frame(height: vertical ? 190 : 150, alignment: .center)
            .animation(.smooth(duration: 0.35), value: title)
            .accessibilityHint(tr("tasbihChoose"))

            VStack(spacing: 2) {
                Text(verbatim: localNumber(place.count))
                    .font(.system(size: vertical ? 84 : 92, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .contentTransition(.numericText(value: Double(place.count)))
                    .lineLimit(1)
                    .minimumScaleFactor(0.4)
                    .animation(still ? nil : .snappy(duration: 0.2), value: place.count)
                if let goal = place.goal {
                    Text(tr("tasbihOf", localNumber(goal))).homeFont(17, urdu: 18, .medium, relativeTo: .body).foregroundStyle(.secondary)
                }
            }
            .padding(.horizontal, 12)
            .allowsHitTesting(false)
            .accessibilityHidden(true)

            marks.padding(.top, 14).allowsHitTesting(false)
        }
        .foregroundStyle(Color.primary)
    }

    /// Tasbih Fatimah's three phrases, or the round of a phrase read more than once.
    @ViewBuilder private var marks: some View {
        let sets = store.dhikr.sets(goal: store.goal)
        if sets.count > 1 {
            HStack(spacing: 6) {
                ForEach(sets.indices, id: \.self) { i in
                    let done = i < place.set ? 1 : i > place.set ? 0 : CGFloat(place.count) / CGFloat(sets[i].count)
                    Capsule().fill(Color.primary.opacity(0.1))
                        .overlay(alignment: .leading) { Rectangle().fill(accent).frame(width: 46 * done) }
                        .clipShape(.capsule)
                        .frame(width: 46, height: 5)
                        .animation(still ? nil : .smooth(duration: 0.25), value: done)
                }
            }
        }
        if place.round > 1 {
            Text(tr("tasbihRound", localNumber(place.round)))
                .homeFont(14, urdu: 15, .medium, relativeTo: .footnote)
                .foregroundStyle(.secondary)
                .padding(.top, sets.count > 1 ? 8 : 0)
        }
    }

    private var foot: some View {
        HStack(spacing: 10) {
            round(before != nil && store.total == 0 ? "arrow.uturn.forward" : "arrow.uturn.backward", before != nil && store.total == 0 ? tr("tasbihBring") : tr("tasbihTakeBack"), takeBack)
            Button { nav.push(.tasbihInsights) } label: {
                HStack(spacing: 14) {
                    figure(tr("homeToday"), store.counted(daysAgo: 0))
                    Rectangle().fill(.secondary.opacity(0.3)).frame(width: 1, height: 22)
                    figure(tr("insightsTotal"), store.log.total)
                }
                .padding(.horizontal, 18)
                .frame(maxWidth: 260)
                .frame(height: 50)
                .contentShape(.capsule)
            }
            .buttonStyle(.plain)
            .glassSurface(Capsule())
            round("arrow.counterclockwise", tr("reset"), reset)
        }
        .foregroundStyle(Color.primary)
        .padding(.horizontal, HomeStyle.side)
        .padding(.bottom, 8)
    }

    private func figure(_ name: String, _ count: Int) -> some View {
        VStack(spacing: 0) {
            Text(verbatim: localNumber(count)).font(.system(size: 17, weight: .bold)).monospacedDigit()
            Text(name).homeFont(12, urdu: 13, relativeTo: .caption).foregroundStyle(.secondary)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    private func round(_ symbol: String, _ name: String, _ action: @escaping () -> Void) -> some View {
        Button(name, systemImage: symbol, action: action)
            .labelStyle(.iconOnly)
            .font(.system(size: 19, weight: .semibold))
            .frame(width: 50, height: 50)
            .contentShape(Circle())
            .glassSurface(Circle())
            .buttonStyle(.plain)
    }

    private var accent: Color { Color(hex: store.stone.tint).mix(p.dark ? .white : .black, p.dark ? 0.3 : 0.12) }

    /// Paper by day and night by night, warmed by the stone.
    private var ground: some View {
        let tint = Color(hex: store.stone.tint)
        let base = Color(hex: p.dark ? 0x0E1214 : 0xFBF9F4)
        return LinearGradient(colors: [base, base.mix(tint, p.dark ? 0.2 : 0.2)], startPoint: .top, endPoint: .bottom)
            .animation(.smooth(duration: 0.4), value: store.stone)
    }
}
