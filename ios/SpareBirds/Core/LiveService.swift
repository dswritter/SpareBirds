import Foundation
import Supabase

/// The real backend: supabase-swift against the project in `Secrets.xcconfig`.
/// The session is stored in the Keychain (the supabase-swift default).
final class LiveService: SpareBirdsService {
    let client: SupabaseClient

    init(config: AppConfig) {
        client = SupabaseClient(
            supabaseURL: config.supabaseURL,
            supabaseKey: config.supabaseAnonKey,
            options: .init(auth: .init(redirectToURL: AppConfig.authCallbackURL,
                                       emitLocalSessionAsInitialSession: true))
        )
    }

    var currentUserID: UUID? {
        get async { client.auth.currentUser?.id }
    }

    private func requireUser() throws -> UUID {
        guard let id = client.auth.currentUser?.id else { throw AppError.server(.authRequired) }
        return id
    }

    /// Runs a call and maps errors to `AppError`.
    private func call<T: Sendable>(_ body: () async throws -> T) async throws -> T {
        do { return try await body() } catch { throw AppError.from(error) }
    }

    // MARK: Auth

    func sendOTP(phone: String, metadata: SignUpMetadata) async throws {
        var data: [String: AnyJSON] = ["is_business": .bool(metadata.isBusiness)]
        if let n = metadata.displayName, !n.isEmpty { data["display_name"] = .string(n) }
        if metadata.isBusiness, let b = metadata.businessName, !b.isEmpty { data["business_name"] = .string(b) }
        try await call { try await client.auth.signInWithOTP(phone: phone, data: data) }
    }

    func verifyOTP(phone: String, code: String) async throws {
        _ = try await call { try await client.auth.verifyOTP(phone: phone, token: code, type: .sms) }
    }

    func signIn(provider: SignInProvider, idToken: String, accessToken: String?, nonce: String?) async throws {
        let p: OpenIDConnectCredentials.Provider = provider == .apple ? .apple : .google
        _ = try await call {
            try await client.auth.signInWithIdToken(
                credentials: .init(provider: p, idToken: idToken, accessToken: accessToken, nonce: nonce))
        }
    }

    func signOut() async throws { try await call { try await client.auth.signOut() } }

    func authEvents() -> AsyncStream<UUID?> {
        let auth = client.auth
        return AsyncStream { continuation in
            let task = Task {
                for await (_, session) in auth.authStateChanges {
                    continuation.yield(session?.user.id)
                }
                continuation.finish()
            }
            continuation.onTermination = { _ in task.cancel() }
        }
    }

    // MARK: Explore

    private struct NearbyParams: Encodable {
        let p_lat: Double?, p_lng: Double?
        let p_scope: String, p_radius_km: Int, p_city: String?
        let p_from: Date, p_to: Date
        let p_categories: [String]?, p_min_pay: Int, p_limit: Int, p_offset: Int
        let p_include_remote: Bool
    }

    func slotsNearby(_ q: NearbyQuery) async throws -> [NearbySlot] {
        let params = NearbyParams(
            p_lat: q.lat, p_lng: q.lng, p_scope: q.scope.rawValue, p_radius_km: q.radiusKm, p_city: q.city,
            p_from: q.from, p_to: q.to, p_categories: q.categories?.map(\.rawValue), p_min_pay: q.minPay,
            p_limit: min(q.limit, 50), p_offset: q.offset, p_include_remote: q.scope == .remote || q.includeRemote)
        return try await call { try await client.rpc("slots_nearby", params: params).execute().value }
    }

    func slotDetails(_ id: UUID) async throws -> SlotDetail {
        try await call { try await client.rpc("slot_details", params: ["p_slot_id": id]).execute().value }
    }

    // MARK: Booking

    private struct BookParams: Encodable { let p_slot_id: UUID; let p_note: String? }

