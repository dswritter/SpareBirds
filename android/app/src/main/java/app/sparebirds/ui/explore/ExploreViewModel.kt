package app.sparebirds.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.core.BackendConfig
import app.sparebirds.core.ErrorCode
import app.sparebirds.core.Fmt
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.AuthState
import app.sparebirds.data.LocalStore
import app.sparebirds.data.LocationProvider
import app.sparebirds.data.NearbyQuery
import app.sparebirds.data.NearbySlot
import app.sparebirds.data.Preferences
import app.sparebirds.data.ProfileRepository
import app.sparebirds.data.SlotRepository
import app.sparebirds.ui.common.UserMessages
import app.sparebirds.ui.gate.GateReason
import app.sparebirds.ui.gate.GateRequest
import app.sparebirds.ui.gate.GateSlot
import app.sparebirds.ui.gate.SignInGate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class ExploreCard(val slot: NearbySlot, val why: List<String>)

data class ExploreUiState(
    val loading: Boolean = true,
    val cards: List<ExploreCard> = emptyList(),
    val index: Int = 0,
    val error: String? = null,
    val notConfigured: Boolean = false,
    val filterLabel: String = "5 km + remote · Weekend",
    val fallbackNote: String? = null,
    val askLocation: Boolean = false,
    val isGuest: Boolean = true,
    val isBusiness: Boolean = false,
    val saved: Set<String> = emptySet(),
) {
    val current: ExploreCard? get() = cards.getOrNull(index)
}

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val slots: SlotRepository,
    private val profiles: ProfileRepository,
    private val auth: AuthRepository,
    private val local: LocalStore,
    private val location: LocationProvider,
    private val gate: SignInGate,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(auth.state, profiles.me, local.savedSlots) { a, me, saved -> Triple(a, me, saved) }
                .collect { (a, me, saved) ->
                    _state.update { it.copy(isGuest = a !is AuthState.SignedIn, isBusiness = me?.isBusiness == true, saved = saved) }
                }
        }
        viewModelScope.launch {
            // Reload when the user signs in/out or edits preferences.
            combine(auth.state.map { it is AuthState.SignedIn }.distinctUntilChanged(), local.preferences.distinctUntilChanged()) { _, _ -> }
                .collect { load() }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val prefs = if (auth.isSignedIn) runCatching { profiles.preferences() }.getOrNull() ?: local.preferencesNow() else local.preferencesNow()
            val askedBefore = local.askedLocation.first()
            var scope = prefs.scope
            var note: String? = null
            val loc = if (scope == "nearby") location.current() else null
            val profileCity = profiles.me.value?.city
            val city = prefs.city ?: profileCity ?: BackendConfig.DEFAULT_CITY
            if (scope == "nearby" && loc == null) {
                scope = "city"
                note = "Showing all of $city. Allow location to see slots near you."
            }
            try {
                val rows = slots.nearby(
                    NearbyQuery(
                        lat = loc?.lat, lng = loc?.lng, scope = scope, radiusKm = prefs.radiusKm, city = city,
                        categories = prefs.categories.takeIf { it.size in 1..3 }, minPay = prefs.minPay,
                        includeRemote = prefs.includeRemote,
                    )
                )
                val ordered = if (prefs.womenSafeFirst) rows.sortedByDescending { it.policy == "women_only" || it.posterVerified } else rows
                _state.update {
                    it.copy(
                        loading = false, index = 0, cards = ordered.map { s -> ExploreCard(s, why(s, prefs)) },
                        filterLabel = label(prefs, profileCity), fallbackNote = note, notConfigured = false,
                        askLocation = prefs.scope == "nearby" && loc == null && !location.hasPermission() && !askedBefore,
                    )
                }
            } catch (e: AppException) {
                _state.update {
                    it.copy(loading = false, cards = emptyList(), error = e.copy, notConfigured = e.code == ErrorCode.NOT_CONFIGURED, filterLabel = label(prefs, profileCity))
                }
            }
        }
    }

    fun onLocationAsked() { viewModelScope.launch { local.setAskedLocation() }; _state.update { it.copy(askLocation = false) } }

    fun skip() = _state.update { it.copy(index = it.index + 1) }

    fun book(card: ExploreCard) {
        val s = card.slot
        val reason = if (s.bookingMode == "approve") GateReason.APPLY else GateReason.BOOK
        gate.runOrGate(GateRequest(reason, gateSlot(s))) {
            val app = slots.book(s.id)
            messages.show(bookedCopy(app.status, app.seatNo, app.waitlistPos))
            _state.update { st -> if (st.current?.slot?.id == s.id) st.copy(index = st.index + 1) else st }
        }
    }

    fun save(card: ExploreCard) {
        gate.runOrGate(GateRequest(GateReason.SAVE, gateSlot(card.slot))) {
            val saved = local.toggleSaved(card.slot.id)
            messages.show(if (saved) "Saved. Find it under My nest." else "Removed from saved")
        }
    }

    companion object {
        fun gateSlot(s: NearbySlot) = GateSlot(s.title, s.category, s.startsAt, s.endsAt, "${s.posterName} · ${Fmt.money(s.payPerPerson)}")

        fun bookedCopy(status: String, seat: Int?, waitlist: Int?): String = when (status) {
            "confirmed" -> "You're in" + (seat?.let { " · seat $it" } ?: "") + ". The poster has been told."
            "waitlisted" -> "It's full, so you're on the waitlist" + (waitlist?.let { " (#$it)" } ?: "") + "."
            else -> "Applied. You'll hear when the poster confirms."
        }

        private val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        private val partNames = listOf("morning", "afternoon", "evening")

        fun why(s: NearbySlot, p: Preferences): List<String> {
            val start = Fmt.ist(s.startsAt)
            val day = start.dayOfWeek.value - 1
            val part = Fmt.partOfDay(start)
            val out = mutableListOf<String>()
            val near = when {
                s.isRemote -> ", from home"
                s.distanceM != null && s.distanceM <= p.radiusKm * 1000 -> ", near you"
                else -> ""
            }
            if (p.isFree(day, part)) out += "${dayNames[day]} ${partNames[part]}$near"
            else if (near.isNotEmpty()) out += near.removePrefix(", ").replaceFirstChar { it.titlecase(Locale.ENGLISH) }
            when {
                s.posterVerified && s.posterIsBusiness -> out += "Verified business"
                s.posterVerified -> out += "Verified poster"
                s.posterIsBusiness -> out += "Business account"
            }
            if (s.policy == "women_only") out += "Women-only slot"
            val left = s.seats - s.seatsTaken
            if (s.status == "full" || left <= 0) out += "Full · join the waitlist" else if (left <= 2) out += "Only $left ${if (left == 1) "spot" else "spots"} left"
            return out.take(3)
        }

        fun label(p: Preferences, profileCity: String? = null): String {
            val base = when (p.scope) {
                "remote" -> null
                "city" -> p.city ?: profileCity ?: BackendConfig.DEFAULT_CITY
                else -> "${p.radiusKm} km"
            }
            val where = when {
                base == null -> "Remote only"
                p.includeRemote -> "$base + remote"
                else -> base
            }
            val a = p.availability
            val weekend = a.substring(15, 21).contains('1')
            val weekday = a.substring(0, 15).contains('1')
            val whenText = when {
                weekend && !weekday -> "Weekend"
                weekday && !weekend -> "Weekdays"
                weekend && weekday -> "Your times"
                else -> "Any time"
            }
            return "$where · $whenText"
        }
    }
}
