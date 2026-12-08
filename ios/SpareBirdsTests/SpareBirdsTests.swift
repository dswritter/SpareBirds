import Foundation
import PostgREST
import Testing
@testable import SpareBirds

private func utc(_ s: String) -> Date { ISO8601DateFormatter().date(from: s)! }
private let decoder = PostgrestClient.Configuration.jsonDecoder

@Suite struct FormattingTests {
    @Test func rupeesUseIndianGrouping() {
        #expect(Fmt.rupees(1200) == "₹1,200")
        #expect(Fmt.rupees(600) == "₹600")
        #expect(Fmt.rupees(100_000) == "₹1,00,000")
        #expect(Fmt.rupees(0) == "₹0")
    }

    @Test func boardsReadInIST() {
        // 04:30Z = 10:00 IST, 08:30Z = 14:00 IST on Saturday 5 Dec 2026.
        let s = utc("2026-12-05T04:30:00Z"), e = utc("2026-12-05T08:30:00Z")
        #expect(Fmt.board(s, e) == "SAT 10 AM–2 PM")
        #expect(Fmt.board(s, e, compact: true) == "SAT 10–2")
        #expect(Fmt.range(s, e) == "10 AM–2 PM")
    }

    @Test func sameMeridiemShownOnce() {
        let s = utc("2026-12-01T13:30:00Z"), e = utc("2026-12-01T15:30:00Z") // Tue 7–9 PM IST
        #expect(Fmt.board(s, e) == "TUE 7–9 PM")
        #expect(Fmt.board(s, e, compact: true) == "TUE 7–9 PM")
    }

    @Test func halfHoursKeepMinutes() {
        let s = utc("2026-12-06T05:00:00Z"), e = utc("2026-12-06T07:00:00Z") // 10:30 AM – 12:30 PM IST
        #expect(Fmt.range(s, e) == "10:30 AM–12:30 PM")
    }

    @Test func istDayBoundary() {
        // 20:00Z Friday is 01:30 Saturday in IST.
        #expect(Fmt.weekdayShort(utc("2026-12-04T20:00:00Z")) == "SAT")
    }

    @Test func distances() {
        #expect(Fmt.distance(meters: 1800) == "1.8 km")
        #expect(Fmt.distance(meters: 920) == "900 m")
        #expect(Fmt.distance(meters: nil) == nil)
    }

    @Test func initials() {
        #expect(Fmt.initials("Brew & Bun Café") == "BB")
        #expect(Fmt.initials("Pooja N.") == "PN")
    }
}

@Suite struct AvailabilityTests {
    @Test func weekendExample() {
        let g = AvailabilityGrid("000000000000000111111")
        #expect(g[5, .morning] && g[5, .evening] && g[6, .afternoon])
        #expect(!g[4, .evening])
        #expect(g.summary == "weekends")
    }

    @Test func roundTripsAndToggles() {
        var g = AvailabilityGrid(String(repeating: "0", count: 21))
        g.toggle(day: 0, period: .evening)   // Mon evening → index 2
        g.toggle(day: 6, period: .morning)   // Sun morning → index 18
        #expect(g.string == "001000000000000000100")
        #expect(g.string.count == 21)
        #expect(AvailabilityGrid(g.string) == g)
    }

    @Test func shortOrBadInputIsPadded() {
        #expect(AvailabilityGrid("11").string == "110000000000000000000")
    }
}

