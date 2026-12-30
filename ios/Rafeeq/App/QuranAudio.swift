import AVFoundation
import MediaPlayer
import RafeeqCore
import UIKit

enum PlaybackScope: Sendable { case surah, juz }

/// When the recitation stops by itself: after a while, or at the end of the surah or juz.
enum SleepTimer: Equatable, Sendable {
    case minutes(Int)
    case endOfSection
}

/// Where in the ayah the recitation is, in milliseconds. It moves five times a second, so it is
/// apart from what else the player shows: only what draws the time follows it.
struct AudioClock {
    var position = 0
    var duration = 0
}

/// What the player shows. Times in milliseconds.
struct AudioState {
    var surahNumber: Int?
    var surahName = ""
    var scope = PlaybackScope.surah
    var scopeNumber: Int?
    var reciter = Reciter.allCases[0]
    var ayahs: [Ayah] = []
    var currentIndex = 0
    var isPlaying = false
    var isLoading = false
    var isBuffering = false
    var isVisible = false
    var isComplete = false
    /// Counts down after the last ayah before the player hides.
    var endRemaining = 0

    static let provisional = 10_000
    static let endGrace = 10_000

    var currentAyah: Ayah? { currentIndex < ayahs.count ? ayahs[currentIndex] : nil }
    var canGoPrevious: Bool { currentIndex > 0 }
    var canGoNext: Bool { currentIndex + 1 < ayahs.count }
    var lastNumber: Int { scope == .juz ? 30 : 114 }
    var canPlayPreviousSelection: Bool { (scopeNumber ?? 1) > 1 }
    var canPlayNextSelection: Bool { (scopeNumber ?? lastNumber) < lastNumber }

    var endProgress: Double {
        isComplete ? min(1, max(0, Double(Self.endGrace - endRemaining) / Double(Self.endGrace))) : 0
    }

    /// The fraction of the ayah recited [since] the clock's report; until a duration is known, against ten seconds.
    func progress(_ clock: AudioClock, since: TimeInterval) -> Double {
        let unknown = (clock.position == 0 && (isLoading || isBuffering)) || clock.duration <= 0
        let ahead = isPlaying && !isBuffering && clock.duration > 0 ? min(250, since * 1000) : 0
        return min(1, max(0, (Double(clock.position) + ahead) / Double(unknown ? Self.provisional : clock.duration)))
    }
}

/**
 * Quran recitation, as the Android app's QuranAudio: a surah or juz as a queue of
 * ayah recordings. The player holds the ayah playing and the next one, so ayahs
 * follow each other without a gap; it keeps playing with the screen locked and
 * shows on the lock screen.
 */
@MainActor @Observable
final class QuranAudio {
    static let shared = QuranAudio()

    private static let lastPlayed = "global_last_played_index"
    static let selectedReciterKey = "KEY_SELECTED_RECITER"

    private(set) var state = AudioState()
    private(set) var clock = AudioClock()
    /// The sleep timer, if one is set, and when a timed one stops the recitation.
    private(set) var sleep: SleepTimer?
    private(set) var sleepEnds: Date?
    /// How many times each ayah is recited before the next, for learning it by heart; 0 is without end.
    private(set) var repeats = 1
    /// The ayah reciter chosen in Quran settings.
    private(set) var selectedReciter = Reciter.of(RafeeqCore.Settings.shared.string(selectedReciterKey))

    @ObservationIgnored private let player = AVQueuePlayer()
    @ObservationIgnored private var indexes: [ObjectIdentifier: Int] = [:]
    /// The item playing, which time its ayah is being recited, and the ayah queued after it.
    @ObservationIgnored private var playing: AVPlayerItem?
    @ObservationIgnored private var recital = 1
    @ObservationIgnored private var queued: Int?
    @ObservationIgnored private var switching = false
    @ObservationIgnored private var endTimer: Task<Void, Never>?
    @ObservationIgnored private var sleepTask: Task<Void, Never>?
    /// The lock screen's picture: the reciter's photo, or the app's logo until it has loaded.
    @ObservationIgnored private var artwork: (reciter: Reciter, photo: Bool, art: MPMediaItemArtwork)?
    @ObservationIgnored private var generation = 0
    @ObservationIgnored private var observations: [NSKeyValueObservation] = []
    @ObservationIgnored private var timeObserver: Any?

    private init() {
        player.actionAtItemEnd = .advance
        observations.append(player.observe(\.currentItem, options: [.new]) { [weak self] _, _ in
            Task { @MainActor in self?.itemChanged() }
        })
        observations.append(player.observe(\.timeControlStatus, options: [.new]) { [weak self] _, _ in
            Task { @MainActor in self?.statusChanged() }
        })
        timeObserver = player.addPeriodicTimeObserver(forInterval: CMTime(value: 1, timescale: 5), queue: .main) { [weak self] _ in
            MainActor.assumeIsolated { self?.tick() }
        }
        remoteCommands()
    }

