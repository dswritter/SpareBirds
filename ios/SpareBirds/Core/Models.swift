import Foundation

// DTOs mirroring docs/contract.md (snake_case JSON). Hand-written per the contract; keep in sync with
// supabase/migrations/*.sql.

enum ExploreScope: String, Codable, Sendable, CaseIterable, Identifiable {
    case nearby, city, remote
    var id: String { rawValue }
    var label: String {
        switch self {
        case .nearby: "Nearby"
        case .city: "Whole city"
        case .remote: "Remote only"
        }
    }
}

enum SlotStatus: String, Codable, Sendable {
    case draft, open, full, locked, completed, cancelled
}

enum BookingMode: String, Codable, Sendable { case instant, approve }

enum BookingPolicy: String, Codable, Sendable, CaseIterable, Identifiable {
    case anyoneVerified = "anyone_verified"
    case womenOnly = "women_only"
    case savedOnly = "saved_only"
    var id: String { rawValue }
    var shortLabel: String {
        switch self {
        case .anyoneVerified: "Anyone"
        case .womenOnly: "Women only"
        case .savedOnly: "Saved"
        }
    }
    var label: String {
        switch self {
        case .anyoneVerified: "Anyone verified"
        case .womenOnly: "Women only"
        case .savedOnly: "Saved workers only"
        }
    }
}

enum ApplicationStatus: String, Codable, Sendable {
    case applied, confirmed, waitlisted, declined, withdrawn
    case lateCancel = "late_cancel"
    case completed
    case noShow = "no_show"

    var isActive: Bool { self == .applied || self == .confirmed || self == .waitlisted }
}

enum PaymentStatus: String, Codable, Sendable, CaseIterable {
    case unpaid
    case paidUPI = "paid_upi"
    case paidCash = "paid_cash"
}

enum PostKind: String, Codable, Sendable, CaseIterable, Identifiable {
    case story, tip, shoutout, question
    var id: String { rawValue }
    var label: String {
        switch self {
        case .story: "Story"
        case .tip: "Tip"
        case .shoutout: "Shout-out"
        case .question: "Question"
        }
    }
    var plural: String {
        switch self {
        case .story: "Stories"
        case .tip: "Tips"
        case .shoutout: "Shout-outs"
        case .question: "Questions"
        }
    }
}

/// One row of `slots_nearby`.
struct NearbySlot: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let posterId: UUID
    let posterName: String
    let posterIsBusiness: Bool
    let posterVerified: Bool
    let title: String
    let category: SlotCategory
    let startsAt: Date
    let endsAt: Date
    let isRemote: Bool
    let areaText: String?
    let city: String?
    let payPerPerson: Int
    let seats: Int
    let seatsTaken: Int
    let bookingMode: BookingMode
    let policy: BookingPolicy
    let status: SlotStatus
    let distanceM: Int?
    let boosted: Bool

    enum CodingKeys: String, CodingKey {
        case id, title, category, seats, policy, status, boosted, city
        case posterId = "poster_id", posterName = "poster_name", posterIsBusiness = "poster_is_business"
        case posterVerified = "poster_verified", startsAt = "starts_at", endsAt = "ends_at"
        case isRemote = "is_remote", areaText = "area_text", payPerPerson = "pay_per_person"
        case seatsTaken = "seats_taken", bookingMode = "booking_mode", distanceM = "distance_m"
    }

    var seatsLeft: Int { max(seats - seatsTaken, 0) }
}

/// Context the sign-in gate shows and the action resumed after sign-in.
struct SlotContext: Sendable, Hashable, Identifiable {
    let id: UUID
    let title: String
    let category: SlotCategory
    let startsAt: Date
    let endsAt: Date
    let posterName: String
    let pay: Int

    init(_ s: NearbySlot) {
        id = s.id; title = s.title; category = s.category; startsAt = s.startsAt; endsAt = s.endsAt
        posterName = s.posterName; pay = s.payPerPerson
    }
    init(_ d: SlotDetail) {
        id = d.id; title = d.title; category = d.category; startsAt = d.startsAt; endsAt = d.endsAt
        posterName = d.poster?.displayName ?? ""; pay = d.payPerPerson
    }
    init(_ s: SlotBrief) {
        id = s.id; title = s.title; category = s.category; startsAt = s.startsAt; endsAt = s.endsAt
        posterName = s.poster?.displayName ?? ""; pay = s.payPerPerson
    }
}

