package app.sparebirds.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import app.sparebirds.core.BackendConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.util.UUID

sealed interface GoogleResult {
    data class Token(val idToken: String, val rawNonce: String) : GoogleResult
    data object Cancelled : GoogleResult
    data class Failed(val message: String) : GoogleResult
}

/** Native Google sign-in through Credential Manager; the ID token then goes to Supabase signInWith(IDToken). */
object GoogleIdTokens {
    suspend fun request(activityContext: Context): GoogleResult {
        if (!BackendConfig.isGoogleConfigured) return GoogleResult.Failed("Google sign-in isn't set up yet. Use your mobile number.")
        val rawNonce = UUID.randomUUID().toString()
        val hashed = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray()).joinToString("") { "%02x".format(it) }
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(BackendConfig.googleWebClientId)
            .setNonce(hashed)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val cred = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleResult.Token(GoogleIdTokenCredential.createFrom(cred.data).idToken, rawNonce)
            } else GoogleResult.Failed("That account type isn't supported.")
        } catch (_: GetCredentialCancellationException) {
            GoogleResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleResult.Failed("No Google account on this phone. Add one in Settings, or use your mobile number.")
        } catch (_: GetCredentialException) {
            GoogleResult.Failed("Google sign-in didn't work. Try your mobile number instead.")
        }
    }
}
