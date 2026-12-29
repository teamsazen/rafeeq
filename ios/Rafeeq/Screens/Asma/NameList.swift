import RafeeqCore
import SwiftUI

/// A page of names, one under another on cream paper; a tap opens a name, to go through this
/// page's names from there. Empty, it says why.
struct NameList: View {
    let list: [AsmaName]
    let searching: Bool
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p

    var body: some View {
        if list.isEmpty {
            if searching {
                ContentUnavailableView.search
            } else {
                ContentUnavailableView {
                    Label(tr("asmaFavouritesEmpty"), systemImage: "heart")
                } description: {
                    Text(tr("asmaFavouritesHint"))
                }
            }
        } else {
            let refs = list.map(\.ref)
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(Array(list.enumerated()), id: \.element.ref) { index, name in
                        NameRow(item: name) { nav.push(.asmaDetail(refs: refs, index: index)) }
                            .overlay(alignment: .top) {
                                if index > 0 {
                                    NameTone.gold.opacity(0.4).frame(height: 0.7).padding(.horizontal, 14)
                                }
                            }
                    }
                }
                .background(p.name.paper)
                .clipShape(.rect(cornerRadius: 28, style: .continuous))
                .frame(maxWidth: ReadableWidth.list)
                .padding(.horizontal, HomeStyle.side)
                .padding(.bottom, 24)
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.immediately)
        }
    }
}
