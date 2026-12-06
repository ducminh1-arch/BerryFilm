import Foundation

public enum DateStamp {
    public static func format(year: Int, month: Int, day: Int) -> String {
        let yy = ((year % 100) + 100) % 100
        return String(format: "'%02d %02d %02d", yy, month, day)
    }

    public static func format(
        date: Date = Date(),
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> String {
        let components = calendar.dateComponents([.year, .month, .day], from: date)
        return format(
            year: components.year ?? 2026,
            month: components.month ?? 1,
            day: components.day ?? 1
        )
    }

    public static func fontSize(forWidth width: Int) -> Int {
        max(22, Int((Double(width) * 0.038).rounded()))
    }
}
