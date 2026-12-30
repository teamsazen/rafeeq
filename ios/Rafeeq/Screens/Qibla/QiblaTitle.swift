import RafeeqCore
import SwiftUI

/// The tab's name, and under it the place the Qibla is worked out from: a tap opens the location sheet.
struct QiblaTitle: View {
    let location: UserLocation?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(tr("qibla"))
                .homeFont(30, urdu: 27, .bold, relativeTo: .title)
                .accessibilityAddTraits(.isHeader)
            Button(action: LocationSheet.shared.show) {
                HStack(spacing: 4) {
                    Image(systemName: "location.fill").font(.system(size: 11))
                    Text(place).homeFont(14, urdu: 14, relativeTo: .subheadline)
                }
                .foregroundStyle(Color.secondary)
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("\(tr("location")), \(place)")
        }
        .lineLimit(1)
        .minimumScaleFactor(0.75)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .frame(minHeight: HomeTitle.height, alignment: .leading)
    }

    private var place: String {
        guard let location else { return tr("locationNotSet") }
        let place = [location.city, location.country]
            .compactMap { $0?.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
            .joined(separator: ", ")
        return place.isEmpty ? String(format: "%.2f, %.2f", location.latitude, location.longitude) : place
    }
}
