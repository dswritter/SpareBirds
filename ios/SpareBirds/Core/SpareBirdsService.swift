import Foundation

struct NearbyQuery: Sendable, Hashable {
    var scope: ExploreScope = .city
    var lat: Double?
    var lng: Double?
    var radiusKm = 5
    var city: String? = AppConfig.defaultCity
    /// Mix remote slots into nearby / city results (always true for the remote scope).
    var includeRemote = true
    var from: Date = .now
    var to: Date = .now.addingTimeInterval(14 * 86_400)
    var categories: [SlotCategory]?
    var minPay = 0
    var limit = 30
    var offset = 0
}

enum SignInProvider: Sendable { case apple, google }

struct SignUpMetadata: Sendable, Hashable {
    var displayName: String?
    var isBusiness = false
    var businessName: String?
}

/// Everything the app asks of the backend. `LiveService` implements it against Supabase;
/// `PreviewFixtures` (DEBUG only) feeds SwiftUI previews and the screenshot harness.
protocol SpareBirdsService: Sendable {
    var currentUserID: UUID? { get async }

    // Auth
    func sendOTP(phone: String, metadata: SignUpMetadata) async throws
    func verifyOTP(phone: String, code: String) async throws
    func signIn(provider: SignInProvider, idToken: String, accessToken: String?, nonce: String?) async throws
    func signOut() async throws
    func authEvents() -> AsyncStream<UUID?>

    // Explore
    func slotsNearby(_ q: NearbyQuery) async throws -> [NearbySlot]
    func slotDetails(_ id: UUID) async throws -> SlotDetail

    // Booking
    func bookSlot(_ id: UUID, note: String?) async throws -> ApplicationRow
    func withdraw(applicationID: UUID) async throws -> ApplicationRow

    // Posting
    func createSlot(_ draft: NewSlotDraft, publish: Bool) async throws -> UUID
    func cancelSlot(_ id: UUID) async throws
    func confirmApplicant(_ applicationID: UUID) async throws
    func declineApplicant(_ applicationID: UUID) async throws
    func markAttendance(_ applicationID: UUID, attended: Bool, payment: PaymentStatus) async throws
    func leaveReview(slotID: UUID, subjectID: UUID, rating: Int, body: String?) async throws

    // My slots
    func mySlotCounts() async throws -> SlotCounts
    func myApplications() async throws -> [MyApplication]
    func myPostedSlots() async throws -> [PostedSlot]
    func applicants(slotID: UUID) async throws -> [Applicant]
    func applicationChanges(slotID: UUID) -> AsyncStream<Void>
    func unreadNotificationCount() async throws -> Int

    // Profile
    func myProfile() async throws -> Profile
    func updateProfile(_ p: Profile) async throws
    func profileStats(_ userID: UUID) async throws -> ProfileStats
    func myEarnings(from: Date, to: Date) async throws -> Earnings
    func history(limit: Int) async throws -> [HistoryItem]
    func savedWorkers() async throws -> [SavedWorker]
    func saveWorker(_ id: UUID) async throws
    func preferences() async throws -> Preferences
    func savePreferences(_ p: Preferences) async throws
    /// Sets `preferences.onboarded_at` to now, leaving the other preferences untouched.
    func markOnboarded() async throws

    // Community
    func communityPosts(kind: PostKind?) async throws -> [CommunityPost]
    func myLikedPostIDs() async throws -> Set<UUID>
    func setLike(postID: UUID, liked: Bool) async throws
    func replies(postID: UUID) async throws -> [PostReply]
    func reply(postID: UUID, body: String) async throws
    func createPost(kind: PostKind, title: String, body: String?, linkedSlotID: UUID?) async throws
}