    func bookSlot(_ id: UUID, note: String?) async throws -> ApplicationRow {
        try await call { try await client.rpc("book_slot", params: BookParams(p_slot_id: id, p_note: note)).execute().value }
    }

    func withdraw(applicationID: UUID) async throws -> ApplicationRow {
        try await call {
            try await client.rpc("withdraw_application", params: ["p_application_id": applicationID]).execute().value
        }
    }

    // MARK: Posting

    private struct CreateParams: Encodable {
        let p_title: String, p_category: String, p_starts_at: Date, p_ends_at: Date
        let p_pay_per_person: Int, p_seats: Int, p_is_remote: Bool
        let p_lat: Double?, p_lng: Double?
        let p_address_text: String?, p_area_text: String?, p_city: String?
        let p_description: String?, p_report_note: String?
        let p_booking_mode: String, p_policy: String, p_publish: Bool
    }

    private struct IDOnly: Decodable { let id: UUID }

    func createSlot(_ d: NewSlotDraft, publish: Bool) async throws -> UUID {
        func opt(_ s: String) -> String? {
            let t = s.trimmingCharacters(in: .whitespacesAndNewlines); return t.isEmpty ? nil : t
        }
        let p = CreateParams(
            p_title: d.title.trimmingCharacters(in: .whitespacesAndNewlines), p_category: d.category.rawValue,
            p_starts_at: d.startsAt, p_ends_at: d.endsAt, p_pay_per_person: d.payPerPerson, p_seats: d.seats,
            p_is_remote: d.isRemote, p_lat: d.isRemote ? nil : d.lat, p_lng: d.isRemote ? nil : d.lng,
            p_address_text: d.isRemote ? nil : opt(d.addressText), p_area_text: opt(d.areaText), p_city: opt(d.city),
            p_description: opt(d.description), p_report_note: opt(d.reportNote),
            p_booking_mode: d.bookingMode.rawValue, p_policy: d.policy.rawValue, p_publish: publish)
        let row: IDOnly = try await call { try await client.rpc("create_slot", params: p).execute().value }
        return row.id
    }

    func cancelSlot(_ id: UUID) async throws {
        try await call { _ = try await client.rpc("cancel_slot", params: ["p_slot_id": id]).execute() }
    }

    func confirmApplicant(_ applicationID: UUID) async throws {
        try await call { _ = try await client.rpc("confirm_applicant", params: ["p_application_id": applicationID]).execute() }
    }

    func declineApplicant(_ applicationID: UUID) async throws {
        try await call { _ = try await client.rpc("decline_applicant", params: ["p_application_id": applicationID]).execute() }
    }

    private struct AttendanceParams: Encodable { let p_application_id: UUID; let p_attended: Bool; let p_payment: String }

    func markAttendance(_ applicationID: UUID, attended: Bool, payment: PaymentStatus) async throws {
        let p = AttendanceParams(p_application_id: applicationID, p_attended: attended, p_payment: payment.rawValue)
        try await call { _ = try await client.rpc("mark_attendance", params: p).execute() }
    }

    private struct ReviewParams: Encodable { let p_slot_id: UUID; let p_subject_id: UUID; let p_rating: Int; let p_body: String? }

    func leaveReview(slotID: UUID, subjectID: UUID, rating: Int, body: String?) async throws {
        let p = ReviewParams(p_slot_id: slotID, p_subject_id: subjectID, p_rating: rating, p_body: body)
        try await call { _ = try await client.rpc("leave_review", params: p).execute() }
    }

    // MARK: My slots

    func mySlotCounts() async throws -> SlotCounts {
        let rows: [SlotCounts] = try await call { try await client.rpc("my_slot_counts").execute().value }
        return rows.first ?? SlotCounts(appliedUpcoming: 0, postedUpcoming: 0, newApplicants: 0, isBusiness: nil)
    }

