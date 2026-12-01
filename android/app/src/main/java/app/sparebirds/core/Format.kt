package app.sparebirds.core

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Times are stored in UTC and always shown in IST. Money is whole rupees, en-IN. */
object Fmt {
    val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    private val enIN: Locale = Locale.forLanguageTag("en-IN")

    private val rupee: NumberFormat = NumberFormat.getCurrencyInstance(enIN).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private val number: NumberFormat = NumberFormat.getIntegerInstance(enIN)

    fun money(rupees: Int): String = rupee.format(rupees)
    fun number(n: Int): String = number.format(n)

    fun parse(ts: String): Instant = OffsetDateTime.parse(ts).toInstant()
    fun ist(ts: String): ZonedDateTime = parse(ts).atZone(IST)
    fun ist(i: Instant): ZonedDateTime = i.atZone(IST)

    private val dayShort = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    private val dayDate = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)
    private val dateLong = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val monthYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
    private val month = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
    private val monthDay = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

    private fun hour(t: ZonedDateTime, withMeridiem: Boolean): String {
        val h12 = (t.hour % 12).let { if (it == 0) 12 else it }
        val mm = if (t.minute == 0) "" else ":%02d".format(t.minute)
        val ap = if (t.hour < 12) "AM" else "PM"
        return if (withMeridiem) "$h12$mm $ap" else "$h12$mm"
    }

    /** "10 AM–2 PM" (or "7–10 PM" when both share a meridiem). */
    fun timeRange(start: ZonedDateTime, end: ZonedDateTime): String {
        val same = (start.hour < 12) == (end.hour < 12)
        return if (same) "${hour(start, false)}–${hour(end, true)}" else "${hour(start, true)}–${hour(end, true)}"
    }

    /** Compact board text: "10–2" for mornings, "4–10 PM" once the slot starts after noon. */
    fun timeRangeCompact(start: ZonedDateTime, end: ZonedDateTime): String {
        val afterNoon = start.hour >= 12
        return if (afterNoon) "${hour(start, false)}–${hour(end, true)}" else "${hour(start, false)}–${hour(end, false)}"
    }

    /** Board: "SAT 10 AM–2 PM". */
    fun board(startsAt: String, endsAt: String): String {
        val s = ist(startsAt); val e = ist(endsAt)
        return "${s.format(dayShort).uppercase()} ${timeRange(s, e)}"
    }

    /** Small board: "SAT 10–2". */
    fun boardSmall(startsAt: String, endsAt: String): String {
        val s = ist(startsAt); val e = ist(endsAt)
        return "${s.format(dayShort).uppercase()} ${timeRangeCompact(s, e)}"
    }

    fun timeOnly(startsAt: String, endsAt: String): String = timeRange(ist(startsAt), ist(endsAt))
    fun dayShort(ts: String): String = ist(ts).format(dayShort).uppercase()
    fun dayDate(ts: String): String = ist(ts).format(dayDate)
    fun dateLong(ts: String): String = ist(ts).format(dateLong)
    fun dateLong(d: LocalDate): String = d.format(dateLong)
    fun monthYear(ts: String): String = ist(ts).format(monthYear)
    fun monthName(d: LocalDate): String = d.format(month)
    fun monthDay(d: LocalDate): String = d.format(monthDay)
    fun clock(t: ZonedDateTime): String = hour(t, true)

    fun today(): LocalDate = LocalDate.now(IST)

    /** "Today", "Tomorrow", "This Saturday", "Next Tuesday" or "Sat 14 Dec". */
    fun relativeDay(ts: String, now: LocalDate = today()): String {
        val d = ist(ts).toLocalDate()
        val days = java.time.temporal.ChronoUnit.DAYS.between(now, d)
        val name = d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
        val endOfWeek = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        return when {
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            !d.isAfter(endOfWeek) && days > 0 -> "This $name"
            days in 2..13 -> "Next $name"
            else -> d.format(dateLong)
        }
    }

    /** IST part of day for the availability grid: 0 morning (<12), 1 afternoon (<17), 2 evening. */
    fun partOfDay(t: ZonedDateTime): Int = when {
        t.hour < 12 -> 0
        t.hour < 17 -> 1
        else -> 2
    }

    fun distance(meters: Int?): String? = when {
        meters == null -> null
        meters < 1000 -> "${(meters / 50) * 50 + 50} m"
        meters < 10_000 -> "%.1f km".format(Locale.ENGLISH, meters / 1000.0)
        else -> "${meters / 1000} km"
    }

    fun initials(name: String): String =
        name.split(' ', '&', '.').filter { it.isNotBlank() && it.first().isLetter() }
            .take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

    /** "98450 12345" from 10 digits. */
    fun phoneDisplay(digits: String): String =
        if (digits.length > 5) digits.substring(0, 5) + " " + digits.substring(5) else digits
}
