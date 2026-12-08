package app.sparebirds.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.core.Fmt
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.AuthState
import app.sparebirds.data.Earnings
import app.sparebirds.data.HistoryRow
import app.sparebirds.data.LocalStore
import app.sparebirds.data.Preferences
import app.sparebirds.data.Profile
import app.sparebirds.data.ProfileRepository
import app.sparebirds.data.ProfileStats
import app.sparebirds.data.SavedWorker
import app.sparebirds.data.SlotRepository
import app.sparebirds.ui.common.UserMessages
import app.sparebirds.ui.explore.ExploreViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class WeekBar(val label: String, val amount: Int, val now: Boolean)

data class BusinessNumbers(
    val spentMonth: Int = 0,
    val slotsMonth: Int = 0,
    val peopleMonth: Int = 0,
    val paidOnTimePct: Int? = null,
    val openThisWeekend: Int = 0,
)

data class EditState(
    val name: String,
    val businessName: String,
    val area: String,
    val city: String,
    val bio: String,
    val skills: String,
    val saving: Boolean = false,
)

data class ProfileUiState(
    val loading: Boolean = true,
    val guest: Boolean = true,
    val error: String? = null,
    val profile: Profile? = null,
    val stats: ProfileStats = ProfileStats(),
    val month: Earnings = Earnings(),
    val weeks: List<WeekBar> = emptyList(),
    val history: List<HistoryRow> = emptyList(),
    val regulars: List<SavedWorker> = emptyList(),
    val biz: BusinessNumbers = BusinessNumbers(),
    val prefsLabel: String = "",
    val whatsapp: Boolean = true,
    val period: Int = 1,
    val periodEarnings: Earnings? = null,
    val showEarnings: Boolean = false,
    val showSettings: Boolean = false,
    val edit: EditState? = null,
) {
    val isBusiness: Boolean get() = profile?.isBusiness == true
    val monthName: String get() = Fmt.monthName(Fmt.today())
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profiles: ProfileRepository,
    private val slots: SlotRepository,
    private val auth: AuthRepository,
    private val local: LocalStore,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { auth.state.collect { load() } }
        viewModelScope.launch { local.whatsappUpdates.collect { w -> _state.update { it.copy(whatsapp = w) } } }
    }

    private fun istStart(d: LocalDate): Instant = d.atStartOfDay(Fmt.IST).toInstant()

    fun load() {
        viewModelScope.launch {
            val uid = (auth.state.value as? AuthState.SignedIn)?.userId
            if (uid == null) { _state.update { ProfileUiState(loading = false, guest = true, whatsapp = it.whatsapp) }; return@launch }
            _state.update { it.copy(loading = it.profile == null, guest = false, error = null) }
            try {
                coroutineScope {
                    val today = Fmt.today()
                    val monthStart = today.withDayOfMonth(1)
                    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val profile = async { profiles.refreshMe() }
                    val stats = async { profiles.stats(uid) }
                    val month = async { profiles.earnings(istStart(monthStart), istStart(monthStart.plusMonths(1))) }
                    val weeks = (3 downTo 0).map { back ->
                        val from = weekStart.minusWeeks(back.toLong())
                        async {
                            val e = profiles.earnings(istStart(from), istStart(from.plusWeeks(1)))
                            WeekBar(if (back == 0) "This wk" else Fmt.monthDay(from), e.earned + e.awaiting, back == 0)
                        }
                    }
                    val history = async { runCatching { profiles.history() }.getOrDefault(emptyList()) }
                    val prefs = async { runCatching { profiles.preferences() }.getOrNull() ?: local.preferencesNow() }
                    val p = profile.await()
                    var biz = BusinessNumbers()
                    var regulars = emptyList<SavedWorker>()
                    if (p?.isBusiness == true) {
                        val ledger = async { runCatching { profiles.posterLedger() }.getOrDefault(emptyList()) }
                        val regs = async { runCatching { profiles.regulars() }.getOrDefault(emptyList()) }
                        val posted = async { runCatching { slots.myPosted() }.getOrDefault(emptyList()) }
                        val l = ledger.await()
                        val monthRows = l.filter { !Fmt.parse(it.slot.startsAt).isBefore(istStart(monthStart)) }
                        val sat = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
                        biz = BusinessNumbers(
                            spentMonth = month.await().paidOut,
                            slotsMonth = monthRows.map { it.slot.startsAt }.distinct().size,
                            peopleMonth = monthRows.size,
                            paidOnTimePct = if (l.isEmpty()) null else l.count { it.paymentStatus != "unpaid" } * 100 / l.size,
                            openThisWeekend = posted.await().count { s ->
                                val d = Fmt.ist(s.startsAt).toLocalDate()
                                s.status in setOf("open", "full") && !d.isBefore(sat) && !d.isAfter(sat.plusDays(1))
                            },
                        )
                        regulars = regs.await()
                    }
                    _state.update {
                        it.copy(
                            loading = false, profile = p, stats = stats.await(), month = month.await(),
                            weeks = weeks.awaitAll(), history = history.await(), regulars = regulars, biz = biz,
                            prefsLabel = prefsLabel(prefs.await(), p?.city),
                        )
                    }
                }
            } catch (e: AppException) {
                _state.update { it.copy(loading = false, error = e.copy) }
            }
        }
    }

    private fun prefsLabel(p: Preferences, profileCity: String?): String = ExploreViewModel.label(p, profileCity).replace("Weekend", "weekends").replace("Weekdays", "weekdays").replace("Your times", "your times")

    fun setWhatsapp(on: Boolean) { viewModelScope.launch { local.setWhatsapp(on) } }

    fun showEarnings(show: Boolean) {
        _state.update { it.copy(showEarnings = show) }
        if (show) setPeriod(_state.value.period)
    }

    /** 0 this week, 1 this month, 2 all time. */
    fun setPeriod(i: Int) {
        _state.update { it.copy(period = i, periodEarnings = null) }
        viewModelScope.launch {
            val today = Fmt.today()
            val (from, to) = when (i) {
                0 -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { istStart(it) to istStart(it.plusWeeks(1)) }
                1 -> today.withDayOfMonth(1).let { istStart(it) to istStart(it.plusMonths(1)) }
                else -> Instant.parse("2020-01-01T00:00:00Z") to Instant.now().plusSeconds(3650L * 86400)
            }
            try { _state.update { it.copy(periodEarnings = profiles.earnings(from, to)) } } catch (e: AppException) { messages.show(e.copy) }
        }
    }

    fun showSettings(show: Boolean) = _state.update { it.copy(showSettings = show) }

    fun startEdit() {
        val p = _state.value.profile ?: return
        _state.update {
            it.copy(showSettings = false, edit = EditState(p.displayName, p.businessName ?: "", p.homeArea ?: "", p.city ?: "", p.bio ?: "", p.skills.joinToString(", ")))
        }
    }
    fun updateEdit(f: (EditState) -> EditState) = _state.update { s -> s.copy(edit = s.edit?.let(f)) }
    fun cancelEdit() = _state.update { it.copy(edit = null) }

    fun saveEdit() {
        val e = _state.value.edit ?: return
        val isBiz = _state.value.isBusiness
        viewModelScope.launch {
            _state.update { s -> s.copy(edit = s.edit?.copy(saving = true)) }
            try {
                profiles.updateProfile(buildJsonObject {
                    if (isBiz && e.businessName.isNotBlank()) {
                        put("business_name", e.businessName.trim()); put("display_name", e.businessName.trim().take(80))
                    } else if (!isBiz) put("display_name", e.name.trim().ifBlank { "Member" })
                    put("home_area", e.area.trim().ifBlank { null })
                    put("city", e.city.trim().ifBlank { null })
                    put("bio", e.bio.trim().ifBlank { null })
                    if (!isBiz) put("skills", JsonArray(e.skills.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { JsonPrimitive(it) }))
                })
                _state.update { it.copy(edit = null) }
                messages.show("Saved.")
                load()
            } catch (ex: AppException) {
                messages.show(ex.copy)
                _state.update { s -> s.copy(edit = s.edit?.copy(saving = false)) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch { _state.update { it.copy(showSettings = false) }; auth.signOut() }
    }
}
