package app.sparebirds.ui.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.core.ErrorCode
import app.sparebirds.core.Fmt
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.CommunityPost
import app.sparebirds.data.CommunityRepository
import app.sparebirds.data.ProfileRepository
import app.sparebirds.data.Reply
import app.sparebirds.data.SlotRepository
import app.sparebirds.data.SlotRow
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class Compose(
    val kind: String = "story",
    val title: String = "",
    val body: String = "",
    val linkedSlotId: String? = null,
    val mySlots: List<SlotRow> = emptyList(),
    val posting: Boolean = false,
    val error: String? = null,
)

data class Thread(val post: CommunityPost, val replies: List<Reply>? = null, val draft: String = "", val sending: Boolean = false)

data class CommunityUiState(
    val loading: Boolean = true,
    val kind: String? = null,
    val posts: List<CommunityPost> = emptyList(),
    val error: String? = null,
    val notConfigured: Boolean = false,
    val me: String? = null,
    val isBusiness: Boolean = false,
    val compose: Compose? = null,
    val thread: Thread? = null,
)

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val repo: CommunityRepository,
    private val slots: SlotRepository,
    private val profiles: ProfileRepository,
    private val auth: AuthRepository,
    private val gate: SignInGate,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(CommunityUiState())
    val state: StateFlow<CommunityUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { auth.state.collect { _state.update { s -> s.copy(me = auth.userId) }; load() } }
        viewModelScope.launch { profiles.me.collect { p -> _state.update { it.copy(isBusiness = p?.isBusiness == true) } } }
    }

    fun setKind(kind: String?) { _state.update { it.copy(kind = kind) }; load() }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = it.posts.isEmpty(), error = null) }
            try {
                _state.update { it.copy(loading = false, posts = repo.posts(it.kind), notConfigured = false) }
            } catch (e: AppException) {
                _state.update { it.copy(loading = false, error = e.copy, notConfigured = e.code == ErrorCode.NOT_CONFIGURED) }
            }
        }
    }

    fun toggleLike(post: CommunityPost) {
        gate.runOrGate(GateRequest(GateReason.LIKE)) {
            val me = auth.userId ?: return@runOrGate
            val liked = post.likes.any { it.userId == me }
            repo.setLiked(post.id, !liked)
            load()
        }
    }

    fun bookLinked(post: CommunityPost) {
        val s = post.linked ?: return
        gate.runOrGate(GateRequest(if (s.bookingMode == "approve") GateReason.APPLY else GateReason.BOOK, GateSlot(s.title, s.category, s.startsAt, s.endsAt, "${post.author?.displayName ?: ""} · ${Fmt.money(s.payPerPerson)}"))) {
            val app = slots.book(s.id)
            messages.show(ExploreViewModel.bookedCopy(app.status, app.seatNo, app.waitlistPos))
        }
    }

    fun openCompose() {
        gate.runOrGate(GateRequest(GateReason.WRITE)) {
            _state.update { it.copy(compose = Compose()) }
            val mine = runCatching { slots.myPosted() }.getOrDefault(emptyList()).filter { it.status in setOf("open", "full") }
            _state.update { s -> s.copy(compose = s.compose?.copy(mySlots = mine)) }
        }
    }

    fun updateCompose(f: (Compose) -> Compose) = _state.update { s -> s.copy(compose = s.compose?.let(f)?.copy(error = null)) }
    fun closeCompose() = _state.update { it.copy(compose = null) }

    fun submit() {
        val c = _state.value.compose ?: return
        if (c.title.trim().length < 4) { updateCompose { it.copy() }; _state.update { s -> s.copy(compose = s.compose?.copy(error = "Give it a headline of at least 4 characters.")) }; return }
        viewModelScope.launch {
            _state.update { s -> s.copy(compose = s.compose?.copy(posting = true)) }
            try {
                repo.create(c.kind, c.title.trim(), c.body.trim(), c.linkedSlotId)
                _state.update { it.copy(compose = null) }
                messages.show("Posted to Community.")
                load()
            } catch (e: AppException) {
                _state.update { s -> s.copy(compose = s.compose?.copy(posting = false, error = e.copy)) }
            }
        }
    }

    fun openThread(post: CommunityPost) {
        _state.update { it.copy(thread = Thread(post)) }
        viewModelScope.launch {
            try {
                val r = repo.replies(post.id)
                _state.update { s -> s.copy(thread = s.thread?.takeIf { it.post.id == post.id }?.copy(replies = r)) }
            } catch (e: AppException) { messages.show(e.copy) }
        }
    }

    fun updateDraft(v: String) = _state.update { s -> s.copy(thread = s.thread?.copy(draft = v.take(2000))) }
    fun closeThread() = _state.update { it.copy(thread = null) }

    fun sendReply() {
        val t = _state.value.thread ?: return
        if (t.draft.isBlank()) return
        gate.runOrGate(GateRequest(GateReason.REPLY)) {
            _state.update { s -> s.copy(thread = s.thread?.copy(sending = true)) }
            try {
                repo.reply(t.post.id, t.draft.trim())
                val r = repo.replies(t.post.id)
                _state.update { s -> s.copy(thread = s.thread?.copy(replies = r, draft = "", sending = false)) }
                load()
            } finally {
                _state.update { s -> s.copy(thread = s.thread?.copy(sending = false)) }
            }
        }
    }
}
