package app.sparebirds.ui.myslots

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.core.Fmt
import app.sparebirds.data.Applicant
import app.sparebirds.data.AppStatus
import app.sparebirds.data.ProfileRepository
import app.sparebirds.data.ProfileStats
import app.sparebirds.data.SavedWorker
import app.sparebirds.data.SlotDetail
import app.sparebirds.data.SlotRepository
import app.sparebirds.ui.common.UserMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class PostedDetailUiState(
    val loading: Boolean = true,
    val slot: SlotDetail? = null,
    val applicants: List<Applicant> = emptyList(),
    val stats: Map<String, ProfileStats> = emptyMap(),
    val regulars: List<SavedWorker> = emptyList(),
    val tab: Int = 0,
    val busyId: String? = null,
    val error: String? = null,
    val live: Boolean = false,
    val confirmCancel: Boolean = false,
) {
    val started: Boolean get() = slot?.let { !Fmt.parse(it.startsAt).isAfter(Instant.now()) } ?: false
    private fun rate(a: Applicant) = stats[a.applicantId]?.showUpRate ?: -1.0
    val waiting: List<Applicant> get() = applicants.filter { it.status == AppStatus.APPLIED || it.status == AppStatus.WAITLISTED }.sortedByDescending(::rate)
    val confirmed: List<Applicant> get() = applicants.filter { it.status in setOf(AppStatus.CONFIRMED, AppStatus.COMPLETED, AppStatus.NO_SHOW) }.sortedBy { it.seatNo ?: 999 }
    val suggested: List<SavedWorker> get() = regulars.filter { r -> applicants.none { it.applicantId == r.workerId } }
    val savedIds: Set<String> get() = regulars.map { it.workerId }.toSet()
}

@HiltViewModel
class PostedDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val slots: SlotRepository,
    private val profiles: ProfileRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val slotId: String = checkNotNull(savedState["id"])
    private val _state = MutableStateFlow(PostedDetailUiState())
    val state: StateFlow<PostedDetailUiState> = _state.asStateFlow()

    init {
        load()
        // Live applicant list: Realtime on applications, filter slot_id=eq.<id>.
        viewModelScope.launch {
            @OptIn(kotlinx.coroutines.FlowPreview::class)
            runCatching {
                slots.applicationChanges(slotId)
                    .catch { _state.update { s -> s.copy(live = false) } }
                    .also { _state.update { s -> s.copy(live = true) } }
                    .debounce(400)
                    .collect { load() }
            }
        }
    }

    fun setTab(i: Int) = _state.update { it.copy(tab = i) }

    fun load() {
        viewModelScope.launch {
            try {
                coroutineScope {
                    val detail = async { slots.details(slotId) }
                    val apps = async { slots.applicants(slotId) }
                    val regs = async { runCatching { profiles.regulars() }.getOrDefault(emptyList()) }
                    val list = apps.await()
                    val known = _state.value.stats
                    val stats = list.map { it.applicantId }.distinct().filter { it !in known }
                        .map { id -> async { id to runCatching { profiles.stats(id) }.getOrDefault(ProfileStats()) } }.awaitAll()
                    _state.update {
                        it.copy(loading = false, slot = detail.await(), applicants = list, regulars = regs.await(), stats = known + stats, error = null)
                    }
                }
            } catch (e: AppException) {
                _state.update { it.copy(loading = false, error = e.copy) }
            }
        }
    }

    private fun act(id: String, ok: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busyId = id) }
            try {
                block(); messages.show(ok); load()
            } catch (e: AppException) {
                messages.show(e.copy)
            } finally {
                _state.update { it.copy(busyId = null) }
            }
        }
    }

    fun confirm(a: Applicant) = act(a.id, "${a.applicant.displayName} is confirmed.") { slots.confirm(a.id) }
    fun pass(a: Applicant) = act(a.id, "Passed on ${a.applicant.displayName}.") { slots.decline(a.id) }
    fun attended(a: Applicant, payment: String) = act(a.id, "Marked ${a.applicant.displayName} as done.") { slots.markAttendance(a.id, true, payment) }
    fun noShow(a: Applicant) = act(a.id, "Marked ${a.applicant.displayName} as a no-show.") { slots.markAttendance(a.id, false, "unpaid") }
    fun toggleRegular(workerId: String, name: String) {
        val saved = workerId in _state.value.savedIds
        act(workerId, if (saved) "Removed $name from regulars." else "Saved $name as a regular.") {
            if (saved) profiles.unsaveWorker(workerId) else profiles.saveWorker(workerId)
        }
    }

    fun askCancel(show: Boolean) = _state.update { it.copy(confirmCancel = show) }
    fun cancelSlot() {
        _state.update { it.copy(confirmCancel = false) }
        act(slotId, "Slot cancelled. Everyone who applied has been told.") { slots.cancel(slotId) }
    }
}
