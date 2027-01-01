import SceneKit
import SwiftUI

/// A 3D scene drawn all the time it is shown; its [delegate] moves it, frame by frame.
struct StageView: UIViewRepresentable {
    let scene: SCNScene
    let camera: SCNNode
    let delegate: SCNSceneRendererDelegate

    func makeUIView(context: Context) -> SCNView {
        let v = SCNView(frame: .zero, options: nil)
        v.scene = scene
        v.pointOfView = camera
        v.delegate = delegate
        v.antialiasingMode = .multisampling4X
        // An even 60: at 120 the phone warms up and frames start to drop.
        v.preferredFramesPerSecond = 60
        v.rendersContinuously = true
        v.isPlaying = true
        v.isUserInteractionEnabled = false
        v.backgroundColor = .clear
        return v
    }

    func updateUIView(_ view: SCNView, context: Context) {}

    static func dismantleUIView(_ view: SCNView, coordinator: ()) {
        view.isPlaying = false
        view.delegate = nil
        view.scene = nil
    }
}
