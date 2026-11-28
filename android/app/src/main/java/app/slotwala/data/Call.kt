package app.slotwala.data

import app.slotwala.core.toAppException
import app.slotwala.di.Backend
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth

/** Runs a Supabase call and converts any failure into an AppException with a contract code. */
internal suspend fun <T> Backend.call(block: suspend SupabaseClient.() -> T): T {
    val c = require()
    return try {
        c.block()
    } catch (t: Throwable) {
        throw t.toAppException(signedIn = c.auth.currentUserOrNull() != null)
    }
}

internal fun Backend.uidOrNull(): String? = client?.auth?.currentUserOrNull()?.id
