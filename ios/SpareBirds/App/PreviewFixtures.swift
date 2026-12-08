#if DEBUG
import Foundation

/// DEBUG-only sample data for SwiftUI previews and the simulator screenshot harness
/// (`-demo <screen>` launch argument). Release builds contain only `LiveService`.
/// The content mirrors the synthetic people and slots in `mockups/a2-unified.html` / `supabase/seed.sql`.
final class PreviewFixtures: SpareBirdsService, @unchecked Sendable {
    enum Persona { case guest, person, business }
    let persona: Persona

    init(persona: Persona) { self.persona = persona }

    static let pooja = UUID(uuidString: "00000000-0000-4000-a000-000000000001")!
    static let brew = UUID(uuidString: "00000000-0000-4000-a000-0000000000b1")!

    var currentUserID: UUID? {
        get async { switch persona { case .guest: nil; case .person: Self.pooja; case .business: Self.brew } }
    }

    // Dates relative to the coming Saturday in IST.
    static func at(_ dayOffset: Int, _ hour: Int, _ minute: Int = 0) -> Date {
        let cal = Fmt.calendar
        let (sat, _) = Fmt.weekendBounds()
        let base = cal.startOfDay(for: sat)
        let d = cal.date(byAdding: .day, value: dayOffset, to: base)!
        return cal.date(bySettingHour: hour, minute: minute, second: 0, of: d)!
    }

    static func nearby(_ title: String, _ cat: SlotCategory, _ s: Date, _ e: Date, poster: String, biz: Bool,
                       pay: Int, seats: Int = 4, taken: Int = 1, area: String?, km: Int?, remote: Bool = false) -> NearbySlot {
        NearbySlot(id: UUID(), posterId: UUID(), posterName: poster, posterIsBusiness: biz, posterVerified: true,
                   title: title, category: cat, startsAt: s, endsAt: e, isRemote: remote, areaText: area, city: "Bengaluru",
                   payPerPerson: pay, seats: seats, seatsTaken: taken, bookingMode: .instant, policy: .anyoneVerified,
                   status: .open, distanceM: km, boosted: false)
    }

    static let slots: [NearbySlot] = [
        nearby("Pamphlet distribution for a café launch", .promo, at(0, 10), at(0, 14), poster: "Brew & Bun", biz: true,
               pay: 600, area: "Forum Mall signal", km: 1800),
        nearby("Class 8 maths trial class", .tuition, at(0, 17), at(0, 19), poster: "Meera I.", biz: false,
               pay: 500, seats: 1, taken: 0, area: "Jakkasandra", km: 900),
        nearby("Test our app's checkout flow", .remote, at(0, 19), at(0, 22), poster: "Tiffinly", biz: true,
               pay: 900, seats: 6, taken: 2, area: nil, km: nil, remote: true),
        nearby("Help me run a stall at the flea market", .events, at(1, 8), at(1, 13), poster: "Pooja N.", biz: false,
               pay: 750, seats: 3, taken: 1, area: "Jyoti Nivas grounds", km: 2600),
    ]

    func sendOTP(phone: String, metadata: SignUpMetadata) async throws {}
    func verifyOTP(phone: String, code: String) async throws {}
    func signIn(provider: SignInProvider, idToken: String, accessToken: String?, nonce: String?) async throws {}
    func signOut() async throws {}
    func authEvents() -> AsyncStream<UUID?> {
        let id: UUID? = switch persona { case .guest: nil; case .person: Self.pooja; case .business: Self.brew }
        return AsyncStream { c in c.yield(id) }
    }

    func slotsNearby(_ q: NearbyQuery) async throws -> [NearbySlot] { Self.slots }

    func slotDetails(_ id: UUID) async throws -> SlotDetail {
        let s = Self.slots.first { $0.id == id } ?? Self.slots[0]
        return SlotDetail(id: s.id, posterId: s.posterId, title: s.title,
                          description: "Hand out 400 flyers for our opening weekend. T-shirt and lunch provided.",
                          category: s.category, startsAt: s.startsAt, endsAt: s.endsAt, isRemote: s.isRemote,
                          areaText: s.areaText, city: s.city, payPerPerson: s.payPerPerson, seats: s.seats,
                          seatsTaken: s.seatsTaken, bookingMode: s.bookingMode, policy: s.policy, status: s.status,
                          myApplication: nil, isMine: false,
                          poster: PosterBrief(id: s.posterId, displayName: s.posterName, isBusiness: s.posterIsBusiness,
                                              idVerified: true, avatarPath: nil),
                          addressText: nil, reportNote: nil, lat: nil, lng: nil)
    }

