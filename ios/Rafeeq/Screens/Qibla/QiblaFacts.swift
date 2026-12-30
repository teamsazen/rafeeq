import CoreLocation
import RafeeqCore
import SwiftUI

/// The Qibla's direction from North, and how far Makkah is.
struct QiblaFacts: View {
    let location: UserLocation
    let bearing: Double

    var body: some View {
        HStack(spacing: 0) {
            fact("\(Int(bearing.rounded()) % 360)°", tr("qiblaFromNorth"))
            Rectangle().fill(Color(uiColor: .separator)).frame(width: 1, height: 34)
            fact(distance, tr("qiblaToMakkah"))
        }
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
    }

    private func fact(_ value: String, _ name: String) -> some View {
        VStack(spacing: 1) {
            Text(verbatim: value)
                .font(.system(.title3, weight: .semibold))
                .monospacedDigit()
                .environment(\.layoutDirection, .leftToRight)
            Text(name)
                .homeFont(13, urdu: 16, relativeTo: .footnote)
                .foregroundStyle(Color.secondary)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    /// Kilometres, or miles where roads are in them.
    private var distance: String {
        let metres = CLLocation(latitude: location.latitude, longitude: location.longitude)
            .distance(from: CLLocation(latitude: 21.422487, longitude: 39.826206))
        let miles = Locale.current.measurementSystem != .metric
        let value = Int((metres / (miles ? 1609.344 : 1000)).rounded())
        return value.formatted(.number.locale(Locale(identifier: "en"))) + (miles ? " mi" : " km")
    }
}
