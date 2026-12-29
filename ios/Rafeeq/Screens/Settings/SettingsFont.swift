import SwiftUI

/// Text in a system text style: San Francisco in English, Jameel Noori Nastaleeq in Urdu at the
/// matching size. Both follow Dynamic Type.
struct SettingsFont: ViewModifier {
    let style: Font.TextStyle
    @Environment(\.appLanguage) private var language

    func body(content: Content) -> some View {
        if language == .urdu {
            content.font(.custom("Jameel Noori Nastaleeq", size: urduSize, relativeTo: style))
        } else {
            content.font(.system(style))
        }
    }

    /// Jameel Noori draws small for its size, so it sits a little over the system size.
    private var urduSize: CGFloat {
        switch style {
        case .largeTitle: 34
        case .title, .title2, .title3: 24
        case .headline: 18
        case .subheadline, .footnote, .caption, .caption2: 15
        default: 17
        }
    }
}

extension View {
    func settingsFont(_ style: Font.TextStyle) -> some View { modifier(SettingsFont(style: style)) }
}
