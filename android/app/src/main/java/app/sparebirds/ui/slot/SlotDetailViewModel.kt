package app.sparebirds.ui.slot

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.core.Fmt
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.AuthState
import app.sparebirds.data.LocalStore
import app.sparebirds.data.ProfileRepository
import app.sparebirds.data.SlotDetail
import app.sparebirds.data.SlotRepository
import app.sparebirds.ui.common.UserMessages
import app.sparebirds.ui.explore.ExploreViewModel
import app.sparebirds.ui.gate.GateReason
import app.sparebirds.ui.gate.GateRequest
import app.sparebirds.ui.gate.GateSlot
import app.sparebirds.ui.gate.SignInGate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SlotDetailUiState(
    val loading: Boolean = true,
    val slot: SlotDetail? = null,
    val error: String? = null,
    val busy: Boolean = false,
    val isBusiness: Boolean = false,
    val saved: Boolean = false,
)

@HiltViewModel
class SlotDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val slots: SlotRepository,
    private val profiles: ProfileRepository,
    private val auth: AuthRepository,
    private val local: LocalStore,
    private val gate: SignInGate,
    private val messages: UserMessages,
) : ViewModel() {
    val slotId: String = checkNotNull(savedState["id"])
    private val _state = MutableStateFlow(SlotDetailUiState())
    val state: StateFlow<SlotDetailUiState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            combine(profiles.me, local.savedSlots) { me, saved -> (me?.isBusiness == true) to (slotId in saved) }
                .collect { (biz, saved) -> _state.update { it.copy(isBusiness = biz, saved = saved) } }
        }
        // After signing in through the gate, refresh so my_application / insider fields appear.
        viewModelScope.launch { auth.state.drop(1).collect { if (it is AuthState.SignedIn || it is AuthState.Guest) load() } }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = it.slot == null, error = null) }
            try {
                _state.update { it.copy(loading = false, slot = slots.details(slotId)) }
            } catch (e: AppException) {
                _state.update { it.copy(loading = false, error = e.copy) }
            }
        }
    }

    private fun gateSlot(s: SlotDetail) = GateSlot(s.title, s.category, s.startsAt, s.endsAt, "${s.poster?.displayName ?: ""} · ${Fmt.money(s.payPerPerson)}")

    fun book() {
        val s = _state.value.slot ?: return
        gate.runOrGate(GateRequest(if (s.bookingMode == "approve") GateReason.APPLY else GateReason.BOOK, gateSlot(s))) {
            _state.update { it.copy(busy = true) }
            try {
                val app = slots.book(s.id)
                messages.show(ExploreViewModel.bookedCopy(app.status, app.seatNo, app.waitlistPos))
                load()
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    fun withdraw() {
        val app = _state.value.slot?.myApplication ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                val r = slots.withdraw(app.id)
                messages.show(if (r.status == "late_cancel") "Cancelled. It was inside 18 hours, so it counts as a late cancel." else "Cancelled. The seat is free again.")
                load()
            } catch (e: AppException) {
                messages.show(e.copy)
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    fun toggleSave() {
        val s = _state.value.slot ?: return
        gate.runOrGate(GateRequest(GateReason.SAVE, gateSlot(s))) {
            val saved = local.toggleSaved(s.id)
            messages.show(if (saved) "Saved. Find it under My slots." else "Removed from saved")
        }
    }
}
