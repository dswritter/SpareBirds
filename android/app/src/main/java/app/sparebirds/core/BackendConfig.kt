package app.sparebirds.core

import app.sparebirds.BuildConfig

/**
 * Client config read from android/local.properties into BuildConfig at build time.
 * Only the URL and the anon/publishable key ever ship in the app.
 */
object BackendConfig {
    val supabaseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/')
    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY
    val googleWebClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID

    val isConfigured: Boolean =
        (supabaseUrl.startsWith("https://") || supabaseUrl.startsWith("http://")) && anonKey.isNotBlank()

    val isGoogleConfigured: Boolean = googleWebClientId.isNotBlank()

    /** Launch city for the Explore fallback when location is unavailable. */
    const val DEFAULT_CITY = "Bengaluru"

    const val DEEP_LINK_SCHEME = "sparebirds"
    const val DEEP_LINK_HOST = "auth-callback"
}