    // MARK: - Choosing

    /// Saves [reciter] and, if something is playing, carries on with it from the same ayah.
    func chooseReciter(_ reciter: Reciter) async {
        guard reciter != selectedReciter else { return }
        selectedReciter = reciter
        RafeeqCore.Settings.shared.setString(Self.selectedReciterKey, reciter.identifier)
        await reload()
    }

    func playSurah(_ surah: Int, startAyah: Int = 1) async {
        guard let text = try? await AppData.shared.quran() else { return }
        let ayahs = text.surah(surah).ayahs
        let index = max(0, ayahs.firstIndex { $0.numberInSurah == startAyah } ?? 0)
        await play(.surah, surah, ayahs, index)
    }

    func playJuz(_ juz: Int, startGlobal: Int? = nil) async {
        guard let ayahs = try? await AppData.shared.quran().juz(juz), !ayahs.isEmpty else { return }
        let index = startGlobal.flatMap { g in ayahs.firstIndex { $0.number == g } } ?? 0
        await play(.juz, juz, ayahs, index)
    }

    /// Plays the chosen reciter from the current ayah, after a change of reciter.
    func reload() async {
        let s = state
        guard let number = s.scopeNumber, !s.ayahs.isEmpty else { return }
        await play(s.scope, number, s.ayahs, s.currentIndex, force: true)
    }

    private func play(_ scope: PlaybackScope, _ number: Int, _ ayahs: [Ayah], _ index: Int, force: Bool = false) async {
        guard !ayahs.isEmpty else { return }
        endTimer?.cancel()
        // The same selection again: start from the ayah without reloading.
        if !force, state.scope == scope, state.scopeNumber == number, state.ayahs.count == ayahs.count, !state.ayahs.isEmpty {
            state.isVisible = true
            state.isComplete = false
            state.endRemaining = 0
            // The paused ayah resumes where it stopped; another starts from its beginning.
            if index != state.currentIndex || player.currentItem == nil { load(index) }
            activate()
            player.play()
            return
        }
        generation += 1
        let load = generation
        guard let text = try? await AppData.shared.quran(), load == generation else { return }
        let reciter = selectedReciter
        clock = AudioClock()
        state = AudioState(
            surahNumber: ayahs[index].surahNumber,
            surahName: text.surah(ayahs[index].surahNumber).englishName,
            scope: scope,
            scopeNumber: number,
            reciter: reciter,
            ayahs: ayahs,
            currentIndex: index,
            isLoading: true,
            isVisible: true
        )
        activate()
        self.load(index)
        player.play()
        state.isLoading = false
    }

    // MARK: - Controls

    func togglePlayPause() {
        guard !state.isLoading, !state.ayahs.isEmpty else { return }
        if player.timeControlStatus != .paused {
            player.pause()
        } else {
            if state.isComplete || player.currentItem == nil {
                endTimer?.cancel()
                state.isComplete = false
                state.endRemaining = 0
                state.isVisible = true
                load(0)
            }
            activate()
            player.play()
        }
    }

    func previous() {
        if state.canGoPrevious { load(state.currentIndex - 1) } else { player.seek(to: .zero) }
    }

    func next() {
        if state.canGoNext { load(state.currentIndex + 1) }
    }

    func previousOrPreviousSelection() {
        if state.canGoPrevious {
            previous()
        } else if state.canPlayPreviousSelection {
            Task { await playAdjacent(-1, startAtEnd: true) }
        }
    }

    func nextOrNextSelection() {
        if state.canGoNext {
            next()
        } else if state.canPlayNextSelection {
            Task { await playAdjacent(1) }
        }
    }

    func jumpTo(globalAyah: Int) {
        if let index = state.ayahs.firstIndex(where: { $0.number == globalAyah }) { load(index) }
    }

    func playAdjacent(_ offset: Int, startAtEnd: Bool = false) async {
        guard let current = state.scopeNumber else { return }
        let target = current + offset
        guard target >= 1, target <= state.lastNumber else { return }
        endTimer?.cancel()
        if state.scope == .juz {
            let start = startAtEnd ? (try? await AppData.shared.quran().juz(target).last?.number) : nil
            await playJuz(target, startGlobal: start ?? nil)
        } else {
            guard let surah = try? await AppData.shared.quran().surah(target) else { return }
            await playSurah(target, startAyah: startAtEnd ? (surah.ayahs.last?.numberInSurah ?? 1) : 1)
        }
    }

