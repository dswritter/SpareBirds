package app.sparebirds.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// DTOs mirror docs/contract.md / supabase/migrations by hand (snake_case JSON).
// Enum-typed columns stay as String so a new server value never crashes decoding.

/** Row of `slots_nearby(...)`. */
@Serializable
data class NearbySlot(
    val id: String,
    @SerialName("poster_id") val posterId: String,
    @SerialName("poster_name") val posterName: String,
    @SerialName("poster_is_business") val posterIsBusiness: Boolean = false,
    @SerialName("poster_verified") val posterVerified: Boolean = false,
    val title: String,
    val category: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    @SerialName("is_remote") val isRemote: Boolean = false,
    @SerialName("area_text") val areaText: String? = null,
    val city: String? = null,
    @SerialName("pay_per_person") val payPerPerson: Int,
    val seats: Int,
    @SerialName("seats_taken") val seatsTaken: Int = 0,
    @SerialName("booking_mode") val bookingMode: String = "instant",
    val policy: String = "anyone_verified",
    val status: String = "open",
    @SerialName("distance_m") val distanceM: Int? = null,
    val boosted: Boolean = false,
)

/** Row of `applications` (also `slot_details.my_application`, minus `note`). */
@Serializable
data class Application(
    val id: String,
    @SerialName("slot_id") val slotId: String,
    @SerialName("applicant_id") val applicantId: String,
    val status: String,
    @SerialName("seat_no") val seatNo: Int? = null,
    @SerialName("waitlist_pos") val waitlistPos: Int? = null,
    val note: String? = null,
    @SerialName("payment_status") val paymentStatus: String = "unpaid",
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class PosterInfo(
    val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("is_business") val isBusiness: Boolean = false,
    @SerialName("id_verified") val idVerified: Boolean = false,
    @SerialName("avatar_path") val avatarPath: String? = null,
)

/** jsonb from `slot_details(p_slot_id)`. Address, note and pin only for the poster and confirmed people. */
@Serializable
data class SlotDetail(
    val id: String,
    @SerialName("poster_id") val posterId: String,
    val title: String,
    val description: String? = null,
    val category: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    @SerialName("is_remote") val isRemote: Boolean = false,
    @SerialName("area_text") val areaText: String? = null,
    val city: String? = null,
    @SerialName("pay_per_person") val payPerPerson: Int,
    val seats: Int,
    @SerialName("seats_taken") val seatsTaken: Int = 0,
    @SerialName("booking_mode") val bookingMode: String = "instant",
    val policy: String = "anyone_verified",
    val status: String = "open",
    @SerialName("my_application") val myApplication: Application? = null,
    @SerialName("is_mine") val isMine: Boolean = false,
    val poster: PosterInfo? = null,
    @SerialName("address_text") val addressText: String? = null,
    @SerialName("report_note") val reportNote: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
)

/** Slot columns clients may select directly (location/address/report_note are not selectable). */
@Serializable
data class SlotRow(
    val id: String,
    @SerialName("poster_id") val posterId: String? = null,
    val title: String,
    val category: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    @SerialName("is_remote") val isRemote: Boolean = false,
    @SerialName("area_text") val areaText: String? = null,
    val city: String? = null,
    @SerialName("pay_per_person") val payPerPerson: Int = 0,
    val seats: Int = 1,
    @SerialName("booking_mode") val bookingMode: String = "instant",
    val policy: String = "anyone_verified",
    val status: String = "open",
    val poster: ProfileLite? = null,
    /** Embedded `applications(status)` on the poster's own slots. */
    val applications: List<StatusOnly>? = null,
)

@Serializable
data class StatusOnly(val status: String)

@Serializable
data class ProfileLite(
    val id: String? = null,
    @SerialName("display_name") val displayName: String,
    @SerialName("is_business") val isBusiness: Boolean = false,
    @SerialName("id_verified") val idVerified: Boolean = false,
    @SerialName("home_area") val homeArea: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
)

/** My application with its slot embedded (Applied list). */
@Serializable
data class MyApplication(
    val id: String,
    val status: String,
    @SerialName("seat_no") val seatNo: Int? = null,
    @SerialName("waitlist_pos") val waitlistPos: Int? = null,
    @SerialName("payment_status") val paymentStatus: String = "unpaid",
    @SerialName("created_at") val createdAt: String? = null,
    val slot: SlotRow,
)

/** An applicant on one of my slots (Posted detail). */
@Serializable
data class Applicant(
    val id: String,
    val status: String,
    @SerialName("seat_no") val seatNo: Int? = null,
    @SerialName("waitlist_pos") val waitlistPos: Int? = null,
    val note: String? = null,
    @SerialName("payment_status") val paymentStatus: String = "unpaid",
    @SerialName("created_at") val createdAt: String? = null,
    val applicant: ProfileLite,
    @SerialName("applicant_id") val applicantId: String,
)

@Serializable
data class Profile(
    val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("is_business") val isBusiness: Boolean = false,
    @SerialName("business_name") val businessName: String? = null,
    val bio: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("home_area") val homeArea: String? = null,
    val city: String? = null,
    val skills: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    @SerialName("id_verified") val idVerified: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class ProfileStats(
    @SerialName("slots_done") val slotsDone: Int = 0,
    @SerialName("no_shows") val noShows: Int = 0,
    @SerialName("late_cancels") val lateCancels: Int = 0,
    @SerialName("show_up_rate") val showUpRate: Double? = null,
    @SerialName("rating_avg") val ratingAvg: Double? = null,
    @SerialName("rating_count") val ratingCount: Int = 0,
    @SerialName("slots_posted") val slotsPosted: Int = 0,
)

@Serializable
data class Earnings(
    val earned: Int = 0,
    @SerialName("earned_slots") val earnedSlots: Int = 0,
    val awaiting: Int = 0,
    @SerialName("paid_out") val paidOut: Int = 0,
    val expected: Int = 0,
)

@Serializable
data class SlotCounts(
    @SerialName("applied_upcoming") val appliedUpcoming: Int = 0,
    @SerialName("posted_upcoming") val postedUpcoming: Int = 0,
    @SerialName("new_applicants") val newApplicants: Int = 0,
    @SerialName("is_business") val isBusiness: Boolean? = null,
)

/** `preferences` row. Availability is 21 chars, Monday→Sunday × (morning, afternoon, evening). */
@Serializable
data class Preferences(
    val scope: String = "nearby",
    @SerialName("radius_km") val radiusKm: Int = 5,
    val categories: List<String> = listOf("events", "promo", "tuition", "remote"),
    val availability: String = "000000000000000111111",
    @SerialName("min_pay") val minPay: Int = 0,
    @SerialName("women_safe_first") val womenSafeFirst: Boolean = false,
    /** Mix remote slots into the nearby / city feeds. */
    @SerialName("include_remote") val includeRemote: Boolean = true,
    /** Override city for the "Whole city" scope; null = the profile's city. */
    val city: String? = null,
) {
    fun isFree(day: Int, part: Int): Boolean = availability.getOrNull(day * 3 + part) == '1'
}

/** `preferences.onboarded_at`: set once the first-run preferences step was saved or skipped. */
@Serializable
data class OnboardedRow(@SerialName("onboarded_at") val onboardedAt: String? = null)

/** A history row for the last-10 boards. */
@Serializable
data class HistoryRow(
    val status: String,
    @SerialName("created_at") val createdAt: String? = null,
    val slot: HistorySlot,
)

@Serializable
data class HistorySlot(
    val category: String,
    @SerialName("starts_at") val startsAt: String,
)

/** Applications on my own slots, for business spend / paid-on-time. */
@Serializable
data class PosterLedgerRow(
    val status: String,
    @SerialName("payment_status") val paymentStatus: String,
    @SerialName("slots") val slot: LedgerSlot,
)

@Serializable
data class LedgerSlot(
    @SerialName("poster_id") val posterId: String,
    @SerialName("pay_per_person") val payPerPerson: Int,
    @SerialName("starts_at") val startsAt: String,
)

@Serializable
data class SavedWorker(
    @SerialName("worker_id") val workerId: String,
    val worker: ProfileLite? = null,
)

@Serializable
data class CommunityPost(
    val id: String,
    @SerialName("author_id") val authorId: String,
    val kind: String,
    val title: String,
    val body: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val city: String? = null,
    @SerialName("area_text") val areaText: String? = null,
    val author: ProfileLite? = null,
    val linked: SlotRow? = null,
    @SerialName("post_likes") val likes: List<LikeRow> = emptyList(),
    @SerialName("post_replies") val replies: List<IdOnly> = emptyList(),
)

@Serializable
data class LikeRow(@SerialName("user_id") val userId: String)

@Serializable
data class IdOnly(val id: String)

@Serializable
data class Reply(
    val id: String,
    val body: String,
    @SerialName("created_at") val createdAt: String? = null,
    val author: ProfileLite? = null,
)

@Serializable
data class NotificationRow(
    val id: String,
    val kind: String,
    @SerialName("slot_id") val slotId: String? = null,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String,
)

object AppStatus {
    const val APPLIED = "applied"
    const val CONFIRMED = "confirmed"
    const val WAITLISTED = "waitlisted"
    const val DECLINED = "declined"
    const val WITHDRAWN = "withdrawn"
    const val LATE_CANCEL = "late_cancel"
    const val COMPLETED = "completed"
    const val NO_SHOW = "no_show"
    val ACTIVE = setOf(APPLIED, CONFIRMED, WAITLISTED)
}