@Suite struct ErrorMappingTests {
    @Test func everyContractCodeHasCopy() throws {
        let contract = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("docs/contract.md")
        let text = try String(contentsOf: contract, encoding: .utf8)
        let section = try #require(text.components(separatedBy: "### Error codes").last)
        let line = try #require(section.split(separator: "\n").first { $0.contains("`AUTH_REQUIRED`") })
        let codes = Set(line.split(separator: ",").map { $0.trimmingCharacters(in: CharacterSet(charactersIn: " `")) })
        #expect(codes == Set(ServerCode.allCases.map(\.rawValue)))
        for c in ServerCode.allCases { #expect(!c.copy.isEmpty && !c.copy.contains("_")) }
    }

    @Test func rpcCodeMapsToCopy() {
        let e = AppError.from(PostgrestError(code: "P0001", message: "SLOT_FULL"))
        #expect(e == .server(.slotFull))
        #expect(e.message == "All seats are taken. Try another slot.")
    }

    @Test func authRequiredAndRLSDenialOpenTheGate() {
        #expect(AppError.from(PostgrestError(code: "P0001", message: "AUTH_REQUIRED")).isAuthRequired)
        #expect(AppError.from(PostgrestError(code: "42501", message: "permission denied for table applications")).isAuthRequired)
    }

    @Test func unknownServerMessageIsNeverShown() {
        let e = AppError.from(PostgrestError(code: "23514", message: "new row violates check constraint"))
        #expect(e == .unknown)
        #expect(!e.message.contains("constraint"))
    }
}

@Suite struct DecodingTests {
    @Test func nearbyRow() throws {
        let json = """
        [{"id":"7d9e0f7e-3c8b-4a51-9f1b-9a3b2c1d0e01","poster_id":"00000000-0000-4000-a000-0000000000b1",
          "poster_name":"Brew & Bun Café","poster_is_business":true,"poster_verified":true,
          "title":"Pamphlet distribution","category":"promo","starts_at":"2026-12-05T04:30:00+00:00",
          "ends_at":"2026-12-05T08:30:00+00:00","is_remote":false,"area_text":"Forum Mall signal","city":"Bengaluru",
          "pay_per_person":600,"seats":4,"seats_taken":1,"booking_mode":"instant","policy":"anyone_verified",
          "status":"open","distance_m":1800,"boosted":false}]
        """
        let rows = try decoder.decode([NearbySlot].self, from: Data(json.utf8))
        #expect(rows.count == 1)
        #expect(rows[0].category == .promo && rows[0].seatsLeft == 3 && rows[0].distanceM == 1800)
        #expect(Fmt.board(rows[0].startsAt, rows[0].endsAt) == "SAT 10 AM–2 PM")
    }

    @Test func slotDetailsForGuestHidesAddress() throws {
        let json = """
        {"id":"7d9e0f7e-3c8b-4a51-9f1b-9a3b2c1d0e01","poster_id":"00000000-0000-4000-a000-0000000000b1",
         "title":"Pamphlet distribution","description":null,"category":"promo",
         "starts_at":"2026-12-05T04:30:00.123+00:00","ends_at":"2026-12-05T08:30:00+00:00","is_remote":false,
         "area_text":"Forum Mall","city":"Bengaluru","pay_per_person":600,"seats":4,"seats_taken":1,
         "booking_mode":"instant","policy":"women_only","status":"full","my_application":null,"is_mine":false,
         "poster":{"id":"00000000-0000-4000-a000-0000000000b1","display_name":"Brew & Bun Café","is_business":true,"id_verified":true,"avatar_path":null}}
        """
        let d = try decoder.decode(SlotDetail.self, from: Data(json.utf8))
        #expect(d.addressText == nil && d.lat == nil && d.myApplication == nil)
        #expect(d.policy == .womenOnly && d.status == .full && d.poster?.isBusiness == true)
    }

    @Test func slotDetailsWithMyApplication() throws {
        let json = """
        {"id":"7d9e0f7e-3c8b-4a51-9f1b-9a3b2c1d0e01","poster_id":"00000000-0000-4000-a000-0000000000b1","title":"x x x x",
         "description":"d","category":"events","starts_at":"2026-12-05T04:30:00Z","ends_at":"2026-12-05T08:30:00Z",
         "is_remote":false,"area_text":null,"city":null,"pay_per_person":750,"seats":3,"seats_taken":2,
         "booking_mode":"approve","policy":"anyone_verified","status":"open","is_mine":false,"poster":null,
         "address_text":"12 Main Rd","report_note":"Gate 2","lat":12.93,"lng":77.62,
         "my_application":{"id":"11111111-1111-4111-8111-111111111111","slot_id":"7d9e0f7e-3c8b-4a51-9f1b-9a3b2c1d0e01",
           "applicant_id":"00000000-0000-4000-a000-000000000001","status":"late_cancel","seat_no":null,"waitlist_pos":null,
           "payment_status":"unpaid","completed_at":null,"created_at":"2026-11-28T10:00:00.5+00:00","updated_at":"2026-11-28T10:00:00+00:00"}}
        """
        let d = try decoder.decode(SlotDetail.self, from: Data(json.utf8))
        #expect(d.myApplication?.status == .lateCancel)
        #expect(d.addressText == "12 Main Rd" && d.lat == 12.93)
    }

