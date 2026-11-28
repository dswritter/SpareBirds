package app.slotwala.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.slotwala.data.AuthRepository
import app.slotwala.data.AuthState
import app.slotwala.data.LocalStore
import app.slotwala.di.Backend
import app.slotwala.ui.common.UserMessages
import app.slotwala.ui.gate.GateRequest
import app.slotwala.ui.gate.SignInGate
import app.slotwala.ui.nav.Routes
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

    suspend fun onboarded(): Boolean = local.onboarded.first()
    fun dismissGate() = gate.dismiss()
}
