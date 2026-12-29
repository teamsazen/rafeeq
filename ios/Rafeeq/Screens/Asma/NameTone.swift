import SwiftUI

/// The names' one colouring, as the Android app's AsmaArt.kt: green ink on cream by day, gold
/// ink by night.
struct NameTone {
    /// The name itself.
    let ink: Color
    /// The page it is written on, and what is written under it.
    let paper: Color
    let text: Color
    /// "Asma'ul Husna - 14", and a kept name's heart.
    let label: Color
    /// The band the braid runs along, and the stars behind the numbers.
    let band: Color
    let tint: Color

    static let gold = Color(hex: 0xD2A650)
    static let starInk = Color(hex: 0xFFF3D6)
    static let light = NameTone(ink: Color(hex: 0x0A4A45), paper: Color(hex: 0xFFFBF1), text: Color(hex: 0x2A2117), label: Color(hex: 0x94651A), band: Color(hex: 0x0F5E59), tint: gold.opacity(0.07))
    static let dark = NameTone(ink: Color(hex: 0xEBD9A8), paper: Color(hex: 0x191D1C), text: Color(hex: 0xF6EEDC), label: gold, band: Color(hex: 0x0A3330), tint: gold.opacity(0.05))
}

extension Palette {
    var name: NameTone { dark ? .dark : .light }
}

/// "Asma'ul Husna - 14".
@MainActor
func numberTitle(_ number: Int) -> String { "\(tr("asmaulhusna")) - \(localNumber(number))" }
