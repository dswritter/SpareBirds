package app.sparebirds.data

import app.sparebirds.core.AppException
import app.sparebirds.core.ErrorCode
import app.sparebirds.di.AppScope
import app.sparebirds.di.Backend
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

private val prefsJson = Json { encodeDefaults = true }

private const val PROFILE_COLUMNS =
    "id,display_name,is_business,business_name,bio,avatar_path,home_area,city,skills,languages,id_verified,created_at"

@Singleton
class ProfileRepository @Inject constructor(
    private val backend: Backend,
    auth: AuthRepository,
    @AppScope scope: CoroutineScope,
) {
    private val _me = MutableStateFlow<Profile?>(null)
    /** The signed-in user's profile; null for guests. Drives business-only rules app-wide. */
    val me: StateFlow<Profile?> = _me.asStateFlow()

    init {
        scope.launch {
            auth.state.collect { s ->
                if (s is AuthState.SignedIn) runCatching { refreshMe() } else _me.value = null
            }
        }
    }

    suspend fun refreshMe(): Profile? {
        val uid = backend.uidOrNull() ?: return null.also { _me.value = null }
        val p = profile(uid)
        _me.value = p
        return p
    }

    suspend fun profile(id: String): Profile? = backend.call {
        from("profiles").select(Columns.raw(PROFILE_COLUMNS)) { filter { eq("id", id) } }.decodeSingleOrNull<Profile>()
    }

    suspend fun stats(userId: String): ProfileStats = backend.call {
        postgrest.rpc("profile_stats", buildJsonObject { put("p_user_id", userId) })
            .decodeList<ProfileStats>().firstOrNull() ?: ProfileStats()
    }

    suspend fun earnings(from: Instant, to: Instant): Earnings = backend.call {
        postgrest.rpc("my_earnings", buildJsonObject {
            put("p_from", from.toString())
            put("p_to", to.toString())
        }).decodeList<Earnings>().firstOrNull() ?: Earnings()
    }

    /** The last 10 finished bookings (completed, no-show, late cancel) for the history boards. */
    suspend fun history(): List<HistoryRow> {
        val uid = requireUid()
        return backend.call {
            from("applications").select(Columns.raw("status,created_at,slot:slots(category,starts_at)")) {
                filter {
                    eq("applicant_id", uid)
                    isIn("status", listOf(AppStatus.COMPLETED, AppStatus.NO_SHOW, AppStatus.LATE_CANCEL))
                }
                order("updated_at", Order.DESCENDING)
                limit(10)
            }.decodeList<HistoryRow>()
        }
    }

    /** Finished bookings on my own slots: spend, people and paid-on-time for business profiles. */
    suspend fun posterLedger(): List<PosterLedgerRow> {
        val uid = requireUid()
        return backend.call {
            from("applications").select(Columns.raw("status,payment_status,slots!inner(poster_id,pay_per_person,starts_at)")) {
                filter {
                    eq("slots.poster_id", uid)
                    eq("status", AppStatus.COMPLETED)
                }
                limit(1000)
            }.decodeList<PosterLedgerRow>()
        }
    }

    suspend fun regulars(): List<SavedWorker> {
        val uid = requireUid()
        return backend.call {
            from("saved_workers").select(Columns.raw("worker_id,worker:profiles!worker_id(id,display_name,is_business,id_verified,home_area,avatar_path)")) {
                filter { eq("poster_id", uid) }
                order("created_at", Order.DESCENDING)
            }.decodeList<SavedWorker>()
        }
    }

    suspend fun saveWorker(workerId: String) {
        val uid = requireUid()
        backend.call {
            from("saved_workers").insert(buildJsonObject { put("poster_id", uid); put("worker_id", workerId) })
        }
    }

    suspend fun unsaveWorker(workerId: String) {
        val uid = requireUid()
        backend.call {
            from("saved_workers").delete { filter { eq("poster_id", uid); eq("worker_id", workerId) } }
        }
    }

    /** Only the client-writable columns: display_name, business_name, bio, home_area, city, skills, languages. */
    suspend fun updateProfile(fields: JsonObject) {
        val uid = requireUid()
        backend.call { from("profiles").update(fields) { filter { eq("id", uid) } } }
        refreshMe()
    }

    suspend fun preferences(): Preferences? {
        val uid = backend.uidOrNull() ?: return null
        return backend.call {
            from("preferences").select(Columns.raw("scope,radius_km,categories,availability,min_pay,women_safe_first,include_remote,city")) {
                filter { eq("user_id", uid) }
            }.decodeSingleOrNull<Preferences>()
        }
    }

    /** Whether the server has the first-run preferences step done; null for guests or a missing row. */
    suspend fun onboarded(): Boolean? {
        val uid = backend.uidOrNull() ?: return null
        return backend.call {
            from("preferences").select(Columns.raw("onboarded_at")) { filter { eq("user_id", uid) } }.decodeSingleOrNull<OnboardedRow>()
        }?.let { it.onboardedAt != null }
    }

    /** Writes every preference column; [markOnboarded] also stamps `onboarded_at`. */
    suspend fun savePreferences(p: Preferences, markOnboarded: Boolean = false) {
        val uid = requireUid()
        val fields = JsonObject(
            prefsJson.encodeToJsonElement(Preferences.serializer(), p).jsonObject +
                (if (markOnboarded) mapOf("onboarded_at" to JsonPrimitive(Instant.now().toString())) else emptyMap())
        )
        backend.call { from("preferences").update(fields) { filter { eq("user_id", uid) } } }
    }

    /** Skipping the first-run step: stamps `onboarded_at` only, leaving the other preferences alone. */
    suspend fun markOnboarded() {
        val uid = requireUid()
        backend.call {
            from("preferences").update(buildJsonObject { put("onboarded_at", Instant.now().toString()) }) { filter { eq("user_id", uid) } }
        }
    }

    suspend fun notifications(): List<NotificationRow> {
        val uid = requireUid()
        return backend.call {
            from("notifications").select(Columns.raw("id,kind,slot_id,read_at,created_at")) {
                filter { eq("user_id", uid) }
                order("created_at", Order.DESCENDING)
                limit(30)
            }.decodeList<NotificationRow>()
        }
    }

    suspend fun markNotificationsRead(ids: List<String>) {
        if (ids.isEmpty()) return
        backend.call {
            from("notifications").update(buildJsonObject { put("read_at", Instant.now().toString()) }) {
                filter { isIn("id", ids) }
            }
        }
    }

    private fun requireUid(): String = backend.uidOrNull() ?: throw AppException(ErrorCode.AUTH_REQUIRED)
}
