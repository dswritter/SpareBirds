package app.sparebirds.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.data.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val phone: String = "",
    val name: String = "",
    val isBusiness: Boolean = false,
    val businessName: String = "",
    val codeStep: Boolean = false,
    val code: String = "",
    val busy: Boolean = false,
    val googleBusy: Boolean = false,
    val resendIn: Int = 0,
    val error: String? = null,
    val signedIn: Boolean = false,
) {
    val canSend: Boolean get() = phone.length == 10 && (!isBusiness || businessName.isNotBlank()) && !busy
    val canVerify: Boolean get() = code.length == 6 && !busy
}

@HiltViewModel
class AuthViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()
    private var timer: Job? = null

    fun setPhone(v: String) = _state.update { it.copy(phone = v, error = null) }
    fun setName(v: String) = _state.update { it.copy(name = v.take(80)) }
    fun setBusiness(v: Boolean) = _state.update { it.copy(isBusiness = v, error = null) }
    fun setBusinessName(v: String) = _state.update { it.copy(businessName = v.take(120), error = null) }
    fun setCode(v: String) {
        _state.update { it.copy(code = v.filter(Char::isDigit).take(6), error = null) }
        if (_state.value.code.length == 6) verify()
    }
    fun changeNumber() = _state.update { it.copy(codeStep = false, code = "", error = null) }
    fun reset() = _state.update { AuthUiState() }

    fun sendOtp() {
        val s = _state.value
        if (s.isBusiness && s.businessName.isBlank()) {
            _state.update { it.copy(error = "Add your business name.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            try {
                auth.sendOtp(s.phone, s.name, s.isBusiness, s.businessName)
                _state.update { it.copy(busy = false, codeStep = true, code = "") }
                startResendTimer()
            } catch (e: AppException) {
                _state.update { it.copy(busy = false, error = e.copy) }
            }
        }
    }

    fun verify() {
        val s = _state.value
        if (s.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            try {
                auth.verifyOtp(s.phone, s.code)
                _state.update { it.copy(busy = false, signedIn = true) }
            } catch (e: AppException) {
                _state.update { it.copy(busy = false, error = e.copy, code = "") }
            }
        }
    }

    fun onGoogle(result: GoogleResult) {
        when (result) {
            GoogleResult.Cancelled -> _state.update { it.copy(googleBusy = false) }
            is GoogleResult.Failed -> _state.update { it.copy(googleBusy = false, error = result.message) }
            is GoogleResult.Token -> viewModelScope.launch {
                try {
                    auth.signInWithGoogle(result.idToken, result.rawNonce)
                    _state.update { it.copy(googleBusy = false, signedIn = true) }
                } catch (e: AppException) {
                    _state.update { it.copy(googleBusy = false, error = e.copy) }
                }
            }
        }
    }

    fun googleStarted() = _state.update { it.copy(googleBusy = true, error = null) }

    private fun startResendTimer() {
        timer?.cancel()
        timer = viewModelScope.launch {
            for (s in 30 downTo 0) {
                _state.update { it.copy(resendIn = s) }
                delay(1000)
            }
        }
    }
}
