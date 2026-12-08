package app.sparebirds.ui.myslots

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.data.AppStatus
import app.sparebirds.data.NotificationRow
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.EmptyState
import app.sparebirds.ui.components.IconTap
import app.sparebirds.ui.components.Muted
import app.sparebirds.ui.components.Notice
import app.sparebirds.ui.components.SectionLabel
import app.sparebirds.ui.components.Segmented
import app.sparebirds.ui.components.Tag
import app.sparebirds.ui.components.TagKind
import app.sparebirds.ui.components.cardShadow
import app.sparebirds.ui.slot.applicationTag
import app.sparebirds.ui.slot.slotStatusTag
import app.sparebirds.ui.theme.SlotIcons
import java.time.DayOfWeek
import java.time.Instant
import java.time.temporal.TemporalAdjusters

/** One row in either list (`.m-slot`). */
data class MineRow(
    val id: String,
    val startsAt: String,
    val endsAt: String,
    val category: String,
    val title: String,
    val sub: String,
    val tag: Pair<String, TagKind>?,
    val faded: Boolean,
    val isPosted: Boolean,
)

@Composable
fun MySlotsRoute(onOpenSlot: (String) -> Unit, onOpenPosted: (String) -> Unit, onSignIn: () -> Unit, onExplore: () -> Unit, onPost: () -> Unit, vm: MySlotsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    MySlotsScreen(state, vm::setView, { r -> if (r.isPosted) onOpenPosted(r.id) else onOpenSlot(r.id) }, onOpenSlot, onSignIn, onExplore, onPost, vm::openNotifications, vm::closeNotifications, vm::load)
}

@Composable
fun MySlotsScreen(
    state: MySlotsUiState,
    onView: (Int) -> Unit,
    onOpen: (MineRow) -> Unit,
    onOpenSlot: (String) -> Unit,
    onSignIn: () -> Unit,
    onExplore: () -> Unit,
    onPost: () -> Unit,
    onBell: () -> Unit,
    onCloseNotifications: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("My nest", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 22.sp)
            if (!state.guest) Box {
                IconTap(SlotIcons.bell, if (state.unread > 0) "Notifications, ${state.unread} new" else "Notifications", onBell, tint = C.ink2)
                if (state.unread > 0) Box(Modifier.align(Alignment.TopEnd).offset((-10).dp, 10.dp).size(9.dp).background(C.bad, CircleShape))
            }
        }
        when {
            state.guest -> Box(Modifier.padding(20.dp)) {
                EmptyState("Your nest lives here", "Sign in to see slots you're going to and the ones you're hosting.", icon = SlotIcons.cal, action = "Sign in" to onSignIn)
            }
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.board) }
            state.error != null -> Box(Modifier.padding(20.dp)) { EmptyState("Couldn't load your slots", state.error, icon = SlotIcons.alert, action = "Try again" to onRetry) }
            else -> Content(state, onView, onOpen, onOpenSlot, onExplore, onPost)
        }
    }
    state.notifications?.let { NotificationsSheet(it, onCloseNotifications, onOpenSlot) }
}

