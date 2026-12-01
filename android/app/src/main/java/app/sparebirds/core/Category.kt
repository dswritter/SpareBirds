package app.sparebirds.core

import app.sparebirds.design.SlotCategory

/** DB enum value <-> design token category. */
fun categoryOf(dbValue: String?): SlotCategory = when (dbValue) {
    "events" -> SlotCategory.EVENTS
    "promo" -> SlotCategory.PROMO
    "tuition" -> SlotCategory.TUITION
    else -> SlotCategory.REMOTE
}

val SlotCategory.dbValue: String
    get() = when (this) {
        SlotCategory.EVENTS -> "events"
        SlotCategory.PROMO -> "promo"
        SlotCategory.TUITION -> "tuition"
        SlotCategory.REMOTE -> "remote"
    }

/** Short chip label used on Post ("Promo" rather than "Promo & errands"). */
val SlotCategory.shortLabel: String
    get() = when (this) {
        SlotCategory.EVENTS -> "Events"
        SlotCategory.PROMO -> "Promo"
        SlotCategory.TUITION -> "Tuition"
        SlotCategory.REMOTE -> "Remote"
    }
