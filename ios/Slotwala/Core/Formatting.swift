import Foundation

/// Times are stored in UTC and always shown in IST. Money is whole rupees formatted for en-IN.
enum Fmt {
    static let ist = TimeZone(identifier: "Asia/Kolkata")!
    static let locale = Locale(identifier: "en_IN")

    static var calendar: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = ist
        c.locale = locale
        c.firstWeekday = 2 // Monday
        return c
    }

    // MARK: Money

    private static let rupeeFormatter: NumberFormatter = {
        let f = NumberFormatter()
        f.locale = locale
        f.numberStyle = .decimal
        f.usesGroupingSeparator = true
        f.maximumFractionDigits = 0
        return f
    }()

    /// `1200` → `₹1,200`, `100000` → `₹1,00,000`.
    static func rupees(_ amount: Int) -> String {
        "₹" + (rupeeFormatter.string(from: NSNumber(value: amount)) ?? "\(amount)")
    }

    // MARK: Time-slot boards

    /// `10 AM`, `10:30 AM`; `withMeridiem: false` gives `10`, `10:30`.
    static func hour(_ date: Date, withMeridiem: Bool = true) -> String {
        let c = calendar.dateComponents([.hour, .minute], from: date)
        let h24 = c.hour ?? 0, m = c.minute ?? 0
        let h12 = h24 % 12 == 0 ? 12 : h24 % 12
        let base = m == 0 ? "\(h12)" : String(format: "%d:%02d", h12, m)
        return withMeridiem ? "\(base) \(h24 < 12 ? "AM" : "PM")" : base
    }

    static func isAM(_ date: Date) -> Bool { (calendar.component(.hour, from: date)) < 12 }

    /// `SAT`
    static func weekdayShort(_ date: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = ist
        f.dateFormat = "EEE"
        return f.string(from: date).uppercased()
    }

    /// A time range as painted on a board.
    /// - Full: `10 AM–2 PM`, `4–10 PM` (shared meridiem shown once).
    /// - Compact: `10–2`, `7–9 PM` (drops the meridiem when it changes, like the mockup's small boards).
    static func range(_ start: Date, _ end: Date, compact: Bool = false) -> String {
        let sameHalf = isAM(start) == isAM(end)
        if sameHalf {
            return "\(hour(start, withMeridiem: false))–\(hour(end))"
        }
        if compact {
            return "\(hour(start, withMeridiem: false))–\(hour(end, withMeridiem: false))"
        }
        return "\(hour(start))–\(hour(end))"
    }

    /// `SAT 10 AM–2 PM` or compact `SAT 10–2`.
    static func board(_ start: Date, _ end: Date, compact: Bool = false, includeDay: Bool = true) -> String {
        let r = range(start, end, compact: compact)
        return includeDay ? "\(weekdayShort(start)) \(r)" : r
    }

    /// `Sat 14`
    static func dayDate(_ date: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = ist
        f.dateFormat = "EEE d"
        return f.string(from: date)
    }

    /// `Sun 15 Dec`
    static func dayMonth(_ date: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = ist
        f.dateFormat = "EEE d MMM"
        return f.string(from: date)
    }

    /// `November`, `Jul 2026`
    static func month(_ date: Date, withYear: Bool = false) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = ist
        f.dateFormat = withYear ? "MMM yyyy" : "MMMM"
        return f.string(from: date)
    }

    /// A spoken range for VoiceOver: "Saturday 10 AM to 2 PM".
    static func spokenRange(_ start: Date, _ end: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = ist
        f.dateFormat = "EEEE d MMMM"
        return "\(f.string(from: start)), \(hour(start)) to \(hour(end))"
    }

    // MARK: Distance

    static func distance(meters: Int?) -> String? {
        guard let m = meters else { return nil }
        if m < 1000 { return "\(max(m / 50 * 50, 50)) m" }
        let km = Double(m) / 1000
        return km < 10 ? String(format: "%.1f km", km) : "\(Int(km.rounded())) km"
    }

    // MARK: Grouping

    /// Section headers used by My slots: "This weekend", "Next week", "Later", "Earlier".
    static func section(for date: Date, now: Date = .now) -> String {
        let cal = calendar
        if date < now { return "Earlier" }
        let thisWeek = cal.dateInterval(of: .weekOfYear, for: now)!
        if thisWeek.contains(date) {
            let wd = cal.component(.weekday, from: date) // 1 = Sun, 7 = Sat
            return (wd == 7 || wd == 1) ? "This weekend" : "This week"
        }
        if let next = cal.date(byAdding: .weekOfYear, value: 1, to: thisWeek.start),
           let nextWeek = cal.dateInterval(of: .weekOfYear, for: next), nextWeek.contains(date) {
            return "Next week"
        }
        return "Later"
    }

    /// Start of the current IST month, and of the next.
    static func monthBounds(containing date: Date = .now) -> (Date, Date) {
        let cal = calendar
        let start = cal.dateInterval(of: .month, for: date)!.start
        return (start, cal.date(byAdding: .month, value: 1, to: start)!)
    }

    /// The coming weekend (Saturday 00:00 IST to Monday 00:00 IST), or the current one if it's the weekend.
    static func weekendBounds(now: Date = .now) -> (Date, Date) {
        let cal = calendar
        let week = cal.dateInterval(of: .weekOfYear, for: now)!   // Monday-based
        let sat = cal.date(byAdding: .day, value: 5, to: week.start)!
        return (max(sat, now), week.end)
    }

    static func initials(_ name: String) -> String {
        let parts = name.split(whereSeparator: { $0 == " " || $0 == "&" }).filter { !$0.isEmpty }
        let letters = parts.prefix(2).compactMap { $0.first.map(String.init) }
        return letters.joined().uppercased()
    }
}
