import RafeeqCore
import SwiftUI

/// The duas under the khatm: their house, by day or, in the dark theme, by night.
struct DuaHouseCard: View {
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        Button { nav.push(.duas()) } label: {
            VStack(alignment: .leading, spacing: 0) {
                Text(tr("duas")).homeFont(20, urdu: 24, .semibold, relativeTo: .title3).fixedSize()
                Text(tr("duasCard")).homeFont(14, urdu: 17, relativeTo: .subheadline).opacity(0.82).lineLimit(3).frame(width: 140, alignment: .leading).padding(.top, 3)
                Spacer(minLength: 10)
                Text(tr("duasOpenHouse")).homeFont(15, urdu: 18, .semibold, relativeTo: .subheadline)
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .frame(height: 38)
                    .background(Color(hex: 0x125E5C), in: .capsule)
            }
            .foregroundStyle(p.dark ? .white : Color(hex: 0x1D3A38))
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .frame(height: 200)
            .background(alignment: .trailing) {
                Image(p.dark ? .duaHouseNight : .duaHouseDay).resizable().scaledToFill().frame(width: 212, height: 200).clipped().accessibilityHidden(true)
            }
            .background(DuaHouse.ground(p.dark))
            .clipShape(.rect(cornerRadius: HomeStyle.corner, style: .continuous))
            .contentShape(.rect(cornerRadius: HomeStyle.corner, style: .continuous))
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(HomePress())
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
    }
}
