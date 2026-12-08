package app.sparebirds.ui.gallery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import app.sparebirds.core.Fmt
import app.sparebirds.data.Applicant
import app.sparebirds.data.CommunityPost
import app.sparebirds.data.Earnings
import app.sparebirds.data.HistoryRow
import app.sparebirds.data.HistorySlot
import app.sparebirds.data.IdOnly
import app.sparebirds.data.LikeRow
import app.sparebirds.data.MyApplication
import app.sparebirds.data.NearbySlot
import app.sparebirds.data.PosterInfo
import app.sparebirds.data.Preferences
import app.sparebirds.data.Profile
import app.sparebirds.data.ProfileLite
import app.sparebirds.data.ProfileStats
import app.sparebirds.data.SavedWorker
import app.sparebirds.data.SlotCounts
import app.sparebirds.data.SlotDetail
import app.sparebirds.data.SlotRow
import app.sparebirds.design.SpareBirdsColors
import app.sparebirds.ui.auth.AuthScreen
import app.sparebirds.ui.auth.AuthUiState
import app.sparebirds.ui.auth.GateSheetContent
import app.sparebirds.ui.auth.NoAuthActions
import app.sparebirds.ui.community.CommunityScreen
import app.sparebirds.ui.community.CommunityUiState
import app.sparebirds.ui.explore.ExploreCard
import app.sparebirds.ui.explore.ExploreScreen
import app.sparebirds.ui.explore.ExploreUiState
import app.sparebirds.ui.explore.ExploreViewModel
import app.sparebirds.ui.gate.GateReason
import app.sparebirds.ui.gate.GateRequest
import app.sparebirds.ui.gate.GateSlot
import app.sparebirds.ui.myslots.MySlotsScreen
import app.sparebirds.ui.myslots.MySlotsUiState
import app.sparebirds.ui.myslots.PostedDetailScreen
import app.sparebirds.ui.myslots.PostedDetailUiState
import app.sparebirds.ui.nav.Tab
import app.sparebirds.ui.nav.TabBar
import app.sparebirds.ui.post.PostScreen
import app.sparebirds.ui.post.PostUiState
import app.sparebirds.ui.prefs.PrefsScreen
import app.sparebirds.ui.prefs.PrefsUiState
import app.sparebirds.ui.profile.BusinessNumbers
import app.sparebirds.ui.profile.ProfileScreen
import app.sparebirds.ui.profile.ProfileUiState
import app.sparebirds.ui.profile.WeekBar
import app.sparebirds.ui.slot.SlotDetailScreen
import app.sparebirds.ui.slot.SlotDetailUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** Synthetic sample data (no real people or businesses) for design review in debug builds. */
private object Sample {
    private val sat: LocalDate = Fmt.today().with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
    fun at(d: LocalDate, h: Int, m: Int = 0): String = ZonedDateTime.of(d, LocalTime.of(h, m), Fmt.IST).toOffsetDateTime().toString()
    val satD = sat
    val sun = sat.plusDays(1)
    val wedNext = sat.plusDays(4)
    val thuPast = Fmt.today().minusDays(3)

    fun nearby(id: String, title: String, cat: String, d: LocalDate, h1: Int, h2: Int, pay: Int, poster: String, biz: Boolean, dist: Int?, area: String?, remote: Boolean = false, verified: Boolean = true) =
        NearbySlot(id, "p-$poster", poster, biz, verified, title, cat, at(d, h1), at(d, h2), remote, area, "Bengaluru", pay, 4, 1, "instant", "anyone_verified", "open", dist, false)

    val prefs = Preferences("nearby", 5, listOf("events", "promo", "tuition", "remote"), "002000002000002111110", 0, true)

    val cards = listOf(
        nearby("s1", "Pamphlet distribution for a café launch", "promo", satD, 10, 14, 600, "Brew & Bun", true, 1800, "Forum Mall signal"),
        nearby("s2", "Maths tuition trial, Class 8", "tuition", satD, 17, 19, 500, "Meera I.", false, 2400, "HSR Layout"),
        nearby("s3", "Test a food app's checkout", "remote", satD, 19, 22, 900, "Tiffinly", true, null, null, remote = true),
    ).let { list -> list + (4..14).map { list[it % 3].copy(id = "s$it") } }

    val explore = ExploreUiState(
        loading = false, cards = cards.map { ExploreCard(it, ExploreViewModel.why(it, prefs).let { w -> listOf("Saturday morning, near you", "Poster pays on time, 23 of 23 slots").takeIf { _ -> it.id == "s1" } ?: w }) },
        filterLabel = "5 km · Weekend", isGuest = true,
    )

