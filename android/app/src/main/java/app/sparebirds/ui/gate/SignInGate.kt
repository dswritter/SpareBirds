package app.sparebirds.ui.gate

import app.sparebirds.core.AppException
import app.sparebirds.core.ErrorCode
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.AuthState
import app.sparebirds.di.AppScope
import app.sparebirds.ui.common.UserMessages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class GateReason(val title: String) {
    BOOK("Sign in to book"),
    APPLY("Sign in to apply"),
    SAVE("Sign in to save slots"),
    POST("Sign in to post a slot"),
    WRITE("Sign in to write a post"),
    LIKE("Sign in to like posts"),
    REPLY("Sign in to reply"),
    GENERIC("Sign in to continue"),
}

/** The slot kept in view on the gate sheet. */
data class GateSlot(val title: String, val category: String, val startsAt: String, val endsAt: String, val subtitle: String)

data class GateRequest(val reason: GateReason, val slot: GateSlot? = null)

/**
 * Explore → sign-in gate (docs/contract.md). Guests' Book / Apply / Post / Save / Write / Like /
 * Reply open the sheet; the pending action is kept and re-run once sign-in succeeds, so the user
 * lands back on the same slot. A server AUTH_REQUIRED re-opens the gate the same way.
 */
@Singleton
class SignInGate @Inject constructor(
    private val auth: AuthRepository,
    private val messages: UserMessages,
    @AppScope private val scope: CoroutineScope,
) {
    private val _request = MutableStateFlow<GateRequest?>(null)
    val request: StateFlow<GateRequest?> = _request.asStateFlow()
    private var pending: (suspend () -> Unit)? = null

    init {
        scope.launch {
            auth.state.collect { if (it is AuthState.SignedIn) resume() }
        }
    }

    /** Runs [action] now when signed in, otherwise asks the user to sign in first. */
    fun runOrGate(request: GateRequest, action: suspend () -> Unit) {
        if (auth.isSignedIn) launchGuarded(request, action) else open(request, action)
    }

    fun open(request: GateRequest, action: (suspend () -> Unit)? = null) {
        pending = action
        _request.value = request
    }

    fun dismiss() {
        pending = null
        _request.value = null
    }

    private fun resume() {
        val req = _request.value ?: return
        val action = pending
        pending = null
        _request.value = null
        if (action != null) launchGuarded(req, action)
    }

    private fun launchGuarded(request: GateRequest, action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
            } catch (e: AppException) {
                if (e.code == ErrorCode.AUTH_REQUIRED) open(request, action) else messages.show(e.copy)
            }
        }
    }
}
