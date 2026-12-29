import RafeeqCore
import SwiftUI

/// Allah's 99 names, under the system bar with its search field: all the names, or the ones
/// kept, chosen with a tap at the top.
struct AsmaListScreen: View {
    @State private var store = AsmaStore.shared
    @State private var tab = AsmaTab.all
    @State private var query = ""

    var body: some View {
        let favourites = RafeeqCore.Settings.shared.asmaFavourites.filter { $0.hasPrefix("a") }
        VStack(spacing: 0) {
            Picker(tr("asmaulhusna"), selection: $tab) {
                Text(tr("asmaAll")).tag(AsmaTab.all)
                Text(favourites.isEmpty ? tr("asmaTabFavourites") : "\(tr("asmaTabFavourites")) (\(localNumber(favourites.count)))")
                    .tag(AsmaTab.favourites)
            }
            .pickerStyle(.segmented)
            .labelsHidden()
            .padding(.horizontal, HomeStyle.side)
            .padding(.vertical, 8)
            .frame(maxWidth: ReadableWidth.list + 2 * HomeStyle.side)
            if let all = store.allah {
                SegmentPager(selection: $tab) { shown in
                    let names = shown == .all ? all : favourites.compactMap(store.find)
                    NameList(list: AsmaSearch.search(names, query), searching: !query.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            } else {
                ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: tr("asmaSearchHint"))
        .settingsPageTitle(tr("asmaulhusna"))
        .task { await store.load() }
    }
}