struct PosterBrief: Codable, Sendable, Hashable {
    let id: UUID?
    let displayName: String
    let isBusiness: Bool
    let idVerified: Bool?
    let avatarPath: String?
    enum CodingKeys: String, CodingKey {
        case id, displayName = "display_name", isBusiness = "is_business"
        case idVerified = "id_verified", avatarPath = "avatar_path"
    }
}

/// An application row (`applications` table, or `to_jsonb(a)` inside `slot_details`).
struct ApplicationRow: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let slotId: UUID
    let applicantId: UUID
    let status: ApplicationStatus
    let seatNo: Int?
    let waitlistPos: Int?
    let paymentStatus: PaymentStatus?
    let completedAt: Date?
    let createdAt: Date?
    enum CodingKeys: String, CodingKey {
        case id, status
        case slotId = "slot_id", applicantId = "applicant_id", seatNo = "seat_no", waitlistPos = "waitlist_pos"
        case paymentStatus = "payment_status", completedAt = "completed_at", createdAt = "created_at"
    }
}

/// `slot_details(p_slot_id)` jsonb.
struct SlotDetail: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let posterId: UUID
    let title: String
    let description: String?
    let category: SlotCategory
    let startsAt: Date
    let endsAt: Date
    let isRemote: Bool
    let areaText: String?
    let city: String?
    let payPerPerson: Int
    let seats: Int
    let seatsTaken: Int
    let bookingMode: BookingMode
    let policy: BookingPolicy
    let status: SlotStatus
    let myApplication: ApplicationRow?
    let isMine: Bool
    let poster: PosterBrief?
    // Insiders only (poster and confirmed people).
    let addressText: String?
    let reportNote: String?
    let lat: Double?
    let lng: Double?

    enum CodingKeys: String, CodingKey {
        case id, title, description, category, seats, policy, status, poster, city, lat, lng
        case posterId = "poster_id", startsAt = "starts_at", endsAt = "ends_at", isRemote = "is_remote"
        case areaText = "area_text", payPerPerson = "pay_per_person", seatsTaken = "seats_taken"
        case bookingMode = "booking_mode", myApplication = "my_application", isMine = "is_mine"
        case addressText = "address_text", reportNote = "report_note"
    }
}

/// The public slot columns, used when embedding slots in other selects.
struct SlotBrief: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let title: String
    let category: SlotCategory
    let startsAt: Date
    let endsAt: Date
    let isRemote: Bool
    let areaText: String?
    let city: String?
    let payPerPerson: Int
    let seats: Int
    let status: SlotStatus
    let bookingMode: BookingMode?
    let policy: BookingPolicy?
    let poster: PosterBrief?

    static let columns =
        "id,title,category,starts_at,ends_at,is_remote,area_text,city,pay_per_person,seats,status,booking_mode,policy"

    enum CodingKeys: String, CodingKey {
        case id, title, category, seats, status, poster, city, policy
        case startsAt = "starts_at", endsAt = "ends_at", isRemote = "is_remote", areaText = "area_text"
        case payPerPerson = "pay_per_person", bookingMode = "booking_mode"
    }
}

/// My nest → Going: an application with its slot embedded.
struct MyApplication: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let status: ApplicationStatus
    let seatNo: Int?
    let paymentStatus: PaymentStatus?
    let slot: SlotBrief
    enum CodingKeys: String, CodingKey {
        case id, status, slot, seatNo = "seat_no", paymentStatus = "payment_status"
    }
}

/// My nest → Hosting: a slot with its applications' statuses embedded.
struct PostedSlot: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let title: String
    let category: SlotCategory
    let startsAt: Date
    let endsAt: Date
    let isRemote: Bool
    let areaText: String?
    let payPerPerson: Int
    let seats: Int
    let status: SlotStatus
    let applications: [StatusOnly]

    struct StatusOnly: Codable, Sendable, Hashable {
        let status: ApplicationStatus
        let paymentStatus: PaymentStatus?
        enum CodingKeys: String, CodingKey { case status, paymentStatus = "payment_status" }
    }

    var confirmed: Int { applications.filter { $0.status == .confirmed || $0.status == .completed }.count }
    var waiting: Int { applications.filter { $0.status == .applied || $0.status == .waitlisted }.count }

    enum CodingKeys: String, CodingKey {
        case id, title, category, seats, status, applications
        case startsAt = "starts_at", endsAt = "ends_at", isRemote = "is_remote", areaText = "area_text"
        case payPerPerson = "pay_per_person"
    }
}

