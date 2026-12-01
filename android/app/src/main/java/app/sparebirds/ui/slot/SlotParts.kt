package app.sparebirds.ui.slot

import app.sparebirds.data.AppStatus
import app.sparebirds.ui.components.TagKind

/** Applicant-side status → tag copy. */
fun applicationTag(status: String, waitlistPos: Int? = null): Pair<String, TagKind> = when (status) {
    AppStatus.CONFIRMED -> "Booked" to TagKind.Ok
    AppStatus.APPLIED -> "Waiting" to TagKind.Warn
    AppStatus.WAITLISTED -> ("Waitlist" + (waitlistPos?.let { " #$it" } ?: "")) to TagKind.Warn
    AppStatus.DECLINED -> "Not picked" to TagKind.Muted
    AppStatus.WITHDRAWN -> "Cancelled" to TagKind.Muted
    AppStatus.LATE_CANCEL -> "Late cancel" to TagKind.Bad
    AppStatus.COMPLETED -> "Done" to TagKind.Ok
    AppStatus.NO_SHOW -> "Missed" to TagKind.Bad
    else -> status to TagKind.Muted
}

fun policyCopy(policy: String): String = when (policy) {
    "women_only" -> "Women only"
    "saved_only" -> "Saved workers only"
    else -> "Anyone verified"
}

fun slotStatusTag(status: String): Pair<String, TagKind>? = when (status) {
    "full" -> "Full" to TagKind.Warn
    "locked" -> "Lineup locked" to TagKind.Muted
    "completed" -> "Completed" to TagKind.Ok
    "cancelled" -> "Cancelled" to TagKind.Bad
    "draft" -> "Draft" to TagKind.Muted
    else -> null
}
