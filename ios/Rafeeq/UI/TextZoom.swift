import SwiftUI

private struct TextZoomKey: EnvironmentKey {
    static let defaultValue: CGFloat = 1
}

extension EnvironmentValues {
    /// How much bigger or smaller two fingers have made the words here (homeFont's and the Arabic).
    var textZoom: CGFloat {
        get { self[TextZoomKey.self] }
        set { self[TextZoomKey.self] = newValue }
    }
}
