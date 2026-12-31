import CoreHaptics

/// What the film is felt as, played on the same clock as what is seen.
@MainActor
final class FilmTouch {
    private var engine: CHHapticEngine?

    init() {
        guard Haptics.on, CHHapticEngine.capabilitiesForHardware().supportsHaptics else { return }
        engine = try? CHHapticEngine()
        engine?.playsHapticsOnly = true
        try? engine?.start()
    }

    func play(_ cue: FilmTime.Cue) {
        guard let engine, let pattern = try? CHHapticPattern(events: events(cue), parameterCurves: curves(cue)) else { return }
        // It stops by itself when the app leaves the screen.
        try? engine.start()
        try? engine.makePlayer(with: pattern).start(atTime: CHHapticTimeImmediate)
    }

    func stop() { engine?.stop() }

    private func events(_ cue: FilmTime.Cue) -> [CHHapticEvent] {
        let k = Float(cue.strength)
        func tap(_ strength: Float, _ sharp: Float, at: TimeInterval = 0) -> CHHapticEvent {
            CHHapticEvent(eventType: .hapticTransient, parameters: [.init(parameterID: .hapticIntensity, value: strength), .init(parameterID: .hapticSharpness, value: sharp)], relativeTime: at)
        }
        return switch cue.touch {
        case .tick: [tap(0.45 * k, 0.75)]
        case .soft: [tap(0.45 * k, 0.2)]
        case .tap: [tap(0.75 * k, 0.45)]
        case .firm: [tap(1, 0.5), tap(0.5, 0.8, at: 0.07)]
        case .writing:
            [CHHapticEvent(eventType: .hapticContinuous, parameters: [.init(parameterID: .hapticIntensity, value: 0.42 * k), .init(parameterID: .hapticSharpness, value: 0.12)], relativeTime: 0, duration: 0.9)]
        }
    }

    /// The writing rises as the letters come and dies away with the last.
    private func curves(_ cue: FilmTime.Cue) -> [CHHapticParameterCurve] {
        guard cue.touch == .writing else { return [] }
        return [CHHapticParameterCurve(parameterID: .hapticIntensityControl, controlPoints: [
            .init(relativeTime: 0, value: 0.05), .init(relativeTime: 0.4, value: 1), .init(relativeTime: 0.9, value: 0),
        ], relativeTime: 0)]
    }
}