    val gate = GateRequest(GateReason.BOOK, GateSlot("Pamphlet distribution", "promo", at(satD, 10), at(satD, 14), "Brew & Bun · ₹600"))

    val post = PostUiState(
        title = "Help me run a stall at the flea market", category = "events", date = sun, from = LocalTime.of(8, 0), to = LocalTime.of(13, 0),
        seats = 3, pay = "750", lat = 12.9352, lng = 77.6245, area = "Jyoti Nivas grounds",
    )

    private fun row(id: String, title: String, cat: String, d: LocalDate, h1: Int, h2: Int, pay: Int, poster: String, remote: Boolean = false, status: String = "open") =
        SlotRow(id, "p", title, cat, at(d, h1), at(d, h2), remote, null, "Bengaluru", pay, 3, "instant", "anyone_verified", status, ProfileLite(null, poster))

    val mySlots = MySlotsUiState(
        loading = false, guest = false, counts = SlotCounts(3, 2, 5, false), view = 0, unread = 2,
        applied = listOf(
            MyApplication("a1", "confirmed", 2, null, slot = row("m1", "Pamphlet distribution", "promo", satD, 10, 14, 600, "Brew & Bun")),
            MyApplication("a2", "applied", slot = row("m2", "Test app checkout", "remote", satD, 19, 22, 900, "Tiffinly", remote = true)),
            MyApplication("a3", "confirmed", 1, slot = row("m3", "Class 8 maths trial", "tuition", wedNext, 17, 19, 500, "Meera I.")),
            MyApplication("a4", "declined", slot = row("m4", "Wedding guest desk", "events", wedNext.plusDays(1), 16, 22, 1200, "Shubh Events", status = "full")),
        ),
    )

    val community = CommunityUiState(
        loading = false, me = "me",
        posts = listOf(
            CommunityPost("c1", "u1", "story", "I paid my semester fee with 14 weekends of event gigs", "Turn up 15 minutes early, every time. Posters notice.",
                author = ProfileLite("u1", "Rohan K.", homeArea = "31 slots · 100% show-up"), likes = List(212) { LikeRow("x$it") }, replies = List(38) { IdOnly("r$it") }),
            CommunityPost("c2", "u2", "shoutout", "6 people saved our Saturday reception", null,
                author = ProfileLite("u2", "Shubh Events", isBusiness = true, homeArea = "HSR Layout"),
                linked = SlotRow("l1", "u2", "Hiring again", "events", at(satD, 16), at(satD, 22), false, "HSR Layout", "Bengaluru", 1200, 2),
                likes = List(41) { LikeRow("y$it") }, replies = List(6) { IdOnly("q$it") }),
            CommunityPost("c3", "u3", "question", "What's a fair rate for a Class 10 science tuition slot?", null,
                author = ProfileLite("u3", "Ayesha M.", homeArea = "Weekends · posts tuition too"), likes = List(14) { LikeRow("z$it") }, replies = List(9) { IdOnly("w$it") }),
        ),
    )

    val person = ProfileUiState(
        loading = false, guest = false,
        profile = Profile("me", "Pooja N.", homeArea = "Koramangala", city = "Bengaluru", idVerified = true, createdAt = "2026-07-04T10:00:00+00:00"),
        stats = ProfileStats(42, 1, 0, 98.0, 4.8, 37, 5),
        month = Earnings(8450, 11, 900, 2250, 1500),
        weeks = listOf(WeekBar("Nov 3", 1860, false), WeekBar("Nov 10", 2460, false), WeekBar("Nov 17", 1440, false), WeekBar("This wk", 2160, true)),
        history = listOf("events", "promo", "remote", "events", "tuition", "events", "promo", "events", "remote", "promo").mapIndexed { i, c ->
            HistoryRow(if (i == 5) "no_show" else "completed", slot = HistorySlot(c, at(Fmt.today().minusDays(3L + i * 4), 10)))
        },
        prefsLabel = "5 km + remote · weekends",
    )

    val business = ProfileUiState(
        loading = false, guest = false,
        profile = Profile("biz", "Brew & Bun Café", isBusiness = true, businessName = "Brew & Bun Café", homeArea = "Koramangala", idVerified = true),
        stats = ProfileStats(slotsPosted = 23, ratingAvg = 4.8, ratingCount = 19),
        biz = BusinessNumbers(14400, 6, 24, 100, 2),
        regulars = listOf("Rohan K.", "Ayesha M.", "Pooja N.", "Vikram S.", "Meera I.", "Arjun P.", "Divya R.", "Kabir T.", "Sana Q.").mapIndexed { i, n -> SavedWorker("w$i", ProfileLite("w$i", n)) },
    )