    func bookSlot(_ id: UUID, note: String?) async throws -> ApplicationRow {
        ApplicationRow(id: UUID(), slotId: id, applicantId: Self.pooja, status: .confirmed, seatNo: 2, waitlistPos: nil,
                       paymentStatus: .unpaid, completedAt: nil, createdAt: .now)
    }
    func withdraw(applicationID: UUID) async throws -> ApplicationRow { throw AppError.server(.cannotWithdraw) }
    func createSlot(_ draft: NewSlotDraft, publish: Bool) async throws -> UUID { UUID() }
    func cancelSlot(_ id: UUID) async throws {}
    func confirmApplicant(_ applicationID: UUID) async throws {}
    func declineApplicant(_ applicationID: UUID) async throws {}
    func markAttendance(_ applicationID: UUID, attended: Bool, payment: PaymentStatus) async throws {}
    func leaveReview(slotID: UUID, subjectID: UUID, rating: Int, body: String?) async throws {}

    func mySlotCounts() async throws -> SlotCounts {
        persona == .business
            ? SlotCounts(appliedUpcoming: 0, postedUpcoming: 2, newApplicants: 4, isBusiness: true)
            : SlotCounts(appliedUpcoming: 3, postedUpcoming: 2, newApplicants: 5, isBusiness: false)
    }

    static func brief(_ title: String, _ cat: SlotCategory, _ s: Date, _ e: Date, poster: String, pay: Int, remote: Bool = false,
                      status: SlotStatus = .open) -> SlotBrief {
        SlotBrief(id: UUID(), title: title, category: cat, startsAt: s, endsAt: e, isRemote: remote, areaText: nil, city: nil,
                  payPerPerson: pay, seats: 4, status: status, bookingMode: .instant, policy: .anyoneVerified,
                  poster: PosterBrief(id: nil, displayName: poster, isBusiness: true, idVerified: true, avatarPath: nil))
    }

    func myApplications() async throws -> [MyApplication] {
        [
            MyApplication(id: UUID(), status: .confirmed, seatNo: 2, paymentStatus: .unpaid,
                          slot: Self.brief("Pamphlet distribution", .promo, Self.at(0, 10), Self.at(0, 14), poster: "Brew & Bun", pay: 600)),
            MyApplication(id: UUID(), status: .applied, seatNo: nil, paymentStatus: .unpaid,
                          slot: Self.brief("Test app checkout", .remote, Self.at(0, 19), Self.at(0, 22), poster: "Tiffinly", pay: 900, remote: true)),
            MyApplication(id: UUID(), status: .confirmed, seatNo: 1, paymentStatus: .unpaid,
                          slot: Self.brief("Class 8 maths trial", .tuition, Self.at(4, 17), Self.at(4, 19), poster: "Meera I.", pay: 500)),
            MyApplication(id: UUID(), status: .declined, seatNo: nil, paymentStatus: .unpaid,
                          slot: Self.brief("Wedding guest desk", .events, Self.at(5, 16), Self.at(5, 22), poster: "Shubh Events", pay: 1200, status: .full)),
        ]
    }

    static let postedSlot = PostedSlot(
        id: UUID(), title: "Help me run a stall at the flea market", category: .events, startsAt: at(1, 8), endsAt: at(1, 13),
        isRemote: false, areaText: "Jyoti Nivas grounds", payPerPerson: 750, seats: 3, status: .open,
        applications: [.init(status: .confirmed, paymentStatus: .unpaid), .init(status: .applied, paymentStatus: .unpaid),
                       .init(status: .applied, paymentStatus: .unpaid), .init(status: .applied, paymentStatus: .unpaid)])

    func myPostedSlots() async throws -> [PostedSlot] {
        [Self.postedSlot,
         PostedSlot(id: UUID(), title: "Café opening: pamphlets", category: .promo, startsAt: Self.at(-7, 10), endsAt: Self.at(-7, 14),
                    isRemote: false, areaText: "Forum Mall", payPerPerson: 600, seats: 4, status: .open,
                    applications: [.init(status: .completed, paymentStatus: .paidUPI), .init(status: .confirmed, paymentStatus: .unpaid)])]
    }

