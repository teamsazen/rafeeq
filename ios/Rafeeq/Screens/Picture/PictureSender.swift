import Photos
import SwiftUI

let pictureShareText = Brand.quran
    ? "Shared From Quran: Qibla & Prayer Times.\n\nYou Can Also Install The App: \(Links.store)"
    : "Shared From Rafeeq - Muslim Companion, Islamic App For Muslims.\n\nYou Can Also Install The App: \(Links.website)"

/// Shares, saves and copies an ayah's picture; [busy] while one is being drawn in full.
@MainActor @Observable
final class PictureSender {
    enum Done { case saved, failed, copied }

    var shared: SharedPicture?
    private(set) var busy = false
    /// What was just done, for a moment.
    private(set) var done: Done?

    func share(_ look: ShareLook, _ words: ShareWords, dark: Bool) {
        draw(look, words, dark) { png in
            let url = FileManager.default.temporaryDirectory.appending(path: "\(Brand.quran ? "Quran" : "Rafeeq") \(words.reference.replacing(":", with: "-")).png")
            guard (try? png.write(to: url)) != nil else { return }
            self.shared = SharedPicture(file: url)
        }
    }

    func save(_ look: ShareLook, _ words: ShareWords, dark: Bool) {
        draw(look, words, dark) { png in
            let saved = await Self.keep(png)
            if saved { Insights.shared.countPicture() }
            self.tell(saved ? .saved : .failed)
        }
    }

    func copy(_ words: ShareWords, translated: Bool) {
        UIPasteboard.general.string = words.plain(translated: translated)
        tell(.copied)
    }

    /// The picture in full: 1080 pixels on its shortest side.
    private func draw(_ look: ShareLook, _ words: ShareWords, _ dark: Bool, _ then: @escaping (Data) async -> Void) {
        guard !busy else { return }
        busy = true
        Task {
            if let image = await ShareCard.draw(look, words, dark: dark, px: Int(look.shape.size.width * 3)),
               let png = await Task.detached(operation: { image.pngData() }).value { await then(png) }
            busy = false
        }
    }

    private func tell(_ what: Done) {
        withAnimation(.smooth(duration: 0.25)) { done = what }
        Task {
            try? await Task.sleep(for: .seconds(2))
            if done == what { withAnimation(.smooth(duration: 0.25)) { done = nil } }
        }
    }

    /// Photos calls back away from the main thread.
    nonisolated private static func keep(_ png: Data) async -> Bool {
        guard await PHPhotoLibrary.requestAuthorization(for: .addOnly) == .authorized else { return false }
        do {
            try await PHPhotoLibrary.shared().performChanges { PHAssetCreationRequest.forAsset().addResource(with: .photo, data: png, options: nil) }
            return true
        } catch {
            return false
        }
    }
}

extension View {
    /// The system's share sheet for the picture [sender] made.
    func sharesPicture(_ sender: PictureSender) -> some View {
        @Bindable var sender = sender
        return sheet(item: $sender.shared) { picture in
            ActivityView(items: [picture.file, pictureShareText]) { Insights.shared.countPicture() }.presentationDetents([.medium, .large])
        }
    }
}
