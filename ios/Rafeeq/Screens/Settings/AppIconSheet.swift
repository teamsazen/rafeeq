import SwiftUI

/// The app's icon to choose, as an iOS sheet: each as it looks on the Home Screen.
struct AppIconSheet: View {
    @Environment(\.dismiss) private var dismiss
    @State private var end: CGFloat = 0

    var body: some View {
        let icons = AppIcons.shared
        NavigationStack {
            List {
                Section {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 3), spacing: 18) {
                        ForEach(AppIconChoice.allCases) { icon in
                            AppIconTile(icon: icon, selected: icon == icons.current) { icons.choose(icon) }
                        }
                    }
                    .padding(.vertical, 10)
                    .marksSheetEnd($end)
                }
            }
            .readableMargins()
            // Set on the list itself too: the sheet holds every row, so nothing scrolls or bounces.
            .scrollDisabled(true)
            .scrollBounceBehavior(.basedOnSize)
            .navigationTitle(tr("appIcon"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr("done")) { dismiss() }
                }
            }
        }
        .fitsSheetToContent(end: end)
        .haptic(.selection, trigger: icons.current)
        .presentationDragIndicator(.visible)
        .followsAppSettings()
    }
}