    static func person(_ name: String, verified: Bool = true, area: String? = nil) -> ProfileBrief {
        ProfileBrief(id: UUID(), displayName: name, isBusiness: false, idVerified: verified, homeArea: area, avatarPath: nil)
    }
    static let applicantPeople = [person("Vikram S.", area: "Also posts slots"), person("Priya R.", area: "Student · weekends free"),
                                  person("Neha J.", area: "Homemaker · Sat & Sun"), person("Tenzin D.", area: "New on SpareBirds")]
    static let applicantStats: [Double?] = [93, 100, 78, nil]

    func applicants(slotID: UUID) async throws -> [Applicant] {
        Self.applicantPeople.enumerated().map { i, p in
            Applicant(id: UUID(), status: i == 0 ? .confirmed : .applied, seatNo: i == 0 ? 1 : nil, waitlistPos: nil,
                      paymentStatus: .unpaid, createdAt: .now, applicant: p)
        }
    }
    func applicationChanges(slotID: UUID) -> AsyncStream<Void> { AsyncStream { _ in } }
    func unreadNotificationCount() async throws -> Int { 2 }

    func myProfile() async throws -> Profile {
        let cal = Fmt.calendar
        let since = cal.date(from: DateComponents(year: 2026, month: 7, day: 4))
        return persona == .business
            ? Profile(id: Self.brew, displayName: "Brew & Bun Café", isBusiness: true, businessName: "Brew & Bun Café", bio: nil,
                      avatarPath: nil, homeArea: "Koramangala", city: "Bengaluru", skills: [], languages: [], idVerified: true, createdAt: since)
            : Profile(id: Self.pooja, displayName: "Pooja N.", isBusiness: false, businessName: nil, bio: nil, avatarPath: nil,
                      homeArea: "Koramangala", city: "Bengaluru", skills: ["Events"], languages: ["English", "Kannada"], idVerified: true, createdAt: since)
    }
    func updateProfile(_ p: Profile) async throws {}

    func profileStats(_ userID: UUID) async throws -> ProfileStats {
        if userID == Self.brew { return ProfileStats(slotsDone: 0, noShows: 0, lateCancels: 0, showUpRate: nil, ratingAvg: 4.8, ratingCount: 41, slotsPosted: 23) }
        if userID == Self.pooja { return ProfileStats(slotsDone: 42, noShows: 1, lateCancels: 0, showUpRate: 98, ratingAvg: 4.8, ratingCount: 30, slotsPosted: 5) }
        if let i = Self.applicantPeople.firstIndex(where: { $0.id == userID }) {
            let r = Self.applicantStats[i]
            return ProfileStats(slotsDone: r == nil ? 0 : [15, 8, 9][i], noShows: 0, lateCancels: 0, showUpRate: r,
                                ratingAvg: r == nil ? nil : [4.6, 4.9, 4.5][i], ratingCount: 3, slotsPosted: 0)
        }
        return ProfileStats(slotsDone: 31, noShows: 0, lateCancels: 0, showUpRate: 100, ratingAvg: 4.9, ratingCount: 12, slotsPosted: 0)
    }

    func myEarnings(from: Date, to: Date) async throws -> Earnings {
        let days = to.timeIntervalSince(from) / 86_400
        if persona == .business { return Earnings(earned: 0, earnedSlots: 0, awaiting: 0, paidOut: 14_400, expected: 0) }
        if days > 10 { return Earnings(earned: 8_450, earnedSlots: 11, awaiting: 900, paidOut: 2_250, expected: 1_100) }
        let n = Int(from.timeIntervalSince1970 / 604_800) % 4
        return Earnings(earned: [1_700, 2_300, 1_350, 2_000][n], earnedSlots: 3, awaiting: 0, paidOut: 0, expected: 0)
    }

    func history(limit: Int) async throws -> [HistoryItem] {
        let seq: [(SlotCategory, Int, ApplicationStatus)] = [
            (.events, -1, .completed), (.promo, -2, .completed), (.remote, -4, .completed), (.events, -9, .completed),
            (.tuition, -11, .completed), (.events, -15, .noShow), (.promo, -16, .completed), (.events, -17, .completed),
            (.remote, -19, .completed), (.promo, -23, .completed),
        ]
        return seq.map { c, d, st in
            HistoryItem(id: UUID(), status: st, slot: Self.brief("Past slot", c, Self.at(d, 10), Self.at(d, 14), poster: "", pay: 600, status: .completed))
        }
    }

