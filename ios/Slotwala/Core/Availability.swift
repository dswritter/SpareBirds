import Foundation

/// The weekly availability grid stored as `preferences.availability`: 21 characters of `0`/`1`,
/// Monday→Sunday × (morning, afternoon, evening). Index = day × 3 + period.
struct AvailabilityGrid: Hashable, Sendable {
    enum Period: Int, CaseIterable, Sendable {
        case morning, afternoon, evening
        var label: String { ["Morning", "Afternoon", "Evening"][rawValue] }
    }
    static let dayInitials = ["M", "T", "W", "T", "F", "S", "S"]
    static let dayNames = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]

    private(set) var cells: [Bool]

    init(_ string: String = Preferences.default.availability) {
        let chars = Array(string)
        cells = (0..<21).map { $0 < chars.count && chars[$0] == "1" }
    }

    var string: String { String(cells.map { $0 ? "1" : "0" }) }

    subscript(day: Int, period: Period) -> Bool {
        get { cells[day * 3 + period.rawValue] }
        set { cells[day * 3 + period.rawValue] = newValue }
    }

    mutating func toggle(day: Int, period: Period) { self[day, period].toggle() }

    /// A short summary for the settings row: "weekends", "weekday evenings", "12 slots a week".
    var summary: String {
        let weekend = (5...6).allSatisfy { d in Period.allCases.allSatisfy { self[d, $0] } }
        let weekdaysOff = (0...4).allSatisfy { d in Period.allCases.allSatisfy { !self[d, $0] } }
        if weekend && weekdaysOff { return "weekends" }
        let count = cells.filter { $0 }.count
        if count == 0 { return "not set" }
        if count == 21 { return "any time" }
        return "\(count) times a week"
    }
}