@Composable
private fun Content(state: MySlotsUiState, onView: (Int) -> Unit, onOpen: (MineRow) -> Unit, onOpenSlot: (String) -> Unit, onExplore: () -> Unit, onPost: () -> Unit) {
    val posted = state.showingPosted
    val rows = if (posted) postedRows(state) else appliedRows(state)
    val groups = group(rows)
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (state.showToggle) item {
            Segmented(
                listOf("Going", "Hosting"), if (posted) 1 else 0, onView,
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
                badges = listOf(state.counts.appliedUpcoming, state.counts.postedUpcoming), groupLabel = "View",
            )
        }
        // Each view hints at the other.
        item {
            val c = state.counts
            when {
                !posted && c.newApplicants > 0 ->
                    Notice("${c.newApplicants} new ${if (c.newApplicants == 1) "applicant" else "applicants"} on slots you're hosting.", Modifier.padding(bottom = 12.dp), icon = SlotIcons.users, action = "Review" to { onView(1) })
                posted && !state.isBusiness && c.appliedUpcoming > 0 ->
                    Notice("You're going to ${c.appliedUpcoming} upcoming ${if (c.appliedUpcoming == 1) "slot" else "slots"}.", Modifier.padding(bottom = 12.dp), icon = SlotIcons.cal, action = "View" to { onView(0) })
                else -> Spacer(Modifier.height(4.dp))
            }
        }
        if (rows.isEmpty()) item {
            if (posted) EmptyState("Not hosting anything yet", "Need a hand for a few hours? Post a slot and people nearby can book it.", icon = SlotIcons.plusThin, action = "Post a slot" to onPost)
            else EmptyState("Not going to anything yet", "Swipe through Explore and book a slot that fits your free time.", icon = SlotIcons.compass, action = "Explore slots" to onExplore)
        }
        groups.forEach { (label, list) ->
            item(key = "h-$label") { SectionLabel(label, Modifier.padding(top = 10.dp, bottom = 8.dp)) }
            items(list, key = { it.id + it.isPosted }) { MineRowItem(it, onOpen) }
        }
        if (!posted && state.saved.isNotEmpty()) {
            item { SectionLabel("Saved", Modifier.padding(top = 10.dp, bottom = 8.dp)) }
            items(state.saved, key = { "s-" + it.id }) { d ->
                MineRowItem(MineRow(d.id, d.startsAt, d.endsAt, d.category, d.title, "${d.poster?.displayName ?: ""} · ${Fmt.money(d.payPerPerson)}", "Saved" to TagKind.Biz, false, false)) { onOpenSlot(d.id) }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

private fun appliedRows(s: MySlotsUiState): List<MineRow> = s.applied.map { a ->
    val slot = a.slot
    MineRow(
        slot.id, slot.startsAt, slot.endsAt, slot.category, slot.title,
        listOfNotNull(slot.poster?.displayName, Fmt.money(slot.payPerPerson), if (slot.isRemote) "remote" else null).joinToString(" · "),
        applicationTag(a.status, a.waitlistPos), a.status in setOf(AppStatus.DECLINED, AppStatus.WITHDRAWN), false,
    )
}

private fun postedRows(s: MySlotsUiState): List<MineRow> = s.posted.map { p ->
    val apps = p.applications.orEmpty()
    val confirmed = apps.count { it.status == AppStatus.CONFIRMED || it.status == AppStatus.COMPLETED }
    val waiting = apps.count { it.status == AppStatus.APPLIED }
    val tag = slotStatusTag(p.status) ?: if (waiting > 0) "$waiting new" to TagKind.Warn else "$confirmed of ${p.seats}" to TagKind.Ok
    MineRow(p.id, p.startsAt, p.endsAt, p.category, p.title, "${Fmt.money(p.payPerPerson)} each · $confirmed of ${p.seats} filled", tag, p.status == "cancelled", true)
}

/** This week / This weekend / Next week / Later, then Earlier for past slots. */
private fun group(rows: List<MineRow>): List<Pair<String, List<MineRow>>> {
    val now = Instant.now()
    val today = Fmt.today()
    val endThisWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val endNextWeek = endThisWeek.plusWeeks(1)
    val (upcoming, past) = rows.partition { Fmt.parse(it.endsAt).isAfter(now) }
    val labelled = upcoming.sortedBy { it.startsAt }.groupBy { r ->
        val d = Fmt.ist(r.startsAt).toLocalDate()
        when {
            !d.isAfter(endThisWeek) -> if (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) "This weekend" else "This week"
            !d.isAfter(endNextWeek) -> "Next week"
            else -> "Later"
        }
    }.toList()
    return labelled + listOfNotNull(past.sortedByDescending { it.startsAt }.take(10).takeIf { it.isNotEmpty() }?.let { "Earlier" to it })
}

@Composable
fun MineRowItem(r: MineRow, onOpen: (MineRow) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).alpha(if (r.faded) 0.6f else 1f)
            .cardShadow(shape).background(C.surface, shape).clip(shape)
            .clickable(role = Role.Button, onClick = { onOpen(r) }).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(112.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(Fmt.dayDate(r.startsAt).uppercase(), color = C.ink3, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.04.em)
            Board(Fmt.timeOnly(r.startsAt, r.endsAt), categoryOf(r.category), scale = BoardScale.Sm)
        }
        Column(Modifier.weight(1f)) {
            Text(r.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(r.sub, color = C.ink3, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        r.tag?.let { (t, k) -> Tag(t, k, icon = if (k == TagKind.Ok && t == "Booked") SlotIcons.check else null) }
    }
}

private fun notificationCopy(kind: String): String = when (kind) {
    "booking_confirmed" -> "You're booked in"
    "application_received" -> "Someone booked or applied to your slot"
    "application_confirmed" -> "The poster confirmed you"
    "application_declined" -> "The poster passed this time"
    "waitlist_promoted" -> "A seat opened up. You're in"
    "slot_reminder" -> "Reminder: your slot starts soon"
    "slot_cancelled" -> "A slot you booked was cancelled"
    "slot_completed" -> "Marked complete. Nice work"
    "review_received" -> "You got a new review"
    else -> "Update"
}

@Composable
private fun NotificationsSheet(list: List<NotificationRow>, onDismiss: () -> Unit, onOpenSlot: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.surface) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            Text("Notifications", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(bottom = 8.dp))
            if (list.isEmpty()) Muted("Nothing yet. Booking updates show up here and on WhatsApp.", size = 14f)
            list.forEach { n ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = n.slotId != null, role = Role.Button) { n.slotId?.let { onDismiss(); onOpenSlot(it) } }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(8.dp).background(if (n.readAt == null) C.board else Color.Transparent, CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text(notificationCopy(n.kind), fontSize = 15.sp, fontWeight = if (n.readAt == null) FontWeight.SemiBold else FontWeight.Normal)
                        Muted(Fmt.dateLong(n.createdAt) + " · " + Fmt.clock(Fmt.ist(n.createdAt)))
                    }
                }
            }
        }
    }
}
