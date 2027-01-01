import RafeeqCore
import SwiftUI

/// The khatm under Explore: the Mushaf on its stand, and how far it has been read.
struct KhatmCard: View {
    @State private var store = KhatmStore.shared
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language

    var body: some View {
        Button { nav.push(.khatm) } label: {
            VStack(alignment: .leading, spacing: 0) {
                Text(tr("khatm")).homeFont(20, urdu: 23, .semibold, relativeTo: .title3).fixedSize()
                Group {
                    if store.started {
                        Text(verbatim: "\(tr("juz")) \(localNumber(store.juz))")
                        Text(tr("khatmPageOf", localNumber(store.marker), localNumber(548)))
                    } else {
                        Text(tr("khatmCardNew")).lineLimit(3)
                    }
                }
                .homeFont(14, urdu: 16, relativeTo: .subheadline)
                .opacity(0.8)
                .padding(.top, 2)
                Spacer(minLength: 14)
                if store.started {
                    Text(verbatim: "\(Int(store.log.share * 100))%").font(.system(size: 30, weight: .semibold)).monospacedDigit()
                    HomeProgressBar(value: store.log.share, height: 7, color: HomeStyle.gold, track: .white.opacity(0.2)).padding(.top, 6)
                } else {
                    Text(tr("khatmStart")).homeFont(15, urdu: 17, .semibold, relativeTo: .subheadline)
                        .foregroundStyle(Color(hex: 0x2A1A08))
                        .padding(.horizontal, 16)
                        .frame(height: 38)
                        .background(HomeStyle.gold, in: .capsule)
                }
            }
            .foregroundStyle(.white)
            .frame(maxWidth: 136, alignment: .leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .frame(height: 172)
            .background { picture }
            .background(Color(hex: 0x150B07))
            .clipShape(.rect(cornerRadius: HomeStyle.corner, style: .continuous))
            .contentShape(.rect(cornerRadius: HomeStyle.corner, style: .continuous))
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(HomePress())
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .task { await store.load() }
    }

    /// At the far side, going into the dark under the words. Never mirrored: it has writing.
    private var picture: some View {
        Image(.khatmBook)
            .resizable()
            .scaledToFill()
            .frame(width: 244, height: 172)
            .clipped()
            .overlay {
                LinearGradient(stops: [.init(color: Color(hex: 0x150B07), location: 0), .init(color: Color(hex: 0x150B07, opacity: 0.55), location: 0.25), .init(color: .clear, location: 0.5)],
                               startPoint: language.rtl ? .trailing : .leading, endPoint: language.rtl ? .leading : .trailing)
            }
            .frame(maxWidth: .infinity, alignment: .trailing)
            .accessibilityHidden(true)
    }
}
