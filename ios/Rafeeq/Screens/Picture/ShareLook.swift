import RafeeqCore
import SwiftUI

enum ShareTone: String, CaseIterable, Identifiable, Sendable {
    case auto, light, dark

    var id: String { rawValue }
    var title: String { switch self { case .auto: "auto"; case .light: "shareLight"; case .dark: "shareDark" } }
}

enum ShareName: String, CaseIterable, Identifiable, Sendable {
    case calligraphy, plain, none

    var id: String { rawValue }
}

/// A picture's shape, its shortest side 360 units.
enum ShareShape: String, CaseIterable, Identifiable, Sendable {
    case square, post, story, wide

    var id: String { rawValue }
    /// Its name's key in the strings, and that of where it is for.
    var title: String { "shape" + rawValue.prefix(1).uppercased() + rawValue.dropFirst() }
    var place: String { title + "For" }

    var size: CGSize {
        switch self {
        case .square: CGSize(width: 360, height: 360)
        case .post: CGSize(width: 360, height: 450)
        case .story: CGSize(width: 360, height: 640)
        case .wide: CGSize(width: 640, height: 360)
        }
    }

    /// The largest it can be in [room].
    func fit(_ room: CGSize) -> CGSize {
        let by = max(min(room.width / size.width, room.height / size.height), 0.05)
        return CGSize(width: size.width * by, height: size.height * by)
    }
}

/// Everything chosen about a picture but its ayah.
struct ShareLook: Hashable, Sendable {
    var design = ShareDesign.safha
    var tone = ShareTone.auto
    var name = ShareName.calligraphy
    var translation = true
    var number = true
    var app = true
    /// Text sizes in percent of the design's own.
    var arabicSize = 100
    var translationSize = 100
    var shape = ShareShape.square

    func dark(_ theme: Bool) -> Bool { tone == .auto ? theme : tone == .dark }

    /// The look to open every picture with, once one was chosen for good.
    @MainActor static var kept: ShareLook? {
        get { RafeeqCore.Settings.shared.string(key).flatMap(ShareLook.init(text:)) }
        set { RafeeqCore.Settings.shared.setString(key, newValue?.text ?? "") }
    }

    private static let key = "shareLook"

    private var text: String {
        [design.rawValue, tone.rawValue, name.rawValue, "\(translation)", "\(number)", "\(app)", "\(arabicSize)", "\(translationSize)", shape.rawValue].joined(separator: ",")
    }

    private init?(text: String) {
        let p = text.split(separator: ",").map(String.init)
        guard p.count == 9, let design = ShareDesign(rawValue: p[0]), let tone = ShareTone(rawValue: p[1]), let name = ShareName(rawValue: p[2]),
              let arabic = Int(p[6]), let translated = Int(p[7]), let shape = ShareShape(rawValue: p[8]) else { return nil }
        self.init(design: design, tone: tone, name: name, translation: p[3] == "true", number: p[4] == "true", app: p[5] == "true",
                  arabicSize: arabic, translationSize: translated, shape: shape)
    }

    init(design: ShareDesign = .safha, tone: ShareTone = .auto, name: ShareName = .calligraphy, translation: Bool = true, number: Bool = true,
         app: Bool = true, arabicSize: Int = 100, translationSize: Int = 100, shape: ShareShape = .square) {
        self.design = design
        self.tone = tone
        self.name = name
        self.translation = translation
        self.number = number
        self.app = app
        self.arabicSize = arabicSize
        self.translationSize = translationSize
        self.shape = shape
    }
}
