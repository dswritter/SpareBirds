package app.sparebirds.core

import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** Server codes from docs/contract.md plus a few client-side ones. */
enum class ErrorCode {
    AUTH_REQUIRED, LOCATION_REQUIRED, INVALID_LOCATION, SLOT_NOT_FOUND, SLOT_CLOSED, SLOT_FULL,
    SLOT_STARTS_TOO_SOON, SLOT_NOT_STARTED, OWN_SLOT, BUSINESS_CANNOT_APPLY, POLICY_WOMEN_ONLY,
    POLICY_SAVED_ONLY, POLICY_VERIFIED_ONLY, ALREADY_APPLIED, CANNOT_REAPPLY, CANNOT_WITHDRAW,
    APPLICATION_NOT_FOUND, INVALID_STATE, ATTENDANCE_LOCKED, REVIEW_NOT_ALLOWED,

    // client-side
    NOT_CONFIGURED, NETWORK, OTP_INVALID, OTP_RATE_LIMITED, PHONE_INVALID, PERMISSION_DENIED, UNKNOWN;

    companion object {
        private val serverCodes = entries.filter { it.ordinal <= REVIEW_NOT_ALLOWED.ordinal }

        /** Finds a contract code inside a PostgREST message ("SLOT_FULL") without ever showing the raw text. */
        fun find(text: String?): ErrorCode? {
            if (text.isNullOrBlank()) return null
            return serverCodes.firstOrNull { Regex("\\b${it.name}\\b").containsMatchIn(text) }
        }
    }
}

class AppException(val code: ErrorCode, cause: Throwable? = null) : Exception(code.name, cause) {
    val copy: String get() = ErrorCopy.of(code)
}

/** Maps any failure to an [AppException]. Cancellation is rethrown, never swallowed. */
fun Throwable.toAppException(signedIn: Boolean = true): AppException {
    if (this is CancellationException) throw this
    if (this is AppException) return this
    return when (this) {
        is PostgrestRestException -> {
            ErrorCode.find(message)?.let { AppException(it, this) }
                ?: when {
                    // RLS / privilege denial for a guest means "sign in first".
                    (code == "42501" || code == "PGRST301" || statusCode == 401) && !signedIn ->
                        AppException(ErrorCode.AUTH_REQUIRED, this)
                    code == "42501" -> AppException(ErrorCode.PERMISSION_DENIED, this)
                    else -> AppException(ErrorCode.UNKNOWN, this)
                }
        }
        is AuthRestException -> {
            val text = (error + " " + (description ?: "")).lowercase()
            when {
                "expired" in text || "invalid" in text && "otp" in text || "token" in text -> AppException(ErrorCode.OTP_INVALID, this)
                "rate" in text || statusCode == 429 -> AppException(ErrorCode.OTP_RATE_LIMITED, this)
                "phone" in text -> AppException(ErrorCode.PHONE_INVALID, this)
                else -> AppException(ErrorCode.UNKNOWN, this)
            }
        }
        is RestException -> AppException(ErrorCode.find(error) ?: ErrorCode.find(description) ?: ErrorCode.UNKNOWN, this)
        is HttpRequestException, is HttpRequestTimeoutException, is IOException -> AppException(ErrorCode.NETWORK, this)
        else -> AppException(ErrorCode.find(message) ?: ErrorCode.UNKNOWN, this)
    }
}

/** User-facing copy for every code. Never show raw server messages. */
object ErrorCopy {
    fun of(code: ErrorCode): String = when (code) {
        ErrorCode.AUTH_REQUIRED -> "Sign in to do that. It takes 20 seconds."
        ErrorCode.LOCATION_REQUIRED -> "Add a location for this slot, or mark it remote."
        ErrorCode.INVALID_LOCATION -> "That location doesn't look right. Try again."
        ErrorCode.SLOT_NOT_FOUND -> "This slot isn't available any more."
        ErrorCode.SLOT_CLOSED -> "This slot is closed for booking."
        ErrorCode.SLOT_FULL -> "All seats are taken. Pass someone first to free a seat."
        ErrorCode.SLOT_STARTS_TOO_SOON -> "A slot has to start at least 30 minutes from now."
        ErrorCode.SLOT_NOT_STARTED -> "You can mark attendance once the slot has started."
        ErrorCode.OWN_SLOT -> "This is your own slot."
        ErrorCode.BUSINESS_CANNOT_APPLY -> "Business accounts can't book slots."
        ErrorCode.POLICY_WOMEN_ONLY -> "This slot is for women only."
        ErrorCode.POLICY_SAVED_ONLY -> "This poster is only booking people they've worked with."
        ErrorCode.POLICY_VERIFIED_ONLY -> "Verify your phone or email to book this slot."
        ErrorCode.ALREADY_APPLIED -> "You've already booked or applied to this slot."
        ErrorCode.CANNOT_REAPPLY -> "You can't book this slot again."
        ErrorCode.CANNOT_WITHDRAW -> "This booking can't be cancelled now."
        ErrorCode.APPLICATION_NOT_FOUND -> "That booking wasn't found."
        ErrorCode.INVALID_STATE -> "That's already been done. Pull to refresh."
        ErrorCode.ATTENDANCE_LOCKED -> "Attendance is locked 7 days after the slot ends."
        ErrorCode.REVIEW_NOT_ALLOWED -> "You can review once the slot is marked complete."
        ErrorCode.NOT_CONFIGURED -> "Backend not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY to android/local.properties."
        ErrorCode.NETWORK -> "No connection. Check your internet and try again."
        ErrorCode.OTP_INVALID -> "That code is wrong or has expired. Try again or resend."
        ErrorCode.OTP_RATE_LIMITED -> "Too many tries. Wait a minute, then resend."
        ErrorCode.PHONE_INVALID -> "Enter a valid 10-digit mobile number."
        ErrorCode.PERMISSION_DENIED -> "You don't have access to that."
        ErrorCode.UNKNOWN -> "Something went wrong. Try again."
    }
}
