import Foundation
import Supabase

/// Every RPC raises SQLSTATE P0001 with a stable code as the message. We map codes to copy and never
/// show the raw server message.
enum ServerCode: String, CaseIterable, Sendable {
    case authRequired = "AUTH_REQUIRED"
    case locationRequired = "LOCATION_REQUIRED"
    case invalidLocation = "INVALID_LOCATION"
    case slotNotFound = "SLOT_NOT_FOUND"
    case slotClosed = "SLOT_CLOSED"
    case slotFull = "SLOT_FULL"
    case slotStartsTooSoon = "SLOT_STARTS_TOO_SOON"
    case slotNotStarted = "SLOT_NOT_STARTED"
    case ownSlot = "OWN_SLOT"
    case businessCannotApply = "BUSINESS_CANNOT_APPLY"
    case policyWomenOnly = "POLICY_WOMEN_ONLY"
    case policySavedOnly = "POLICY_SAVED_ONLY"
    case policyVerifiedOnly = "POLICY_VERIFIED_ONLY"
    case alreadyApplied = "ALREADY_APPLIED"
    case cannotReapply = "CANNOT_REAPPLY"
    case cannotWithdraw = "CANNOT_WITHDRAW"
    case applicationNotFound = "APPLICATION_NOT_FOUND"
    case invalidState = "INVALID_STATE"
    case attendanceLocked = "ATTENDANCE_LOCKED"
    case reviewNotAllowed = "REVIEW_NOT_ALLOWED"

    var copy: String {
        switch self {
        case .authRequired: "Sign in to do that."
        case .locationRequired: "We need a location for this. Allow location, pick a city, or choose remote."
        case .invalidLocation: "That location doesn't look right. Try picking it again."
        case .slotNotFound: "This slot isn't available any more."
        case .slotClosed: "This slot has closed for bookings."
        case .slotFull: "All seats are taken. Try another slot."
        case .slotStartsTooSoon: "A slot has to start at least 30 minutes from now."
        case .slotNotStarted: "You can mark attendance once the slot has started."
        case .ownSlot: "This is your own slot."
        case .businessCannotApply: "Business accounts can't book slots."
        case .policyWomenOnly: "This slot is for women only."
        case .policySavedOnly: "This poster only takes people they've saved."
        case .policyVerifiedOnly: "Verify your ID to book this slot."
        case .alreadyApplied: "You've already booked or applied to this slot."
        case .cannotReapply: "You can't apply to this slot again."
        case .cannotWithdraw: "This booking can't be cancelled now."
        case .applicationNotFound: "We couldn't find that booking."
        case .invalidState: "That can't be done right now. Pull to refresh."
        case .attendanceLocked: "Attendance for this slot is locked."
        case .reviewNotAllowed: "You can review only after a completed slot together."
        }
    }
}

enum AppError: Error, Equatable, Sendable, LocalizedError {
    case server(ServerCode)
    case notConfigured
    case network
    case auth(String)
    case unknown

    var errorDescription: String? { message }

    var message: String {
        switch self {
        case .server(let code): code.copy
        case .notConfigured: "Backend not configured. Add ios/Config/Secrets.xcconfig and rebuild."
        case .network: "You seem to be offline. Check your connection and try again."
        case .auth(let m): m
        case .unknown: "Something went wrong. Please try again."
        }
    }

    var isAuthRequired: Bool { self == .server(.authRequired) }

    /// Maps anything thrown by supabase-swift to app copy.
    static func from(_ error: Error) -> AppError {
        if let e = error as? AppError { return e }
        if let pg = error as? PostgrestError {
            if let code = ServerCode(rawValue: pg.message.trimmingCharacters(in: .whitespaces)) {
                return .server(code)
            }
            // RLS denial or missing JWT for a guest (42501 insufficient_privilege, PGRST301 JWT).
            if pg.code == "42501" || pg.code == "PGRST301" || pg.code == "PGRST302" {
                return .server(.authRequired)
            }
            return .unknown
        }
        if let auth = error as? AuthError {
            return .auth(authCopy(auth))
        }
        if let url = error as? URLError {
            switch url.code {
            case .notConnectedToInternet, .networkConnectionLost, .timedOut, .cannotFindHost, .cannotConnectToHost:
                return .network
            default: return .unknown
            }
        }
        return .unknown
    }

    private static func authCopy(_ e: AuthError) -> String {
        let code = e.errorCode.rawValue
        switch code {
        case "otp_expired": return "That code has expired. Ask for a new one."
        case "invalid_credentials", "otp_disabled": return "That code didn't match. Check it and try again."
        case "over_sms_send_rate_limit", "over_request_rate_limit": return "Too many tries. Wait a minute and try again."
        case "phone_provider_disabled", "sms_send_failed": return "We couldn't send the code right now. Try again soon."
        case "session_not_found", "session_expired", "refresh_token_not_found": return "Your session ended. Please sign in again."
        default: return "We couldn't sign you in. Please try again."
        }
    }
}
