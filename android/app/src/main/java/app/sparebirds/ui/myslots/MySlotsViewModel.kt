package app.sparebirds.ui.myslots

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.core.ErrorCode
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.AuthState
import app.sparebirds.data.LocalStore
import app.sparebirds.data.MyApplication
import app.sparebirds.data.NotificationRow
import app.sparebirds.data.ProfileRepository
import app.sparebirds.data.SlotCounts
import app.sparebirds.data.SlotDetail
import app.sparebirds.data.SlotRepository
import app.sparebirds.data.SlotRow
import app.sparebirds.ui.common.UserMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MySlotsUiState(
    val loading: Boolean = true,
    val guest: Boolean = true,
    val error: String? = null,
    val counts: SlotCounts = SlotCounts(),
    val applied: List<MyApplication> = emptyList(),
    val posted: List<SlotRow> = emptyList(),
    val saved: List<SlotDetail> = emptyList(),
    val view: Int = 0,
    val isBusiness: Boolean = false,
    val notifications: List<NotificationRow>? = null,
    val unread: Int = 0,
) {
    /** The Applied ↔ Posted toggle shows only when the user has both, and never for businesses. */
    val showToggle: Boolean get() = !isBusiness && counts.appliedUpcoming > 0 && counts.postedUpcoming > 0
    val showingPosted: Boolean get() = isBusiness || view == 1
}

@HiltViewModel
class MySlotsViewModel @Inject constructor(
    private val slots: SlotRepository,
    private val profiles: ProfileRepository,
    private val auth: AuthRepository,
    private val local: LocalStore,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(MySlotsUiState())
    val state: StateFlow<MySlotsUiState> = _state.asStateFlow()
    private var chosenView = false

    init {
        viewModelScope.launch {
            combine(auth.state, local.savedSlots) { a, saved -> a to saved }.distinctUntilChanged().collect { load() }
        }
    }

    fun setView(v: Int) { chosenView = true; _state.update { it.copy(view = v) } }

    fun load() {
        viewModelScope.launch {
            if (auth.state.value !is AuthState.SignedIn) {
                _state.update { MySlotsUiState(loading = false, guest = true) }
                return@launch
            }
            _state.update { it.copy(loading = it.applied.isEmpty() && it.posted.isEmpty(), guest = false, error = null) }
            try {
                kotlinx.coroutines.coroutineScope {
                val counts = slots.counts()
                val applied = async { slots.myApplications() }
                val posted = async { slots.myPosted() }
                val savedIds = local.savedSlots.first()
                val saved = savedIds.take(10).map { id -> async { runCatching { slots.details(id) }.getOrNull() } }
                val notes = async { runCatching { profiles.notifications() }.getOrDefault(emptyList()) }
                val biz = counts.isBusiness == true || profiles.me.value?.isBusiness == true
                val a = applied.await(); val p = posted.await()
                _state.update {
                    it.copy(
                        loading = false, counts = counts, applied = a, posted = p,
                        saved = saved.awaitAll().filterNotNull().filter { d -> d.status in setOf("open", "full") },
                        isBusiness = biz,
                        view = if (chosenView) it.view else if (biz || (counts.appliedUpcoming == 0 && counts.postedUpcoming > 0)) 1 else 0,
                        unread = notes.await().count { n -> n.readAt == null },
                    )
                }
                }
            } catch (e: AppException) {
                _state.update { it.copy(loading = false, error = e.copy, guest = e.code == ErrorCode.AUTH_REQUIRED) }
            }
        }
    }

    fun openNotifications() {
        viewModelScope.launch {
            try {
                val list = profiles.notifications()
                _state.update { it.copy(notifications = list, unread = 0) }
                profiles.markNotificationsRead(list.filter { it.readAt == null }.map { it.id })
            } catch (e: AppException) {
                messages.show(e.copy)
            }
        }
    }

    fun closeNotifications() = _state.update { it.copy(notifications = null) }
}