    @Test func statsEarningsAndCounts() throws {
        let stats = try decoder.decode([ProfileStats].self, from: Data("""
            [{"slots_done":42,"no_shows":1,"late_cancels":0,"show_up_rate":98,"rating_avg":4.8,"rating_count":30,"slots_posted":5}]
            """.utf8))
        #expect(stats[0].showUpRate == 98 && stats[0].ratingAvg == 4.8)
        let empty = try decoder.decode([ProfileStats].self, from: Data("""
            [{"slots_done":0,"no_shows":0,"late_cancels":0,"show_up_rate":null,"rating_avg":null,"rating_count":0,"slots_posted":0}]
            """.utf8))
        #expect(empty[0].showUpRate == nil)
        let earn = try decoder.decode([Earnings].self, from: Data("""
            [{"earned":8450,"earned_slots":11,"awaiting":900,"paid_out":2250,"expected":0}]
            """.utf8))
        #expect(earn[0].paidOut == 2250)
        let counts = try decoder.decode([SlotCounts].self, from: Data("""
            [{"applied_upcoming":3,"posted_upcoming":2,"new_applicants":5,"is_business":false}]
            """.utf8))
        #expect(counts[0].showsToggle)
    }

    @Test func communityPostWithEmbeds() throws {
        let json = """
        [{"id":"22222222-2222-4222-8222-222222222222","author_id":"00000000-0000-4000-a000-0000000000b2","kind":"shoutout",
          "title":"6 people saved our Saturday","body":null,"created_at":"2026-11-27T10:00:00+00:00",
          "author":{"id":"00000000-0000-4000-a000-0000000000b2","display_name":"Shubh Events","is_business":true,"id_verified":true,"home_area":"HSR Layout","avatar_path":null},
          "linked_slot":{"id":"7d9e0f7e-3c8b-4a51-9f1b-9a3b2c1d0e01","title":"Hiring again","category":"events",
            "starts_at":"2026-12-05T10:30:00+00:00","ends_at":"2026-12-05T16:30:00+00:00","pay_per_person":1200,"seats":6,"status":"open"},
          "likes":[{"count":87}],"replies":[{"count":12}]}]
        """
        let posts = try decoder.decode([CommunityPost].self, from: Data(json.utf8))
        #expect(posts[0].kind == .shoutout && posts[0].likeCount == 87 && posts[0].replyCount == 12)
        #expect(posts[0].linkedSlot?.payPerPerson == 1200)
    }

    @Test func preferencesEncodeAsContractColumns() throws {
        let data = try JSONEncoder().encode(Preferences.default)
        let obj = try #require(JSONSerialization.jsonObject(with: data) as? [String: Any])
        #expect(Set(obj.keys) == ["scope", "radius_km", "categories", "availability", "min_pay", "women_safe_first",
                                  "include_remote", "city"])
        #expect(obj["availability"] as? String == "000000000000000111111")
        #expect(obj["city"] is NSNull)
    }

    @Test func preferencesDecodeWithoutNewColumns() throws {
        let json = #"{"scope":"city","radius_km":5,"categories":["events"],"availability":"0","min_pay":0,"women_safe_first":false}"#
        let p = try JSONDecoder().decode(Preferences.self, from: Data(json.utf8))
        #expect(p.includeRemote && p.city == nil && p.onboardedAt == nil)
    }
}

