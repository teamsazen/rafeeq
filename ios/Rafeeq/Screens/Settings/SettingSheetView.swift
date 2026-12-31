import SwiftUI

/// A settings choice on a sheet, drawn the iOS way. The bottom bar and the app's icon have
/// their own sheets with previews; the rest are a list of choices with a tick.
struct SettingSheetView: View {
    let sheet: SettingSheet

    var body: some View {
        switch sheet {
        case .tabBar: NativeTabBarSheet()
        case .appIcon: AppIconSheet()
        default: NativeOptionSheet(sheet: sheet)
        }
    }
}
