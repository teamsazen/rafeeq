import SwiftUI

/// The app's icon as a picture: the one chosen in Settings.
struct AppLogo: View {
    var size: CGFloat
    var corner: CGFloat?

    var body: some View {
        Image(AppIcons.picture)
            .resizable()
            .scaledToFill()
            .frame(width: size, height: size)
            .clipShape(.rect(cornerRadius: corner ?? size / 2, style: .continuous))
    }
}
