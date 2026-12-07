// RPC functions raise SQLSTATE P0001 with a stable code as the message.
// Never show the raw message: map the code to copy.
export const ERROR_COPY: Record<string, string> = {
  AUTH_REQUIRED: "Please sign in to do that.",
  LOCATION_REQUIRED: "Add a location for this slot, or mark it as remote.",
  INVALID_LOCATION: "That location doesn't look right. Check the latitude and longitude.",
  SLOT_NOT_FOUND: "This slot isn't available any more.",
  SLOT_CLOSED: "This slot is closed to new bookings.",
  SLOT_FULL: "All seats are taken. Free a seat before confirming someone else.",
  SLOT_STARTS_TOO_SOON: "A slot has to start at least 30 minutes from now.",
  SLOT_NOT_STARTED: "You can mark attendance once the slot has started.",
  OWN_SLOT: "This is your own slot, so you can't book it.",
  BUSINESS_CANNOT_APPLY: "Business accounts can't book slots.",
  POLICY_WOMEN_ONLY: "This slot is open to women only.",
  POLICY_SAVED_ONLY: "This poster only takes people they've saved as regulars.",
  POLICY_VERIFIED_ONLY: "Verify your phone or email to book this slot.",
  ALREADY_APPLIED: "You've already booked or applied to this slot.",
  CANNOT_REAPPLY: "You can't apply to this slot again.",
  CANNOT_WITHDRAW: "This booking can't be cancelled any more.",
  APPLICATION_NOT_FOUND: "We couldn't find that application.",
  INVALID_STATE: "That's already been handled. Refresh to see the latest.",
  ATTENDANCE_LOCKED: "Attendance for this slot is locked now.",
  REVIEW_NOT_ALLOWED: "You can only review people from a completed slot together.",
  MESSAGE_EMPTY: "Write a message first.",
  MESSAGE_TOO_LONG: "Keep messages under 1,000 characters.",
  THREAD_CLOSED: "This conversation is closed because the booking ended.",
  RATE_LIMITED: "You're sending messages too fast. Wait a moment.",
  BACKEND_NOT_CONFIGURED: "The backend isn't configured yet.",
};

const GENERIC = "Something went wrong. Please try again.";

export type ActionResult<T = undefined> =
  | { ok: true; data?: T }
  | { ok: false; code: string; message: string };

type PgLikeError = { message?: string; code?: string; details?: string | null } | null | undefined;

/** Extracts our machine code from a PostgREST / auth error, or a generic code. */
export function errorCode(err: PgLikeError): string {
  if (!err) return "UNKNOWN";
  const msg = (err.message ?? "").trim();
  if (msg in ERROR_COPY) return msg;
  // RLS denials / missing grants for a guest should open the sign-in gate.
  if (err.code === "42501" || /JWT|permission denied/i.test(msg)) return "AUTH_REQUIRED";
  if (err.code === "23514") return "CHECK_FAILED";
  return "UNKNOWN";
}

export function friendly(code: string) {
  if (code === "CHECK_FAILED") return "Some details are out of range. Check the form and try again.";
  return ERROR_COPY[code] ?? GENERIC;
}

export function fail(err: PgLikeError | string): { ok: false; code: string; message: string } {
  const code = typeof err === "string" ? err : errorCode(err);
  return { ok: false, code, message: friendly(code) };
}

/** Auth (GoTrue) errors → copy. */
export function authErrorCopy(message: string | undefined) {
  const m = (message ?? "").toLowerCase();
  if (m.includes("expired") || m.includes("invalid") || m.includes("token")) return "That code didn't work. Check it or send a new one.";
  if (m.includes("rate") || m.includes("too many") || m.includes("security purposes"))
    return "Too many tries. Wait a minute and send a new code.";
  if (m.includes("phone")) return "Enter a valid 10-digit Indian mobile number.";
  if (m.includes("email")) return "Enter a valid email address.";
  if (m.includes("provider") && m.includes("not enabled")) return "That sign-in method isn't switched on yet.";
  return "We couldn't sign you in. Please try again.";
}