@Suite struct ProductRuleTests {
    @Test func toggleOnlyWhenBothAndNeverForBusiness() {
        #expect(!SlotCounts(appliedUpcoming: 3, postedUpcoming: 0, newApplicants: 0, isBusiness: false).showsToggle)
        #expect(!SlotCounts(appliedUpcoming: 0, postedUpcoming: 2, newApplicants: 0, isBusiness: false).showsToggle)
        #expect(SlotCounts(appliedUpcoming: 1, postedUpcoming: 1, newApplicants: 0, isBusiness: false).showsToggle)
        #expect(!SlotCounts(appliedUpcoming: 1, postedUpcoming: 1, newApplicants: 0, isBusiness: true).showsToggle)
    }

    @MainActor @Test func nearbyWithoutLocationFallsBackToCity() {
        let m = ExploreModel()
        let q = m.query(prefs: .default, location: nil, city: "Bengaluru")
        #expect(q.scope == .city && q.city == "Bengaluru" && q.lat == nil)
        #expect(m.fellBackToCity)
        var remote = Preferences.default; remote.scope = .remote
        #expect(m.query(prefs: remote, location: nil, city: "Bengaluru").scope == .remote)
    }

    @MainActor @Test func includeRemoteFollowsPrefsExceptRemoteScope() {
        let m = ExploreModel()
        var p = Preferences.default; p.includeRemote = false
        #expect(!m.query(prefs: p, location: nil, city: "Pune").includeRemote)
        p.scope = .remote
        #expect(m.query(prefs: p, location: nil, city: "Pune").includeRemote)
    }

    @MainActor @Test func weekendWindowIsSaturdayToMondayIST() {
        let m = ExploreModel()
        let wed = utc("2026-12-02T06:00:00Z")
        let q = m.query(prefs: .default, location: nil, city: "Bengaluru", now: wed)
        #expect(Fmt.weekdayShort(q.from) == "SAT" && Fmt.hour(q.from) == "12 AM")
        #expect(Fmt.weekdayShort(q.to) == "MON" && q.to.timeIntervalSince(q.from) == 2 * 86_400)
    }

    @MainActor @Test func guestActionOpensGateAndKeepsSlot() {
        let defaults = UserDefaults(suiteName: "tests.\(UUID())")!
        let app = AppModel(service: nil, config: nil, defaults: defaults)
        let slot = SlotContext(id: UUID(), title: "Pamphlets", category: .promo, startsAt: .now, endsAt: .now, posterName: "B", pay: 600)
        #expect(!app.requireSignIn(for: .book(slot)))
        #expect(app.gate?.action == .book(slot))
        #expect(app.gate?.action.slot == slot)
    }

    @MainActor @Test func authRequiredErrorReopensGate() {
        let app = AppModel(service: nil, config: nil, defaults: UserDefaults(suiteName: "tests.\(UUID())")!)
        app.handle(AppError.server(.authRequired), retry: .post)
        #expect(app.gate?.action == .post)
        app.gate = nil
        app.handle(AppError.server(.slotFull), retry: .post)
        #expect(app.gate == nil && app.toast?.isError == true)
    }
}

@Suite struct ConfigTests {
    @Test func missingOrPlaceholderConfigIsNotConfigured() {
        #expect(AppConfig.load(from: [:]) == nil)
        #expect(AppConfig.load(from: ["SUPABASE_URL": "", "SUPABASE_ANON_KEY": ""]) == nil)
        #expect(AppConfig.load(from: ["SUPABASE_URL": "$(SUPABASE_URL)", "SUPABASE_ANON_KEY": "k"]) == nil)
        #expect(AppConfig.load(from: ["SUPABASE_URL": "https://your-project-ref.supabase.co", "SUPABASE_ANON_KEY": "your-anon"]) == nil)
    }

    @Test func validConfigLoads() throws {
        let c = try #require(AppConfig.load(from: ["SUPABASE_URL": "https://abc.supabase.co", "SUPABASE_ANON_KEY": "sb_publishable_x",
                                                    "GOOGLE_IOS_CLIENT_ID": ""]))
        #expect(c.supabaseURL.host == "abc.supabase.co" && c.googleClientID == nil)
    }
}
