package app.sparebirds.data

import app.sparebirds.core.AppException
import app.sparebirds.core.ErrorCode
import app.sparebirds.di.Backend
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

data class NearbyQuery(
    val lat: Double?,
    val lng: Double?,
    val scope: String,
    val radiusKm: Int,
    val city: String?,
    val categories: List<String>?,
    val minPay: Int,
    val includeRemote: Boolean = true,
    val from: Instant? = null,
    val to: Instant? = null,
    val limit: Int = 50,
    val offset: Int = 0,
)

data class NewSlot(
    val title: String,
    val category: String,
    val startsAt: Instant,
    val endsAt: Instant,
    val payPerPerson: Int,
    val seats: Int,
    val isRemote: Boolean,
    val lat: Double?,
    val lng: Double?,
    val addressText: String?,
    val areaText: String?,
    val city: String?,
    val description: String?,
    val reportNote: String?,
    val bookingMode: String,
    val policy: String,
    val publish: Boolean,
)

private const val SLOT_COLUMNS =
    "id,poster_id,title,category,starts_at,ends_at,is_remote,area_text,city,pay_per_person,seats,booking_mode,policy,status"

@Singleton
class SlotRepository @Inject constructor(private val backend: Backend) {

    /** The Explore feed (guests allowed). */
    suspend fun nearby(q: NearbyQuery): List<NearbySlot> = backend.call {
        postgrest.rpc("slots_nearby", buildJsonObject {
            q.lat?.let { put("p_lat", it) }
            q.lng?.let { put("p_lng", it) }
            put("p_scope", q.scope)
            put("p_radius_km", q.radiusKm.coerceIn(1, 50))
            q.city?.let { put("p_city", it) }
            q.from?.let { put("p_from", it.toString()) }
            q.to?.let { put("p_to", it.toString()) }
            q.categories?.takeIf { it.isNotEmpty() }?.let { cats -> put("p_categories", JsonArray(cats.map { JsonPrimitive(it) })) }
            put("p_min_pay", q.minPay)
            put("p_include_remote", q.includeRemote || q.scope == "remote")
            put("p_limit", q.limit.coerceIn(1, 50))
            put("p_offset", q.offset)
        }).decodeList<NearbySlot>()
    }

    suspend fun details(slotId: String): SlotDetail = backend.call {
        postgrest.rpc("slot_details", buildJsonObject { put("p_slot_id", slotId) }).decodeAs<SlotDetail>()
    }

    suspend fun book(slotId: String, note: String? = null): Application = backend.call {
        postgrest.rpc("book_slot", buildJsonObject {
            put("p_slot_id", slotId)
            note?.let { put("p_note", it) }
        }).decodeAs<Application>()
    }

    suspend fun withdraw(applicationId: String): Application = appRpc("withdraw_application", applicationId)
    suspend fun confirm(applicationId: String): Application = appRpc("confirm_applicant", applicationId)
    suspend fun decline(applicationId: String): Application = appRpc("decline_applicant", applicationId)

    /** payment: paid_upi | paid_cash | unpaid. */
    suspend fun markAttendance(applicationId: String, attended: Boolean, payment: String): Application = backend.call {
        postgrest.rpc("mark_attendance", buildJsonObject {
            put("p_application_id", applicationId)
            put("p_attended", attended)
            put("p_payment", payment)
        }).decodeAs<Application>()
    }

    private suspend fun appRpc(fn: String, applicationId: String): Application = backend.call {
        postgrest.rpc(fn, buildJsonObject { put("p_application_id", applicationId) }).decodeAs<Application>()
    }

    suspend fun create(s: NewSlot): SlotRow = backend.call {
        postgrest.rpc("create_slot", newSlotParams(s)).decodeAs<SlotRow>()
    }

    suspend fun cancel(slotId: String) = backend.call {
        postgrest.rpc("cancel_slot", buildJsonObject { put("p_slot_id", slotId) })
        Unit
    }

    suspend fun counts(): SlotCounts = backend.call {
        postgrest.rpc("my_slot_counts").decodeList<SlotCounts>().firstOrNull() ?: SlotCounts()
    }

    /** Slots I booked or applied to, newest first. */
    suspend fun myApplications(): List<MyApplication> {
        val uid = backend.uidOrNull() ?: throw AppException(ErrorCode.AUTH_REQUIRED)
        return backend.call {
            from("applications").select(
                Columns.raw("id,status,seat_no,waitlist_pos,payment_status,created_at,slot:slots($SLOT_COLUMNS,poster:profiles(id,display_name,is_business,id_verified))")
            ) {
                filter { eq("applicant_id", uid) }
                order("created_at", Order.DESCENDING)
                limit(100)
            }.decodeList<MyApplication>()
        }
    }

    /** Slots I posted (drafts included), with each one's application statuses. */
    suspend fun myPosted(): List<SlotRow> {
        val uid = backend.uidOrNull() ?: throw AppException(ErrorCode.AUTH_REQUIRED)
        return backend.call {
            from("slots").select(Columns.raw("$SLOT_COLUMNS,applications(status)")) {
                filter { eq("poster_id", uid) }
                order("starts_at", Order.DESCENDING)
                limit(100)
            }.decodeList<SlotRow>()
        }
    }

    suspend fun applicants(slotId: String): List<Applicant> = backend.call {
        from("applications").select(
            Columns.raw("id,status,seat_no,waitlist_pos,note,payment_status,created_at,applicant_id,applicant:profiles(id,display_name,is_business,id_verified,home_area,avatar_path)")
        ) {
            filter { eq("slot_id", slotId) }
            order("created_at", Order.ASCENDING)
        }.decodeList<Applicant>()
    }

    /** Emits whenever an application on this slot changes (Realtime, filter slot_id=eq.<id>). */
    fun applicationChanges(slotId: String): Flow<Unit> = channelFlow {
        val client = backend.require()
        val ch = client.channel("applications-$slotId")
        val changes = ch.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "applications"
            filter("slot_id", FilterOperator.EQ, slotId)
        }
        launch { changes.collect { send(Unit) } }
        ch.subscribe()
        try {
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { runCatching { client.realtime.removeChannel(ch) } }
        }
    }

    private fun newSlotParams(s: NewSlot): JsonObject = buildJsonObject {
        put("p_title", s.title)
        put("p_category", s.category)
        put("p_starts_at", s.startsAt.toString())
        put("p_ends_at", s.endsAt.toString())
        put("p_pay_per_person", s.payPerPerson)
        put("p_seats", s.seats)
        put("p_is_remote", s.isRemote)
        s.lat?.let { put("p_lat", it) }
        s.lng?.let { put("p_lng", it) }
        s.addressText?.let { put("p_address_text", it) }
        s.areaText?.let { put("p_area_text", it) }
        s.city?.let { put("p_city", it) }
        s.description?.let { put("p_description", it) }
        s.reportNote?.let { put("p_report_note", it) }
        put("p_booking_mode", s.bookingMode)
        put("p_policy", s.policy)
        put("p_publish", s.publish)
    }
}
