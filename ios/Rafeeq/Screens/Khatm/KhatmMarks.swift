import RafeeqCore
import SwiftUI

/// In a reader's menu: what is being read there can be marked in the khatm too, or unmarked.
struct KhatmMarks: View {
    let section: QuranSection
    /// With a juz: the surah open in it, and the page.
    var surah: Int?
    var page: Int?
    @State private var store = KhatmStore.shared
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language

    var body: some View {
        Section(tr("khatm")) {
            if store.pages != nil {
                switch section {
                case .juz(let n): mark(tr("khatmMarkJuz", localNumber(n)), store.ayahs(juz: n))
                case .surah(let n): mark(name(n), store.ayahs(surah: n))
                }
                if let surah { mark(name(surah), store.ayahs(surah: surah)) }
                if let page {
                    Button(tr("khatmUpToPage", localNumber(page)), systemImage: "bookmark") {
                        // The page itself has been read: the marker goes to the next.
                        store.moveMarker(to: page)
                        _ = store.read(page: page)
                        done()
                    }
                }
            }
            Button(tr("khatmOpen"), systemImage: "book") { nav.push(.khatm) }
        }
        .task { await store.load() }
    }

    private func name(_ surah: Int) -> String {
        tr("khatmMarkSurah", language.rtl ? SurahNames.urdu[surah] : store.text?.surah(surah).englishName ?? "")
    }

    private func mark(_ title: String, _ ayahs: Range<Int>) -> some View {
        Toggle(title, isOn: Binding { store.log.has(ayahs) } set: { on in
            store.set(ayahs, read: on)
            done()
        })
    }

    private func done() {
        if store.log.isComplete { nav.push(.khatm) }
        if Haptics.on { UINotificationFeedbackGenerator().notificationOccurred(.success) }
    }
}

/// Ticks for the juz and surahs read somewhere else.
struct KhatmMarkSheet: View {
    @State private var store = KhatmStore.shared
    @State private var surahs = false
    @State private var startingOver = false
    @Environment(\.dismiss) private var dismiss
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Picker(tr("khatmMark"), selection: $surahs) {
                        Text(tr("juz")).tag(false)
                        Text(tr("surah")).tag(true)
                    }
                    .pickerStyle(.segmented)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                } footer: {
                    Text(tr("khatmMarkNote")).settingsFont(.footnote)
                }
                Section {
                    if surahs {
                        ForEach(1...114, id: \.self) { n in
                            row(n, language.rtl ? SurahNames.urdu[n] : store.text?.surah(n).englishName ?? "", store.ayahs(surah: n))
                        }
                    } else {
                        ForEach(1...30, id: \.self) { n in
                            row(n, language.rtl ? JuzNames.urdu[n - 1] : JuzNames.english[n - 1], store.ayahs(juz: n))
                        }
                    }
                }
                if store.started {
                    Section {
                        Button(tr("khatmStartOver"), role: .destructive) { startingOver = true }.settingsFont(.body)
                    }
                }
            }
            .listSectionSpacing(.compact)
            .settingsPageTitle(tr("khatmMark"), large: false)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(tr("done")) { dismiss() } } }
            .alert(tr("khatmStartOver"), isPresented: $startingOver) {
                Button(tr("khatmStartOver"), role: .destructive) { store.startOver(); dismiss() }
                Button(tr("cancel"), role: .cancel) {}
            } message: {
                Text(tr("khatmStartOverText"))
            }
        }
        .haptic(.selection, trigger: store.log.read)
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .followsAppSettings()
    }

    private func row(_ number: Int, _ name: String, _ ayahs: Range<Int>) -> some View {
        let read = store.log.has(ayahs)
        return Button { store.set(ayahs, read: !read) } label: {
            HStack(spacing: 12) {
                Text(verbatim: localNumber(number)).homeFont(15, urdu: 16, .medium, relativeTo: .subheadline).monospacedDigit()
                    .foregroundStyle(Color.secondary).frame(width: 30, alignment: .leading)
                Text(name).homeFont(17, urdu: 20, .medium, relativeTo: .body).foregroundStyle(Color.primary)
                Spacer(minLength: 8)
                Image(systemName: read ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: 24))
                    .foregroundStyle(read ? p.accent : Color(uiColor: .tertiaryLabel))
                    .contentTransition(.symbolEffect(.replace))
            }
            .frame(minHeight: 40)
            .contentShape(.rect)
        }
        .accessibilityAddTraits(read ? .isSelected : [])
    }
}

/// The khatms on Insights.
struct InsightsKhatmSection: View {
    @State private var store = KhatmStore.shared

    var body: some View {
        Section {
            InsightsCountRow(title: tr("khatmCompleted"), symbol: "checkmark.seal", value: store.log.finished.count)
            NavigationLink(value: Route.khatm) {
                HStack {
                    Text(tr("khatmJuzRead", localNumber(store.juzRead))).settingsFont(.body)
                    Spacer()
                    Text(verbatim: "\(Int(store.log.share * 100))%").settingsFont(.body).monospacedDigit().foregroundStyle(Color.secondary)
                }
            }
        } header: {
            SettingsSectionHeader(title: tr("khatm"))
        }
        .task { await store.load() }
    }
}
