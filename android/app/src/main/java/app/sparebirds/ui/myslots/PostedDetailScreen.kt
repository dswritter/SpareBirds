package app.sparebirds.ui.myslots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.data.Applicant
import app.sparebirds.data.AppStatus
import app.sparebirds.data.ProfileLite
import app.sparebirds.data.ProfileStats
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Avatar
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.BtnStyle
import app.sparebirds.ui.components.EmptyState
import app.sparebirds.ui.components.IconTap
import app.sparebirds.ui.components.MetaItem
import app.sparebirds.ui.components.Muted
import app.sparebirds.ui.components.Segmented
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.Tag
import app.sparebirds.ui.components.TagKind
import app.sparebirds.ui.components.card
import app.sparebirds.ui.slot.policyCopy
import app.sparebirds.ui.slot.slotStatusTag
import app.sparebirds.ui.theme.SlotIcons

@Composable
fun PostedDetailRoute(onBack: () -> Unit, vm: PostedDetailViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    PostedDetailScreen(state, onBack, vm::setTab, vm::confirm, vm::pass, vm::attended, vm::noShow, vm::toggleRegular, vm::askCancel, vm::cancelSlot)
}

@Composable
fun PostedDetailScreen(
    state: PostedDetailUiState,
    onBack: () -> Unit,
    onTab: (Int) -> Unit,
    onConfirm: (Applicant) -> Unit,
    onPass: (Applicant) -> Unit,
    onAttended: (Applicant, String) -> Unit,
    onNoShow: (Applicant) -> Unit,
    onToggleRegular: (String, String) -> Unit,
    onAskCancel: (Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTap(SlotIcons.back, "Back", onBack)
            Text("Your posted slot", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            if (state.live) Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(C.ok, CircleShape)); Text(" Live", color = C.ok, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        val s = state.slot
        if (state.loading) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.board) }; return@Column }
        if (s == null) { Box(Modifier.padding(20.dp)) { EmptyState("Couldn't open this slot", state.error ?: "", icon = SlotIcons.alert) }; return@Column }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(Modifier.card(16.dp, 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Board(Fmt.board(s.startsAt, s.endsAt), categoryOf(s.category), scale = BoardScale.Md)
                        slotStatusTag(s.status)?.let { (t, k) -> Tag(t, k) }
                    }
                    Text(s.title, Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp)
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        MetaItem(if (s.isRemote) SlotIcons.globe else SlotIcons.pin, if (s.isRemote) "Remote" else s.areaText ?: s.addressText ?: "On-ground")
                        MetaItem(SlotIcons.wallet, "${Fmt.money(s.payPerPerson)} each")
                        MetaItem(SlotIcons.users, policyCopy(s.policy))
                    }
                    // Seat fill
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
                        Text("${s.seatsTaken} of ${s.seats}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(" seats filled", color = C.ink3, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(bottom = 2.dp))
                        Muted(Fmt.dateLong(s.startsAt))
                    }
                    LinearProgressIndicator(
                        progress = { if (s.seats == 0) 0f else s.seatsTaken / s.seats.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp).clip(RoundedCornerShape(8.dp)),
                        color = C.ok, trackColor = C.line, drawStopIndicator = {},
                    )
                }
            }
            item {
                Segmented(
                    listOf("Applied", "Confirmed", "Suggested"), state.tab, onTab, Modifier.fillMaxWidth().padding(top = 4.dp),
                    badges = listOf(state.waiting.size, state.confirmed.size, state.suggested.size), groupLabel = "Applicants",
                )
            }
            if (state.started && state.tab == 1) item {
                Muted("The slot has started. Mark each person as done (and how you paid) or as a no-show.", size = 13.5f)
            }
            when (state.tab) {
                0 -> if (state.waiting.isEmpty()) item { Muted("No one waiting right now. New applicants appear here live.", Modifier.padding(vertical = 8.dp), size = 14f) }
                    else items(state.waiting, key = { it.id }) { a -> ApplicantCard(a, state, onConfirm, onPass, onAttended, onNoShow, onToggleRegular) }
                1 -> if (state.confirmed.isEmpty()) item { Muted("Nobody confirmed yet.", Modifier.padding(vertical = 8.dp), size = 14f) }
                    else items(state.confirmed, key = { it.id }) { a -> ApplicantCard(a, state, onConfirm, onPass, onAttended, onNoShow, onToggleRegular) }
                else -> if (state.suggested.isEmpty()) item { Muted("Save good workers as regulars and they'll be suggested for your next slots.", Modifier.padding(vertical = 8.dp), size = 14f) }
                    else items(state.suggested, key = { it.workerId }) { r -> r.worker?.let { PersonRow(it, state.stats[r.workerId], null) { Tag("Regular", TagKind.Biz) } } }
            }
            if (s.status in setOf("open", "full", "draft") && !state.started) item {
                SlotButton("Cancel this slot", { onAskCancel(true) }, Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp), style = BtnStyle.Danger, loading = state.busyId == s.id)
            } else item { Spacer(Modifier.height(20.dp)) }
        }
    }
    if (state.confirmCancel) {
        AlertDialog(
            onDismissRequest = { onAskCancel(false) },
            title = { Text("Cancel this slot?") },
            text = { Text("Everyone who booked or applied will be told. This can't be undone.") },
            confirmButton = { TextButton(onCancel) { Text("Cancel slot", color = C.bad) } },
            dismissButton = { TextButton({ onAskCancel(false) }) { Text("Keep it") } },
            containerColor = C.surface,
        )
    }
}