    func myApplications() async throws -> [MyApplication] {
        let me = try requireUser()
        return try await call {
            try await client.from("applications")
                .select("id,status,seat_no,payment_status,slot:slots!inner(\(SlotBrief.columns),poster:profiles(display_name,is_business))")
                .eq("applicant_id", value: me)
                .gte("slot.ends_at", value: Date.now.addingTimeInterval(-7 * 86_400))
                .order("created_at", ascending: false)
                .limit(100)
                .execute().value
        }
    }

    func myPostedSlots() async throws -> [PostedSlot] {
        let me = try requireUser()
        return try await call {
            try await client.from("slots")
                .select("id,title,category,starts_at,ends_at,is_remote,area_text,pay_per_person,seats,status,applications(status,payment_status)")
                .eq("poster_id", value: me)
                .neq("status", value: "cancelled")
                .gte("ends_at", value: Date.now.addingTimeInterval(-14 * 86_400))
                .order("starts_at", ascending: true)
                .limit(100)
                .execute().value
        }
    }

    func applicants(slotID: UUID) async throws -> [Applicant] {
        try await call {
            try await client.from("applications")
                .select("id,status,seat_no,waitlist_pos,payment_status,created_at,applicant:profiles!applications_applicant_id_fkey(\(ProfileBrief.columns))")
                .eq("slot_id", value: slotID)
                .order("created_at", ascending: true)
                .execute().value
        }
    }

    func applicationChanges(slotID: UUID) -> AsyncStream<Void> {
        let client = self.client
        return AsyncStream { continuation in
            let task = Task {
                let channel = client.channel("applications-\(slotID.uuidString.lowercased())")
                let changes = channel.postgresChange(AnyAction.self, schema: "public", table: "applications",
                                                     filter: .eq("slot_id", value: slotID))
                do { try await channel.subscribeWithError() } catch { continuation.finish(); return }
                for await _ in changes { continuation.yield(()) }
                await client.removeChannel(channel)
                continuation.finish()
            }
            continuation.onTermination = { _ in task.cancel() }
        }
    }

    func unreadNotificationCount() async throws -> Int {
        let me = try requireUser()
        return try await call {
            try await client.from("notifications").select("id", head: true, count: .exact)
                .eq("user_id", value: me).is("read_at", value: nil).execute().count ?? 0
        }
    }

    // MARK: Profile

    func myProfile() async throws -> Profile {
        let me = try requireUser()
        return try await call {
            try await client.from("profiles")
                .select("id,display_name,is_business,business_name,bio,avatar_path,home_area,city,skills,languages,id_verified,created_at")
                .eq("id", value: me).single().execute().value
        }
    }

    private struct ProfileUpdate: Encodable {
        let display_name: String, business_name: String?, bio: String?, home_area: String?, city: String?
        let skills: [String], languages: [String]
    }

    func updateProfile(_ p: Profile) async throws {
        let me = try requireUser()
        let u = ProfileUpdate(display_name: p.displayName, business_name: p.isBusiness ? p.businessName : nil,
                              bio: p.bio, home_area: p.homeArea, city: p.city, skills: p.skills, languages: p.languages)
        try await call { _ = try await client.from("profiles").update(u).eq("id", value: me).execute() }
    }

    func profileStats(_ userID: UUID) async throws -> ProfileStats {
        let rows: [ProfileStats] = try await call {
            try await client.rpc("profile_stats", params: ["p_user_id": userID]).execute().value
        }
        return rows.first ?? .empty
    }

    private struct EarningsParams: Encodable { let p_from: Date; let p_to: Date }

    func myEarnings(from: Date, to: Date) async throws -> Earnings {
        let rows: [Earnings] = try await call {
            try await client.rpc("my_earnings", params: EarningsParams(p_from: from, p_to: to)).execute().value
        }
        return rows.first ?? .zero
    }

    func history(limit: Int) async throws -> [HistoryItem] {
        let me = try requireUser()
        return try await call {
            try await client.from("applications")
                .select("id,status,slot:slots!inner(\(SlotBrief.columns))")
                .eq("applicant_id", value: me)
                .in("status", values: ["completed", "no_show", "late_cancel"])
                .order("updated_at", ascending: false)
                .limit(limit)
                .execute().value
        }
    }