    func savedWorkers() async throws -> [SavedWorker] {
        ["Rohan K.", "Ayesha M.", "Pooja N.", "Vikram S.", "Priya R.", "Neha J.", "Arjun P.", "Kavya L.", "Sameer T."]
            .map { SavedWorker(worker: Self.person($0)) }
    }
    func saveWorker(_ id: UUID) async throws {}

    func preferences() async throws -> Preferences {
        var p = Preferences.default
        p.availability = "001000001000001111110"
        p.womenSafeFirst = true
        return p
    }
    func savePreferences(_ p: Preferences) async throws {}
    func markOnboarded() async throws {}

    func communityPosts(kind: PostKind?) async throws -> [CommunityPost] {
        let rohan = Self.person("Rohan K.")
        let shubh = ProfileBrief(id: UUID(), displayName: "Shubh Events", isBusiness: true, idVerified: true, homeArea: "HSR Layout", avatarPath: nil)
        let ayesha = Self.person("Ayesha M.", area: "Weekends · posts tuition too")
        let all = [
            CommunityPost(id: UUID(), authorId: rohan.id, kind: .story, title: "I paid my semester fee with 14 weekends of event gigs",
                          body: "Turn up 15 minutes early, every time. Posters notice.", createdAt: .now, author: rohan, linkedSlot: nil,
                          likes: [.init(count: 212)], replies: [.init(count: 38)]),
            CommunityPost(id: UUID(), authorId: shubh.id, kind: .shoutout, title: "6 people saved our Saturday reception", body: nil,
                          createdAt: .now, author: shubh,
                          linkedSlot: .init(id: UUID(), title: "Hiring again", category: .events, startsAt: Self.at(0, 16), endsAt: Self.at(0, 22),
                                            payPerPerson: 1_200, seats: 2, status: .open, applications: nil),
                          likes: [.init(count: 87)], replies: [.init(count: 12)]),
            CommunityPost(id: UUID(), authorId: ayesha.id, kind: .question, title: "What's a fair rate for a Class 10 science tuition slot?",
                          body: nil, createdAt: .now, author: ayesha, linkedSlot: nil, likes: [.init(count: 14)], replies: [.init(count: 9)]),
        ]
        return kind.map { k in all.filter { $0.kind == k } } ?? all
    }
    func myLikedPostIDs() async throws -> Set<UUID> { [] }
    func setLike(postID: UUID, liked: Bool) async throws {}
    func replies(postID: UUID) async throws -> [PostReply] { [] }
    func reply(postID: UUID, body: String) async throws {}
    func createPost(kind: PostKind, title: String, body: String?, linkedSlotID: UUID?) async throws {}
}

/// `-demo <screen>` puts the app straight onto one screen for simulator screenshots.
@MainActor
enum DemoLaunch {
    static var screen: String? { UserDefaults.standard.string(forKey: "demo") }

    struct Result { let model: AppModel }

    static func fromArguments() -> Result? {
        guard let screen else { return nil }
        let defaults = UserDefaults(suiteName: "sparebirds.demo")!
        defaults.removePersistentDomain(forName: "sparebirds.demo")
        if screen == "notconfigured" {
            return Result(model: AppModel(service: nil, config: nil, defaults: defaults))
        }
        let persona: PreviewFixtures.Persona = switch screen {
        case "signin", "signin-business", "preferences", "explore", "gate": .guest
        case "profile-business", "myslots-business": .business
        default: .person
        }
        let config = AppConfig(supabaseURL: URL(string: "https://demo.invalid")!, supabaseAnonKey: "demo", googleClientID: nil, googleServerClientID: nil)
        let model = AppModel(service: PreviewFixtures(persona: persona), config: config, defaults: defaults)
        var p = Preferences.default
        p.availability = "001000001000001111110"
        p.womenSafeFirst = true
        model.preferences = p
        switch screen {
        case "signin", "signin-business": model.phase = .welcome
        case "preferences": model.phase = .preferences
        default: model.phase = .main
        }
        switch screen {
        case "myslots", "myslots-business", "posted": model.tab = .mySlots
        case "community": model.tab = .community
        case "profile", "profile-business": model.tab = .profile
        case "gate": model.gate = GateRequest(action: .book(SlotContext(PreviewFixtures.slots[0])))
        case "post": model.showPostComposer = true
        default: break
        }
        return Result(model: model)
    }
}
#endif
