import CoreLocation
import Foundation
import Observation

enum ExploreWindow: String, CaseIterable, Identifiable, Sendable {
    case weekend, twoWeeks
    var id: String { rawValue }
    var label: String { self == .weekend ? "Weekend" : "Next 2 weeks" }
}

@MainActor @Observable
final class ExploreModel {
    enum State: Equatable { case idle, loading, loaded, failed(String) }

    var slots: [NearbySlot] = []
    var index = 0
    var state: State = .idle
    var window: ExploreWindow = .weekend
    /// True when we wanted nearby but had no location, so the feed is the whole city.
    var fellBackToCity = false

    var current: NearbySlot? { index < slots.count ? slots[index] : nil }
    var remaining: ArraySlice<NearbySlot> { slots.dropFirst(index).prefix(3) }

    func query(prefs: Preferences, location: CLLocation?, city: String, now: Date = .now) -> NearbyQuery {
        var q = NearbyQuery()
        let (from, to): (Date, Date) = window == .weekend ? Fmt.weekendBounds(now: now) : (now, now.addingTimeInterval(14 * 86_400))
        q.from = from
        q.to = to
        q.city = city
        q.radiusKm = prefs.radiusKm
        q.includeRemote = prefs.scope == .remote || prefs.includeRemote
        q.minPay = prefs.minPay
        q.categories = prefs.categories.count == SlotCategory.allCases.count ? nil : prefs.categories
        switch prefs.scope {
        case .nearby:
            if let location {
                q.scope = .nearby
                q.lat = location.coordinate.latitude
                q.lng = location.coordinate.longitude
                fellBackToCity = false
            } else {
                q.scope = .city
                fellBackToCity = true
            }
        case .city: q.scope = .city; fellBackToCity = false
        case .remote: q.scope = .remote; fellBackToCity = false
        }
        return q
    }

    func load(app: AppModel) async {
        guard let service = app.service else { state = .idle; return }
        state = .loading
        let loc = app.preferences.scope == .nearby ? await app.location.current() : nil
        let q = query(prefs: app.preferences, location: loc, city: app.cityForExplore)
        do {
            var rows = try await service.slotsNearby(q)
            // Women-safe first: verified posters and women-only slots move up (stable within groups).
            if app.preferences.womenSafeFirst {
                rows = rows.enumerated().sorted { a, b in
                    let ra = Self.safetyRank(a.element), rb = Self.safetyRank(b.element)
                    return ra != rb ? ra < rb : a.offset < b.offset
                }.map(\.element)
            }
            slots = rows
            index = 0
            if let focus = app.focusSlotID, let i = rows.firstIndex(where: { $0.id == focus }) { index = i }
            state = .loaded
        } catch {
            state = .failed(AppError.from(error).message)
        }
    }

    static func safetyRank(_ s: NearbySlot) -> Int {
        if s.policy == .womenOnly { return 0 }
        return s.posterVerified ? 1 : 2
    }

    func advance() { if index < slots.count { index += 1 } }

    /// "This Saturday", "Tomorrow", "Sun 15 Dec".
    static func dayTitle(_ date: Date, now: Date = .now) -> String {
        let cal = Fmt.calendar
        if cal.isDate(date, inSameDayAs: now) { return "Today" }
        if let t = cal.date(byAdding: .day, value: 1, to: now), cal.isDate(date, inSameDayAs: t) { return "Tomorrow" }
        if let days = cal.dateComponents([.day], from: cal.startOfDay(for: now), to: cal.startOfDay(for: date)).day, days < 7 {
            let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX"); f.timeZone = Fmt.ist; f.dateFormat = "EEEE"
            return "This \(f.string(from: date))"
        }
        return Fmt.dayMonth(date)
    }

    /// Reasons shown under the card ("why this slot").
    static func reasons(for s: NearbySlot, prefs: Preferences) -> [String] {
        var out: [String] = []
        let cal = Fmt.calendar
        let weekday = (cal.component(.weekday, from: s.startsAt) + 5) % 7 // Mon = 0
        let hour = cal.component(.hour, from: s.startsAt)
        let period: AvailabilityGrid.Period = hour < 12 ? .morning : (hour < 17 ? .afternoon : .evening)
        if AvailabilityGrid(prefs.availability)[weekday, period] {
            out.append("\(AvailabilityGrid.dayNames[weekday]) \(period.label.lowercased()), when you're free")
        }
        if s.isRemote { out.append("Remote, do it from home") }
        else if let d = Fmt.distance(meters: s.distanceM) { out.append("\(d) from you") }
        if s.posterVerified { out.append("ID-verified poster") }
        if s.policy == .womenOnly { out.append("Women-only slot") }
        if s.seatsLeft > 0, s.seats > 1 { out.append("\(s.seatsLeft) of \(s.seats) spots left") }
        return Array(out.prefix(2))
    }
}
