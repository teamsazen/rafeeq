import RafeeqCore
import SwiftUI

/// The month's days in weeks, Monday first.
struct CalendarDayGrid: View {
    /// 1 is Monday.
    let firstWeekday: Int
    let days: Int
    let gregorian: (Int) -> LocalDate?
    let isSpecial: (Int) -> Bool
    let isToday: (Int) -> Bool
    let isSelected: (Int) -> Bool
    let select: (Int) -> Void

    var body: some View {
        let offset = firstWeekday - 1
        let rows = (offset + days + 6) / 7
        VStack(spacing: 3) {
            ForEach(0..<rows, id: \.self) { r in
                HStack(spacing: 3) {
                    ForEach(0..<7, id: \.self) { c in
                        let day = r * 7 + c - offset + 1
                        Group {
                            if (1...days).contains(day) {
                                CalendarDayCell(day: day, date: gregorian(day), special: isSpecial(day), today: isToday(day), selected: isSelected(day)) { select(day) }
                            } else {
                                Color.clear
                            }
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
            }
        }
    }
}