    /// Sets the sleep timer, or turns it off with nil.
    func setSleep(_ timer: SleepTimer?) {
        sleepTask?.cancel()
        sleep = timer
        sleepEnds = nil
        guard case .minutes(let minutes)? = timer else { return }
        sleepEnds = Date().addingTimeInterval(Double(minutes) * 60)
        sleepTask = Task {
            try? await Task.sleep(for: .seconds(minutes * 60))
            if !Task.isCancelled { stop() }
        }
    }

    /// Recites each ayah [times] over, counted from now; 0 is without end.
    func setRepeats(_ times: Int) {
        repeats = times
        recital = 1
        for item in player.items() where item !== player.currentItem { player.remove(item) }
        queued = nil
        if player.currentItem != nil { enqueueNext() }
    }

    func stop() {
        repeats = 1
        endTimer?.cancel()
        sleepTask?.cancel()
        sleep = nil
        sleepEnds = nil
        generation += 1
        switching = true
        player.pause()
        player.removeAllItems()
        indexes = [:]
        playing = nil
        queued = nil
        switching = false
        state = AudioState()
        clock = AudioClock()
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    // MARK: - Internals

    private func activate() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .spokenAudio)
        try? session.setActive(true)
    }

    private func item(_ index: Int) -> AVPlayerItem {
        let ayah = state.ayahs[index]
        let url = state.reciter.ayahLink(ayah: ayah.number, surah: ayah.surahNumber, ayahInSurah: ayah.numberInSurah)
        let item = AVPlayerItem(url: url)
        indexes[ObjectIdentifier(item)] = index
        return item
    }

    /// Starts the queue at [index]: that ayah and what follows it.
    private func load(_ index: Int) {
        switching = true
        player.removeAllItems()
        indexes = [:]
        state.currentIndex = index
        clock = AudioClock()
        let first = item(index)
        player.insert(first, after: nil)
        playing = first
        recital = 1
        queued = nil
        enqueueNext()
        switching = false
        itemChanged()
    }

    private func enqueueNext() {
        guard queued == nil else { return }
        let next = repeats == 0 || recital < repeats ? state.currentIndex : state.currentIndex + 1
        guard next < state.ayahs.count else { return }
        player.insert(item(next), after: player.items().last)
        queued = next
    }

    private func itemChanged() {
        guard !switching else { return }
        guard let current = player.currentItem else {
            // The queue ran out: the last ayah has ended. The recitation carries on into the
            // next surah or juz until it is stopped (or the sleep timer says so); only after
            // the last one does the player wait, then hide.
            if !state.ayahs.isEmpty, !state.isComplete, generation > 0, queued == nil, state.currentIndex == state.ayahs.count - 1 {
                if sleep == .endOfSection {
                    stop()
                } else if state.canPlayNextSelection {
                    Task { await playAdjacent(1) }
                } else {
                    startEndCountdown()
                }
            }
            return
        }
        guard let index = indexes[ObjectIdentifier(current)] else { return }
        if current !== playing {
            recital = index == state.currentIndex ? recital + 1 : 1
            playing = current
            queued = nil
        }
        state.currentIndex = index
        if let ayah = state.currentAyah {
            state.surahNumber = ayah.surahNumber
            Task {
                if let text = try? await AppData.shared.quran() { state.surahName = text.surah(ayah.surahNumber).englishName }
                nowPlaying()
            }
            RafeeqCore.Settings.shared.setInt(Self.lastPlayed, ayah.number - 1)
        }
        enqueueNext()
        nowPlaying()
    }

    private func statusChanged() {
        guard !state.ayahs.isEmpty else { return }
        switch player.timeControlStatus {
        case .playing:
            state.isPlaying = true
            state.isBuffering = false
        case .waitingToPlayAtSpecifiedRate:
            state.isPlaying = true
            state.isBuffering = true
        default:
            state.isPlaying = false
            state.isBuffering = false
        }
        nowPlaying()
    }

    private func tick() {
        guard let item = player.currentItem, !state.ayahs.isEmpty else { return }
        clock = AudioClock(position: Self.millis(item.currentTime()), duration: Self.millis(item.duration))
    }

    private static func millis(_ time: CMTime) -> Int {
        guard time.isNumeric, time.seconds.isFinite else { return 0 }
        return max(0, Int(time.seconds * 1000))
    }

    /// After the last ayah the player stays for ten seconds, offering the next selection, then hides.
    private func startEndCountdown() {
        endTimer?.cancel()
        clock.position = clock.duration
        state.isPlaying = false
        state.isLoading = false
        state.isBuffering = false
        state.isVisible = true
        state.isComplete = true
        state.endRemaining = AudioState.endGrace
        endTimer = Task {
            while state.endRemaining > 0 {
                try? await Task.sleep(for: .milliseconds(100))
                if Task.isCancelled { return }
                state.endRemaining = max(0, state.endRemaining - 100)
            }
            state.isVisible = false
        }
    }

    // MARK: - Lock screen

    private func nowPlaying() {
        guard let ayah = state.currentAyah else { return }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: "\(state.surahName) \(ayah.numberInSurah)",
            MPMediaItemPropertyArtist: state.reciter.englishName,
            MPMediaItemPropertyAlbumTitle: "Quran",
            MPNowPlayingInfoPropertyElapsedPlaybackTime: Double(clock.position) / 1000,
            MPMediaItemPropertyPlaybackDuration: Double(clock.duration) / 1000,
            MPNowPlayingInfoPropertyPlaybackRate: state.isPlaying ? 1.0 : 0.0,
        ]
        if let art = artwork(for: state.reciter) { info[MPMediaItemPropertyArtwork] = art }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }

    /// The reciter's photo for the lock screen, Dynamic Island and Control Centre; the
    /// app's logo while the photo loads (then it swaps in), or for reciters without one.
    private func artwork(for reciter: Reciter) -> MPMediaItemArtwork? {
        if let artwork, artwork.reciter == reciter { return artwork.art }
        if let photo = ReciterPhotos.cached(reciter) {
            let art = Self.makeArtwork(photo)
            artwork = (reciter, true, art)
            return art
        }
        let logo = UIImage(named: Brand.quran ? "QuranLogo" : Ramadan.on ? "RamadanLogo" : "RafeeqLogo")
        let art = logo.map { Self.makeArtwork($0, fill: false) }
        if let art { artwork = (reciter, false, art) }
        if reciter.photoURL != nil {
            Task {
                guard await ReciterPhotos.image(for: reciter) != nil, state.reciter == reciter else { return }
                artwork = nil
                nowPlaying()
            }
        }
        return art
    }

    /// Made outside the main actor: the system asks for the image on its own queue.
    nonisolated private static func makeArtwork(_ image: UIImage, fill: Bool = true) -> MPMediaItemArtwork {
        let square = square(image, fill: fill)
        return MPMediaItemArtwork(boundsSize: square.size) { _ in square }
    }

    /// [image] as an opaque 1:1 square, as the lock screen, Dynamic Island and Control Centre
    /// want it: each rounds its corners to suit itself, so the square is left sharp. A photo
    /// fills it, cut to the middle across and to the top down so a portrait keeps the face;
    /// a logo sits whole on its own background colour.
    nonisolated private static func square(_ image: UIImage, fill: Bool) -> UIImage {
        let side: CGFloat = 600
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        let size = image.size
        guard size.width > 0, size.height > 0 else { return image }
        return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { context in
            if fill {
                let scale = side / min(size.width, size.height)
                let drawn = CGSize(width: size.width * scale, height: size.height * scale)
                image.draw(in: CGRect(x: (side - drawn.width) / 2, y: 0, width: drawn.width, height: drawn.height))
            } else {
                // The logo's own corner colour behind it, so it reads as one tile.
                corner(image).setFill()
                context.fill(CGRect(x: 0, y: 0, width: side, height: side))
                let scale = side / max(size.width, size.height)
                let drawn = CGSize(width: size.width * scale, height: size.height * scale)
                image.draw(in: CGRect(x: (side - drawn.width) / 2, y: (side - drawn.height) / 2, width: drawn.width, height: drawn.height))
            }
        }
    }

    /// The colour at [image]'s top left corner, or white if it is see-through there.
    nonisolated private static func corner(_ image: UIImage) -> UIColor {
        guard let cg = image.cgImage else { return .white }
        var pixel = [UInt8](repeating: 0, count: 4)
        let drawn = pixel.withUnsafeMutableBytes { bytes -> Bool in
            guard let context = CGContext(data: bytes.baseAddress, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4,
                                          space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return false }
            context.draw(cg, in: CGRect(x: 0, y: 1 - CGFloat(cg.height), width: CGFloat(cg.width), height: CGFloat(cg.height)))
            return true
        }
        guard drawn, pixel[3] > 200 else { return .white }
        return UIColor(red: CGFloat(pixel[0]) / 255, green: CGFloat(pixel[1]) / 255, blue: CGFloat(pixel[2]) / 255, alpha: 1)
    }

    private func remoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.playCommand.addTarget { [weak self] _ in
            MainActor.assumeIsolated { if self?.player.timeControlStatus == .paused { self?.togglePlayPause() } }
            return .success
        }
        center.pauseCommand.addTarget { [weak self] _ in
            MainActor.assumeIsolated { self?.player.pause() }
            return .success
        }
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            MainActor.assumeIsolated { self?.togglePlayPause() }
            return .success
        }
        center.nextTrackCommand.addTarget { [weak self] _ in
            MainActor.assumeIsolated { self?.nextOrNextSelection() }
            return .success
        }
        center.previousTrackCommand.addTarget { [weak self] _ in
            MainActor.assumeIsolated { self?.previousOrPreviousSelection() }
            return .success
        }
    }
}