struct ProfileBrief: Codable, Sendable, Hashable, Identifiable {
    let id: UUID
    let displayName: String
    let isBusiness: Bool
    let idVerified: Bool
    let homeArea: String?
    let avatarPath: String?
    static let columns = "id,display_name,is_business,id_verified,home_area,avatar_path"
    enum CodingKeys: String, CodingKey {
        case id, displayName = "display_name", isBusiness = "is_business", idVerified = "id_verified"
        case homeArea = "home_area", avatarPath = "avatar_path"
    }
}

/// An applicant on one of my posted slots.
struct Applicant: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let status: ApplicationStatus
    let seatNo: Int?
    let waitlistPos: Int?
    let paymentStatus: PaymentStatus?
    let createdAt: Date?
    let applicant: ProfileBrief
    enum CodingKeys: String, CodingKey {
        case id, status, applicant
        case seatNo = "seat_no", waitlistPos = "waitlist_pos", paymentStatus = "payment_status", createdAt = "created_at"
    }
}

struct Profile: Codable, Sendable, Hashable, Identifiable {
    let id: UUID
    var displayName: String
    let isBusiness: Bool
    var businessName: String?
    var bio: String?
    var avatarPath: String?
    var homeArea: String?
    var city: String?
    var skills: [String]
    var languages: [String]
    let idVerified: Bool
    let createdAt: Date?
    enum CodingKeys: String, CodingKey {
        case id, bio, city, skills, languages
        case displayName = "display_name", isBusiness = "is_business", businessName = "business_name"
        case avatarPath = "avatar_path", homeArea = "home_area", idVerified = "id_verified", createdAt = "created_at"
    }
}

struct Preferences: Codable, Sendable, Hashable {
    var scope: ExploreScope
    var radiusKm: Int
    var categories: [SlotCategory]
    var availability: String
    var minPay: Int
    var womenSafeFirst: Bool
    /// Mix remote slots into the nearby and city feeds.
    var includeRemote = true
    /// Overrides the profile city for the "Whole city" scope; nil means use the profile's city.
    var city: String?
    /// Read-only from the server: set once first-run preferences were saved or skipped. Never encoded.
    var onboardedAt: Date?

    static let `default` = Preferences(
        scope: .nearby, radiusKm: 5, categories: SlotCategory.allCases,
        availability: "000000000000000111111", minPay: 0, womenSafeFirst: false)

    enum CodingKeys: String, CodingKey {
        case scope, categories, availability, city
        case radiusKm = "radius_km", minPay = "min_pay", womenSafeFirst = "women_safe_first"
        case includeRemote = "include_remote", onboardedAt = "onboarded_at"
    }
}

extension Preferences {
    // Tolerates prefs persisted locally before include_remote / city existed.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        self.init(
            scope: try c.decode(ExploreScope.self, forKey: .scope), radiusKm: try c.decode(Int.self, forKey: .radiusKm),
            categories: try c.decode([SlotCategory].self, forKey: .categories),
            availability: try c.decode(String.self, forKey: .availability), minPay: try c.decode(Int.self, forKey: .minPay),
            womenSafeFirst: try c.decode(Bool.self, forKey: .womenSafeFirst),
            includeRemote: try c.decodeIfPresent(Bool.self, forKey: .includeRemote) ?? true,
            city: try c.decodeIfPresent(String.self, forKey: .city),
            onboardedAt: try c.decodeIfPresent(Date.self, forKey: .onboardedAt))
    }

    // `city` is always written (null clears the override); `onboarded_at` is set separately by `markOnboarded()`.
    func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encode(scope, forKey: .scope)
        try c.encode(radiusKm, forKey: .radiusKm)
        try c.encode(categories, forKey: .categories)
        try c.encode(availability, forKey: .availability)
        try c.encode(minPay, forKey: .minPay)
        try c.encode(womenSafeFirst, forKey: .womenSafeFirst)
        try c.encode(includeRemote, forKey: .includeRemote)
        try c.encode(city, forKey: .city)
    }
}