@Composable
private fun PersonRow(p: ProfileLite, stats: ProfileStats?, note: String?, trailing: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar(p.displayName, p.id, square = p.isBusiness)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.displayName, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (p.idVerified) Icon(SlotIcons.shield, "ID verified", Modifier.padding(start = 4.dp).size(15.dp), tint = C.ok)
            }
            val rate = stats?.showUpRate?.let { "${it.toInt()}% show-up" } ?: "New"
            Muted("$rate · ${stats?.slotsDone ?: 0} done" + (stats?.ratingAvg?.let { " · ★ %.1f".format(it) } ?: ""))
            note?.let { Text("“$it”", color = C.ink2, fontSize = 13.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        trailing()
    }
}

@Composable
private fun ApplicantCard(
    a: Applicant,
    state: PostedDetailUiState,
    onConfirm: (Applicant) -> Unit,
    onPass: (Applicant) -> Unit,
    onAttended: (Applicant, String) -> Unit,
    onNoShow: (Applicant) -> Unit,
    onToggleRegular: (String, String) -> Unit,
) {
    val busy = state.busyId == a.id
    Column(Modifier.card(14.dp, 12.dp)) {
        PersonRow(a.applicant, state.stats[a.applicantId], a.note) {
            when (a.status) {
                AppStatus.WAITLISTED -> Tag("Waitlist" + (a.waitlistPos?.let { " #$it" } ?: ""), TagKind.Warn)
                AppStatus.CONFIRMED -> Tag("Seat ${a.seatNo ?: "-"}", TagKind.Ok)
                AppStatus.COMPLETED -> Tag(when (a.paymentStatus) { "paid_upi" -> "Done · UPI"; "paid_cash" -> "Done · cash"; else -> "Done · unpaid" }, TagKind.Ok)
                AppStatus.NO_SHOW -> Tag("No-show", TagKind.Bad)
                else -> {}
            }
        }
        val saved = a.applicantId in state.savedIds
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                a.status in setOf(AppStatus.APPLIED, AppStatus.WAITLISTED) && !state.started -> {
                    SlotButton("Confirm", { onConfirm(a) }, Modifier.weight(1f), small = true, loading = busy)
                    SlotButton("Pass", { onPass(a) }, Modifier.weight(1f), style = BtnStyle.Ghost, small = true, enabled = !busy)
                }
                a.status == AppStatus.CONFIRMED && state.started -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SlotButton("Paid UPI", { onAttended(a, "paid_upi") }, small = true, loading = busy)
                    SlotButton("Paid cash", { onAttended(a, "paid_cash") }, small = true, enabled = !busy)
                    SlotButton("Unpaid", { onAttended(a, "unpaid") }, style = BtnStyle.Ghost, small = true, enabled = !busy)
                    SlotButton("No-show", { onNoShow(a) }, style = BtnStyle.Danger, small = true, enabled = !busy)
                }
                a.status == AppStatus.CONFIRMED -> SlotButton("Pass", { onPass(a) }, style = BtnStyle.Ghost, small = true, loading = busy)
                else -> Spacer(Modifier.weight(1f))
            }
            if (a.status == AppStatus.COMPLETED || a.status == AppStatus.CONFIRMED) {
                Spacer(Modifier.weight(1f))
                IconTap(SlotIcons.bookmark, if (saved) "Remove ${a.applicant.displayName} from regulars" else "Save ${a.applicant.displayName} as a regular", { onToggleRegular(a.applicantId, a.applicant.displayName) }, tint = if (saved) C.board else C.ink3)
            }
        }
    }
}
