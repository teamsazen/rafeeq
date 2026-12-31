import RafeeqCore
import SwiftUI

/// The sky at this time of the day, with what is on and what is next; on another day, at its noon
/// with its sunrise and sunset.
struct PrayerSkyCard: View {
    let day: PrayerDay
    let now: LocalDateTime
    let today: Bool
    let friday: Bool
    let running: DayTime?
    @Environment(\.appLanguage) private var language

    var body: some View {
        let t = day.today
        let next = coming
        HStack(alignment: .top) {
            if !today {
                words(tr("prayerSunrise"), time(day.local(t.sunrise)))
                Spacer(minLength: 12)
                words(tr("homeSunset"), time(day.local(t.maghrib)), .trailing)
            } else {
                if let running {
                    VStack(alignment: .leading, spacing: 0) {
                        small(tr("homeNow").capitalizedFirst)
                        Text(tr(running.labelKey(friday: friday)))
                            .homeFont(30, urdu: 29, .bold, relativeTo: .title)
                    }
                    Spacer(minLength: 12)
                }
                words("\(tr("homeNext").capitalizedFirst)\(language.rtl ? "، " : ", ")\(tr(next.0.labelKey(friday: friday)))", time(day.local(next.1)), running == nil ? .leading : .trailing)
                if running == nil { Spacer(minLength: 0) }
            }
        }
        .lineLimit(1)
        .foregroundStyle(.white)
        .shadow(color: Color(hex: 0x143C6E, opacity: 0.4), radius: 5, y: 1)
        .padding(.horizontal, 20)
        .padding(.top, 16)
        .frame(maxWidth: .infinity, minHeight: 256, maxHeight: 256, alignment: .top)
        .background { SkyScene(place: place).environment(\.layoutDirection, .leftToRight) }
        .homeCard()
        .accessibilityElement(children: .combine)
    }

    private func words(_ title: String, _ clock: String, _ side: HorizontalAlignment = .leading) -> some View {
        VStack(alignment: side, spacing: 0) {
            small(title)
            Text(verbatim: clock).font(.system(size: 22, weight: .semibold)).monospacedDigit()
        }
    }

    private func small(_ text: String) -> some View {
        Text(text).homeFont(15, urdu: 17, .medium, relativeTo: .subheadline)
    }

    private var times: [(DayTime, Int)] {
        let t = day.today
        return [(.fajr, t.fajr), (.sunrise, t.sunrise), (.dhuhr, t.dhuhr), (.asr, t.asr), (.maghrib, t.maghrib), (.isha, t.isha)]
    }

    private var coming: (DayTime, Int) {
        let millis = now.epochMillis()
        return times.first { $0.1 > millis } ?? (.fajr, day.tomorrow.fajr)
    }

    private var place: SkyPlace {
        let t = day.today, millis = now.epochMillis()
        if !today || (t.fajr..<t.maghrib).contains(millis) {
            let on = { (at: Int) in Double(at - t.fajr) / Double(t.maghrib - t.fajr) }
            return SkyPlace(day: true, at: on(today ? millis : t.dhuhr), marks: [0, on(t.dhuhr), on(t.asr), 1])
        }
        let late = millis >= t.maghrib
        let from = late ? t.maghrib : day.yesterday.maghrib
        let to = late ? day.tomorrow.fajr : t.fajr
        let on = { (at: Int) in Double(at - from) / Double(to - from) }
        return SkyPlace(day: false, at: on(millis), marks: [0, on(late ? t.isha : day.yesterday.isha), 1], phase: moonPhase(day.local(from).date))
    }
}

extension String {
    /// "Now" of "now"; Urdu stays as it is.
    var capitalizedFirst: String { prefix(1).uppercased() + dropFirst() }
}
