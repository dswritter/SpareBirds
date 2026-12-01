package app.sparebirds.di

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import app.sparebirds.core.AppException
import app.sparebirds.core.BackendConfig
import app.sparebirds.core.ErrorCode
import com.russhwolf.settings.SharedPreferencesSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.SettingsCodeVerifierCache
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.okhttp.OkHttp
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the single Supabase client. When local.properties has no URL/key the client is null
 * and every data call fails with [ErrorCode.NOT_CONFIGURED], so the app still launches.
 */
@Singleton
class Backend @Inject constructor(@ApplicationContext context: Context) {

    val client: SupabaseClient? = if (BackendConfig.isConfigured) build(context) else null

    val isConfigured: Boolean get() = client != null

    fun require(): SupabaseClient = client ?: throw AppException(ErrorCode.NOT_CONFIGURED)

    private fun build(context: Context): SupabaseClient {
        // The session (access + refresh token) is stored in EncryptedSharedPreferences,
        // keyed by an AES-256 master key in the Android Keystore.
        @Suppress("DEPRECATION")
        val prefs = EncryptedSharedPreferences.create(
            context,
            "sparebirds_auth",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        val settings = SharedPreferencesSettings(prefs)
        return createSupabaseClient(BackendConfig.supabaseUrl, BackendConfig.anonKey) {
            httpEngine = OkHttp.create()
            install(Auth) {
                scheme = BackendConfig.DEEP_LINK_SCHEME
                host = BackendConfig.DEEP_LINK_HOST
                flowType = FlowType.PKCE
                sessionManager = SettingsSessionManager(settings)
                codeVerifierCache = SettingsCodeVerifierCache(settings)
            }
            install(Postgrest)
            install(Storage)
            install(Realtime)
        }
    }
}
