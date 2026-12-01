package app.sparebirds.data

import app.sparebirds.core.AppException
import app.sparebirds.core.ErrorCode
import app.sparebirds.core.toAppException
import app.sparebirds.di.AppScope
import app.sparebirds.di.Backend
import app.sparebirds.push.PushRegistrar
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AuthState {
    data object Loading : AuthState
    data object Guest : AuthState
    data class SignedIn(val userId: String) : AuthState
}

/** Phone OTP first, Google via ID token, guests have no session. */
@Singleton
class AuthRepository @Inject constructor(
    private val backend: Backend,
    private val push: PushRegistrar,
    @AppScope scope: CoroutineScope,
) {
    val state: StateFlow<AuthState> = run {
        val client = backend.client
        if (client == null) MutableStateFlow(AuthState.Guest)
        else client.auth.sessionStatus
            .map { s ->
                when (s) {
                    is SessionStatus.Initializing -> AuthState.Loading
                    is SessionStatus.Authenticated -> s.session.user?.id?.let { AuthState.SignedIn(it) } ?: AuthState.Guest
                    is SessionStatus.RefreshFailure ->
                        client.auth.currentUserOrNull()?.id?.let { AuthState.SignedIn(it) } ?: AuthState.Guest
                    is SessionStatus.NotAuthenticated -> AuthState.Guest
                }
            }
            .distinctUntilChanged()
            .onEach { if (it is AuthState.SignedIn) push.onSignedIn(it.userId) }
            .stateIn(scope, SharingStarted.Eagerly, AuthState.Loading)
    }

    val userId: String? get() = (state.value as? AuthState.SignedIn)?.userId
    val isSignedIn: Boolean get() = userId != null

    /**
     * Sends the OTP. Sign-up metadata only takes effect on the very first request for a phone;
     * `is_business` needs a business name and can't be changed later by the client.
     */
    suspend fun sendOtp(phone10: String, displayName: String?, isBusiness: Boolean, businessName: String?) {
        if (!phone10.matches(Regex("[6-9][0-9]{9}"))) throw AppException(ErrorCode.PHONE_INVALID)
        val client = backend.require()
        try {
            client.auth.signInWith(OTP) {
                phone = "+91$phone10"
                createUser = true
                data = buildJsonObject {
                    displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("display_name", it) }
                    put("is_business", isBusiness && !businessName.isNullOrBlank())
                    if (isBusiness) businessName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("business_name", it) }
                }
            }
        } catch (t: Throwable) {
            throw t.toAppException(signedIn = false)
        }
    }

    suspend fun verifyOtp(phone10: String, code: String) {
        val client = backend.require()
        try {
            client.auth.verifyPhoneOtp(type = OtpType.Phone.SMS, phone = "+91$phone10", token = code.trim())
        } catch (t: Throwable) {
            throw t.toAppException(signedIn = false)
        }
    }

    suspend fun signInWithGoogle(googleIdToken: String, rawNonce: String) {
        val client = backend.require()
        try {
            client.auth.signInWith(IDToken) {
                idToken = googleIdToken
                provider = Google
                nonce = rawNonce
            }
        } catch (t: Throwable) {
            throw t.toAppException(signedIn = false)
        }
    }

    suspend fun signOut() {
        val client = backend.client ?: return
        push.onSignedOut()
        runCatching { client.auth.signOut() }
        // Make sure the encrypted session is gone even when offline.
        runCatching { client.auth.clearSession() }
    }
}