    func savedWorkers() async throws -> [SavedWorker] {
        let me = try requireUser()
        return try await call {
            try await client.from("saved_workers")
                .select("worker:profiles!saved_workers_worker_id_fkey(\(ProfileBrief.columns))")
                .eq("poster_id", value: me)
                .order("created_at", ascending: false)
                .execute().value
        }
    }

    func saveWorker(_ id: UUID) async throws {
        let me = try requireUser()
        try await call {
            _ = try await client.from("saved_workers").insert(["poster_id": me, "worker_id": id]).execute()
        }
    }

    func preferences() async throws -> Preferences {
        let me = try requireUser()
        return try await call {
            try await client.from("preferences")
                .select("scope,radius_km,categories,availability,min_pay,women_safe_first,include_remote,city,onboarded_at")
                .eq("user_id", value: me).single().execute().value
        }
    }

    func savePreferences(_ p: Preferences) async throws {
        let me = try requireUser()
        try await call { _ = try await client.from("preferences").update(p).eq("user_id", value: me).execute() }
    }

    func markOnboarded() async throws {
        let me = try requireUser()
        struct Row: Encodable { let onboarded_at: Date }
        try await call {
            _ = try await client.from("preferences").update(Row(onboarded_at: .now)).eq("user_id", value: me).execute()
        }
    }

    // MARK: Community

    func communityPosts(kind: PostKind?) async throws -> [CommunityPost] {
        try await call {
            var q = client.from("community_posts")
                .select("""
                    id,author_id,kind,title,body,created_at,\
                    author:profiles(\(ProfileBrief.columns)),\
                    linked_slot:slots(id,title,category,starts_at,ends_at,pay_per_person,seats,status),\
                    likes:post_likes(count),replies:post_replies(count)
                    """)
            if let kind { q = q.eq("kind", value: kind.rawValue) }
            return try await q.order("created_at", ascending: false).limit(50).execute().value
        }
    }

    private struct LikeRow: Decodable { let post_id: UUID }

    func myLikedPostIDs() async throws -> Set<UUID> {
        guard let me = client.auth.currentUser?.id else { return [] }
        let rows: [LikeRow] = try await call {
            try await client.from("post_likes").select("post_id").eq("user_id", value: me).execute().value
        }
        return Set(rows.map(\.post_id))
    }

    func setLike(postID: UUID, liked: Bool) async throws {
        let me = try requireUser()
        try await call {
            if liked {
                _ = try await client.from("post_likes").insert(["post_id": postID, "user_id": me]).execute()
            } else {
                _ = try await client.from("post_likes").delete().eq("post_id", value: postID).eq("user_id", value: me).execute()
            }
        }
    }

    func replies(postID: UUID) async throws -> [PostReply] {
        try await call {
            try await client.from("post_replies")
                .select("id,body,created_at,author:profiles(\(ProfileBrief.columns))")
                .eq("post_id", value: postID).order("created_at", ascending: true).execute().value
        }
    }

    func reply(postID: UUID, body: String) async throws {
        let me = try requireUser()
        struct Row: Encodable { let post_id: UUID; let author_id: UUID; let body: String }
        try await call {
            _ = try await client.from("post_replies").insert(Row(post_id: postID, author_id: me, body: body)).execute()
        }
    }

    func createPost(kind: PostKind, title: String, body: String?, linkedSlotID: UUID?) async throws {
        let me = try requireUser()
        struct Row: Encodable {
            let author_id: UUID; let kind: String; let title: String; let body: String?; let linked_slot_id: UUID?
        }
        try await call {
            _ = try await client.from("community_posts")
                .insert(Row(author_id: me, kind: kind.rawValue, title: title, body: body, linked_slot_id: linkedSlotID))
                .execute()
        }
    }
}
