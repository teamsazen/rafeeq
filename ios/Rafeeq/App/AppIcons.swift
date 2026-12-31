import Observation
import UIKit

/// The app's icon, chosen in Settings: light unless another is picked. The Home Screen and the
/// notifications show it, and so does every place in the app with the icon in it (a shared ayah,
/// a name's picture, onboarding). Drawn by scripts/icons.sh.
enum AppIconChoice: String, CaseIterable, Identifiable {
    case light, medium, dark, calligraphy, moon, classic

    var id: String { rawValue }
    /// Its name among the app's icons (ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES); none is the app's own.
    var alternate: String? { self == .light ? nil : "AppIcon\(rawValue.capitalized)" }
    var picture: String { "Icon\(rawValue.capitalized)" }
    var titleKey: String { "icon\(rawValue.capitalized)" }
}

@MainActor @Observable
final class AppIcons {
    static let shared = AppIcons()

    /// The Quran app has its one icon, and a Mac's icon can't be changed.
    static var offered: Bool { !Brand.quran && !isMac && UIApplication.shared.supportsAlternateIcons }
    /// The icon in use, among the app's pictures.
    static var picture: String { Brand.quran ? "QuranLogo" : shared.current.picture }

    private(set) var current: AppIconChoice

    private init() {
        // iOS remembers which one is on.
        let name = UIApplication.shared.alternateIconName
        current = AppIconChoice.allCases.first { $0.alternate == name } ?? .light
    }

    func choose(_ icon: AppIconChoice) {
        guard icon != current else { return }
        let before = current
        current = icon
        Task {
            do {
                // iOS says so itself, with the new icon.
                try await UIApplication.shared.setAlternateIconName(icon.alternate)
            } catch {
                current = before
            }
        }
    }
}
