import RafeeqCore
import SwiftUI

/// A reciter's photo, round; their initial until it has loaded, or if there is none.
struct ReciterPhoto: View {
    let reciter: Reciter
    let size: CGFloat
    @Environment(\.palette) private var p
    @State private var image: UIImage?

    var body: some View {
        ZStack {
            Circle().fill(p.accent.opacity(0.14))
            if let image {
                // Portraits: keep the face, near the top.
                Image(uiImage: image).resizable().scaledToFill()
                    .frame(width: size, height: size, alignment: .top)
                    .clipped()
                    .transition(.opacity)
            } else {
                Txt(String(reciter.englishName.prefix(1)), size * 0.42, p.accent, .semibold, family: .sans)
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
        .animation(.easeOut(duration: 0.25), value: image != nil)
        .task(id: reciter) { image = await ReciterPhotos.image(for: reciter) }
    }
}

/// Reciters' photos, fetched once from Wikimedia Commons and kept in the caches folder,
/// so they add nothing to the app's size.
@MainActor
enum ReciterPhotos {
    private static var memory: [Reciter: UIImage] = [:]
    private static let folder = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0].appending(path: "reciters")

    /// The photo if it is already here (in the app, in memory or the caches folder), without
    /// fetching. Reciters with no freely licensed photo online carry a small one in the app.
    static func cached(_ reciter: Reciter) -> UIImage? {
        if let image = memory[reciter] { return image }
        if let image = UIImage(named: "Reciter-\(reciter)") {
            memory[reciter] = image
            return image
        }
        let file = folder.appending(path: "\(reciter.rawValue).img")
        guard let data = try? Data(contentsOf: file), let image = UIImage(data: data) else { return nil }
        memory[reciter] = image
        return image
    }

    static func image(for reciter: Reciter) async -> UIImage? {
        if let image = cached(reciter) { return image }
        guard let url = reciter.photoURL else { return nil }
        let file = folder.appending(path: "\(reciter.rawValue).img")
        var request = URLRequest(url: url)
        request.setValue("Rafeeq/1.0 (iOS app)", forHTTPHeaderField: "User-Agent")
        guard let (data, response) = try? await URLSession.shared.data(for: request),
              (response as? HTTPURLResponse)?.statusCode == 200,
              let image = UIImage(data: data) else { return nil }
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? data.write(to: file)
        memory[reciter] = image
        return image
    }
}