struct ProfileStats: Codable, Sendable, Hashable {
    let slotsDone: Int
    let noShows: Int
    let lateCancels: Int
    let showUpRate: Double?
    let ratingAvg: Double?
    let ratingCount: Int
    let slotsPosted: Int
    enum CodingKeys: String, CodingKey {
        case slotsDone = "slots_done", noShows = "no_shows", lateCancels = "late_cancels"
        case showUpRate = "show_up_rate", ratingAvg = "rating_avg", ratingCount = "rating_count"
        case slotsPosted = "slots_posted"
    }
    static let empty = ProfileStats(slotsDone: 0, noShows: 0, lateCancels: 0, showUpRate: nil,
                                    ratingAvg: nil, ratingCount: 0, slotsPosted: 0)
}

struct Earnings: Codable, Sendable, Hashable {
    let earned: Int
    let earnedSlots: Int
    let awaiting: Int
    let paidOut: Int
    let expected: Int
    enum CodingKeys: String, CodingKey {
        case earned, awaiting, expected, earnedSlots = "earned_slots", paidOut = "paid_out"
    }
    static let zero = Earnings(earned: 0, earnedSlots: 0, awaiting: 0, paidOut: 0, expected: 0)
}

struct SlotCounts: Codable, Sendable, Hashable {
    let appliedUpcoming: Int
    let postedUpcoming: Int
    let newApplicants: Int
    let isBusiness: Bool?
    enum CodingKeys: String, CodingKey {
        case appliedUpcoming = "applied_upcoming", postedUpcoming = "posted_upcoming"
        case newApplicants = "new_applicants", isBusiness = "is_business"
    }
    /// Product rule: the Going ↔ Hosting toggle shows only when the user has both, and never for businesses.
    var showsToggle: Bool { isBusiness != true && appliedUpcoming > 0 && postedUpcoming > 0 }
}

/// A past booking for the "Last 10 slots" boards.
struct HistoryItem: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let status: ApplicationStatus
    let slot: SlotBrief
}

struct CommunityPost: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let authorId: UUID
    let kind: PostKind
    let title: String
    let body: String?
    let createdAt: Date
    let author: ProfileBrief?
    let linkedSlot: LinkedSlot?
    let likes: [CountRow]?
    let replies: [CountRow]?

    struct CountRow: Codable, Sendable, Hashable { let count: Int }

    struct LinkedSlot: Codable, Sendable, Hashable, Identifiable {
        let id: UUID
        let title: String
        let category: SlotCategory
        let startsAt: Date
        let endsAt: Date
        let payPerPerson: Int
        let seats: Int
        let status: SlotStatus
        let applications: [PostedSlot.StatusOnly]?
        enum CodingKeys: String, CodingKey {
            case id, title, category, seats, status, applications
            case startsAt = "starts_at", endsAt = "ends_at", payPerPerson = "pay_per_person"
        }
        /// Confirmed rows are only visible to the poster under RLS, so guests see "N spots".
        var seatsLeft: Int? {
            guard let apps = applications, !apps.isEmpty else { return nil }
            return max(seats - apps.filter { $0.status == .confirmed }.count, 0)
        }
    }

    var likeCount: Int { likes?.first?.count ?? 0 }
    var replyCount: Int { replies?.first?.count ?? 0 }

    enum CodingKeys: String, CodingKey {
        case id, kind, title, body, author, likes, replies
        case authorId = "author_id", createdAt = "created_at", linkedSlot = "linked_slot"
    }
}

struct PostReply: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let body: String
    let createdAt: Date
    let author: ProfileBrief?
    enum CodingKeys: String, CodingKey { case id, body, author, createdAt = "created_at" }
}

struct SavedWorker: Codable, Sendable, Identifiable, Hashable {
    var id: UUID { worker.id }
    let worker: ProfileBrief
}

struct NewSlotDraft: Sendable, Hashable {
    var title = ""
    var category: SlotCategory = .events
    var startsAt: Date
    var endsAt: Date
    var payPerPerson = 600
    var seats = 1
    var isRemote = false
    var lat: Double?
    var lng: Double?
    var addressText = ""
    var areaText = ""
    var city = AppConfig.defaultCity
    var description = ""
    var reportNote = ""
    var bookingMode: BookingMode = .instant
    var policy: BookingPolicy = .anyoneVerified
}