    val detail = SlotDetail(
        "s1", "p-bb", "Pamphlet distribution for a café launch", "Hand out launch pamphlets at the signal and the mall entrance. Pamphlets and a T-shirt provided.",
        "promo", at(satD, 10), at(satD, 14), false, "Forum Mall signal, Koramangala", "Bengaluru", 600, 4, 1,
        poster = PosterInfo("p-bb", "Brew & Bun", true, true),
    )

    private fun applicant(id: String, name: String, status: String, seat: Int? = null, note: String? = null) =
        Applicant(id, status, seat, null, note, applicant = ProfileLite(id, name, idVerified = true), applicantId = id)

    val posted = PostedDetailUiState(
        loading = false,
        slot = detail.copy(id = "p1", title = "Help me run a stall at the flea market", category = "events", startsAt = at(sun, 8), endsAt = at(sun, 13), payPerPerson = 750, seats = 3, seatsTaken = 2, isMine = true, areaText = "Jyoti Nivas grounds"),
        applicants = listOf(
            applicant("u1", "Rohan K.", "applied", note = "Done 6 flea markets, can bring a table."),
            applicant("u3", "Ayesha M.", "applied"),
            applicant("u5", "Vikram S.", "confirmed", 1),
            applicant("u6", "Meera I.", "confirmed", 2),
        ),
        stats = mapOf("u1" to ProfileStats(31, 0, 0, 100.0, 4.9), "u3" to ProfileStats(12, 1, 0, 92.0, 4.6), "u5" to ProfileStats(8, 0, 0, 100.0), "u6" to ProfileStats(3, 0, 1, 75.0)),
        live = true,
    )

}

@Composable
private fun WithTabs(tab: Tab, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) { content() }
        TabBar(tab, {})
    }
}

@Composable
private fun GateDemo() {
    WithTabs(Tab.Explore) {
        ExploreScreen(Sample.explore, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
    ModalBottomSheet(
        onDismissRequest = {}, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = SpareBirdsColors.surface,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(40.dp, 5.dp).background(SpareBirdsColors.line2, RoundedCornerShape(5.dp))) },
    ) {
        GateSheetContent(Sample.gate, AuthUiState(), NoAuthActions, {})
    }
}

object DebugGallery {
    val entries: List<GalleryEntry> = listOf(
        GalleryEntry("1 · Sign up / log in (business ticked)") {
            AuthScreen(AuthUiState(phone = "9845012345", isBusiness = true, businessName = "Brew & Bun Café"), NoAuthActions, {})
        },
        GalleryEntry("2 · Preferences") {
            PrefsScreen(PrefsUiState(prefs = Sample.prefs, place = "Koramangala"), true, {}, {}, {}, { _, _ -> }, {}, {}, {})
        },
        GalleryEntry("2b · Preferences, work types") {
            PrefsScreen(PrefsUiState(prefs = Sample.prefs.copy(categories = listOf("events", "promo"), minPay = 500), page = 1, place = "Koramangala"), true, {}, {}, {}, { _, _ -> }, {}, {}, {})
        },
        GalleryEntry("3 · Explore as a guest") { WithTabs(Tab.Explore) { ExploreScreen(Sample.explore, {}, {}, {}, {}, {}, {}, {}, {}, {}) } },
        GalleryEntry("4 · Sign-in gate") { GateDemo() },
        GalleryEntry("5 · Post a slot") { PostScreen(Sample.post, {}, {}, {}, {}, {}, {}, {}) },
        GalleryEntry("6 · My nest (Going)") { WithTabs(Tab.MySlots) { MySlotsScreen(Sample.mySlots, {}, {}, {}, {}, {}, {}, {}, {}, {}) } },
        GalleryEntry("6b · Posted detail") { PostedDetailScreen(Sample.posted, {}, {}, {}, {}, { _, _ -> }, {}, { _, _ -> }, {}, {}) },
        GalleryEntry("7 · Community") { WithTabs(Tab.Community) { CommunityScreen(Sample.community, {}, {}, {}, {}, {}, {}, {}) } },
        GalleryEntry("8 · Profile (person)") { WithTabs(Tab.Profile) { ProfileScreen(Sample.person, {}, {}, {}, {}, {}, {}, {}, {}) } },
        GalleryEntry("9 · Profile (business)") { WithTabs(Tab.Profile) { ProfileScreen(Sample.business, {}, {}, {}, {}, {}, {}, {}, {}) } },
        GalleryEntry("Slot detail (guest)") { SlotDetailScreen(SlotDetailUiState(loading = false, slot = Sample.detail), {}, {}, {}, {}, {}, {}) },
    )
}
