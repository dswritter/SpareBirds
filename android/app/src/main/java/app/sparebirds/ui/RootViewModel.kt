package app.sparebirds.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.AuthState
import app.sparebirds.data.LocalStore
import app.sparebirds.data.ProfileRepository
import app.sparebirds.di.Backend
import app.sparebirds.ui.common.UserMessages
import app.sparebirds.ui.gate.GateRequest
import app.sparebirds.ui.gate.SignInGate
import app.sparebirds.ui.nav.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    backend: Backend,
    private val auth: AuthRepository,
    private val local: LocalStore,
    private val profiles: ProfileRepository,
    val gate: SignInGate,
    messages: UserMessages,
) : ViewModel() {
    private val _start = MutableStateFlow<String?>(null)
    /** Null while the stored session loads; then the first route. */
    val start: StateFlow<String?> = _start.asStateFlow()
    val gateRequest: StateFlow<GateRequest?> = gate.request
    val messages: SharedFlow<String> = messages.messages

    init {
        viewModelScope.launch {
            _start.value = if (!backend.isConfigured) Routes.NOT_CONFIGURED else {
                val a = auth.state.first { it !is AuthState.Loading }
                if (a is AuthState.SignedIn || local.onboarded.first()) Routes.EXPLORE else Routes.AUTH
            }
        }
    }

    /**
     * Signed in: the server's `onboarded_at` decides, so the step is asked once per account, not per device.
     * Guests (or when the server can't be reached): the device-local flag.
     */
    suspend fun onboarded(): Boolean {
        val server = runCatching { profiles.onboarded() }.getOrNull()
        if (server == true) local.setOnboarded()
        if (server != null) return server
        return local.onboarded.first()
    }
    fun dismissGate() = gate.dismiss()
}
