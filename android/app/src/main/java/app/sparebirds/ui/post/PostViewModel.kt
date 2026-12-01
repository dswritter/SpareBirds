package app.sparebirds.ui.post

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.core.BackendConfig
import app.sparebirds.core.ErrorCode
import app.sparebirds.core.Fmt
import app.sparebirds.data.LocationProvider
import app.sparebirds.data.NewSlot
import app.sparebirds.data.ProfileRepository
import app.sparebirds.data.SlotRepository
import app.sparebirds.data.SlotRow
import app.sparebirds.ui.common.UserMessages
import app.sparebirds.ui.gate.GateReason
import app.sparebirds.ui.gate.GateRequest
import app.sparebirds.ui.gate.SignInGate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class PostUiState(
    val title: String = "",
    val category: String = "events",
    val date: LocalDate = Fmt.today().with(TemporalAdjusters.next(DayOfWeek.SATURDAY)),
    val from: LocalTime = LocalTime.of(10, 0),
    val to: LocalTime = LocalTime.of(14, 0),
    val seats: Int = 3,
    val pay: String = "600",
    val policy: String = "anyone_verified",
    val bookingMode: String = "instant",
    val isRemote: Boolean = false,
    val lat: Double? = null,
    val lng: Double? = null,
    val locating: Boolean = false,
    val area: String = "",
    val address: String = "",
    val city: String = BackendConfig.DEFAULT_CITY,
    val reportNote: String = "",
    val description: String = "",
    val posting: Boolean = false,
    val error: String? = null,
    val createdId: String? = null,
    val drafts: List<SlotRow>? = null,
) {
    val payInt: Int? get() = pay.filter(Char::isDigit).toIntOrNull()
    fun startsAt(): ZonedDateTime = ZonedDateTime.of(date, from, Fmt.IST)
    /** "To" earlier than "From" means the slot runs past midnight. */
    fun endsAt(): ZonedDateTime = ZonedDateTime.of(if (to <= from) date.plusDays(1) else date, to, Fmt.IST)
    val boardText: String get() = "${startsAt().dayOfWeek.name.take(3)} ${Fmt.timeRange(startsAt(), endsAt())}"
}

@HiltViewModel
class PostViewModel @Inject constructor(
    private val slots: SlotRepository,
    private val profiles: ProfileRepository,
    private val location: LocationProvider,
    private val gate: SignInGate,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(PostUiState(city = profiles.me.value?.city ?: BackendConfig.DEFAULT_CITY, area = profiles.me.value?.homeArea ?: ""))
    val state: StateFlow<PostUiState> = _state.asStateFlow()

    fun update(f: (PostUiState) -> PostUiState) = _state.update { f(it).copy(error = null) }

    fun useMyLocation() {
        viewModelScope.launch {
            _state.update { it.copy(locating = true) }
            val loc = location.current()
            _state.update {
                if (loc == null) it.copy(locating = false, error = "Couldn't get your location. Allow location, or post it as remote.")
                else it.copy(locating = false, lat = loc.lat, lng = loc.lng)
            }
        }
    }

    private fun validate(s: PostUiState): String? = when {
        s.title.trim().length < 4 -> "Describe the work in at least 4 characters."
        s.payInt == null || s.payInt!! > 100_000 -> "Enter the pay per person in rupees."
        Duration.between(s.startsAt(), s.endsAt()).toHours() > 16 -> "A slot can be at most 16 hours long."
        s.startsAt().toInstant().isBefore(java.time.Instant.now().plus(Duration.ofMinutes(31))) -> "A slot has to start at least 30 minutes from now."
        !s.isRemote && (s.lat == null || s.lng == null) -> "Pin the location with \"Use my current location\", or switch to remote."
        else -> null
    }

    fun post(publish: Boolean) {
        val s = _state.value
        validate(s)?.let { msg -> _state.update { it.copy(error = msg) }; return }
        gate.runOrGate(GateRequest(GateReason.POST)) {
            _state.update { it.copy(posting = true) }
            try {
                val row = slots.create(
                    NewSlot(
                        title = s.title.trim(), category = s.category,
                        startsAt = s.startsAt().toInstant(), endsAt = s.endsAt().toInstant(),
                        payPerPerson = s.payInt ?: 0, seats = s.seats, isRemote = s.isRemote,
                        lat = if (s.isRemote) null else s.lat, lng = if (s.isRemote) null else s.lng,
                        addressText = s.address.trim().ifBlank { null }?.takeUnless { s.isRemote },
                        areaText = s.area.trim().ifBlank { null }?.takeUnless { s.isRemote },
                        city = s.city.trim().ifBlank { null },
                        description = s.description.trim().ifBlank { null },
                        reportNote = s.reportNote.trim().ifBlank { null }?.takeUnless { s.isRemote },
                        bookingMode = s.bookingMode, policy = s.policy, publish = publish,
                    )
                )
                messages.show(if (publish) "Posted. You'll hear as people book." else "Saved as a draft.")
                _state.update { it.copy(posting = false, createdId = row.id) }
            } catch (e: AppException) {
                _state.update { it.copy(posting = false, error = e.copy) }
                if (e.code == ErrorCode.AUTH_REQUIRED) throw e
            }
        }
    }

    fun loadDrafts() {
        viewModelScope.launch {
            try {
                _state.update { it.copy(drafts = slots.myPosted().filter { r -> r.status == "draft" }) }
            } catch (e: AppException) {
                messages.show(e.copy)
            }
        }
    }

    fun closeDrafts() = _state.update { it.copy(drafts = null) }
}
