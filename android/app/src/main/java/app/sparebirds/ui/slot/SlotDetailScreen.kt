package app.sparebirds.ui.slot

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.data.AppStatus
import app.sparebirds.data.SlotDetail
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Avatar
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.BtnStyle
import app.sparebirds.ui.components.EmptyState
import app.sparebirds.ui.components.IconTap
import app.sparebirds.ui.components.MBox
import app.sparebirds.ui.components.MetaItem
import app.sparebirds.ui.components.Notice
import app.sparebirds.ui.components.SectionLabel
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.Tag
import app.sparebirds.ui.components.TagKind
import app.sparebirds.ui.theme.SlotIcons

@Composable
fun SlotDetailRoute(onBack: () -> Unit, onManage: (String) -> Unit, vm: SlotDetailViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    SlotDetailScreen(state, onBack, vm::book, vm::withdraw, vm::toggleSave, { onManage(vm.slotId) }, vm::load)
}

@Composable
fun SlotDetailScreen(
    state: SlotDetailUiState,
    onBack: () -> Unit,
    onBook: () -> Unit,
    onWithdraw: () -> Unit,
    onSave: () -> Unit,
    onManage: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTap(SlotIcons.back, "Back", onBack)
            Text("Slot details", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            if (state.slot != null && !state.slot.isMine) {
                IconTap(SlotIcons.bookmark, if (state.saved) "Remove from saved" else "Save slot", onSave, tint = if (state.saved) C.board else C.ink2)
            }
        }
        val s = state.slot
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.board) }
            s == null -> Box(Modifier.padding(20.dp)) { EmptyState("Couldn't open this slot", state.error ?: "", icon = SlotIcons.alert, action = "Try again" to onRetry) }
            else -> {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SlotHeader(s)
                    Access(s)
                    s.description?.takeIf { it.isNotBlank() }?.let {
                        MBox { SectionLabel("About this slot"); Spacer(Modifier.height(8.dp)); Text(it, color = C.ink2, fontSize = 15.sp, lineHeight = 22.sp) }
                    }
                    s.poster?.let { p ->
                        MBox {
                            SectionLabel("Posted by")
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Avatar(p.displayName, p.id, square = p.isBusiness)
                                Column(Modifier.weight(1f)) {
                                    Text(p.displayName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    if (p.idVerified) Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(SlotIcons.shield, null, Modifier.size(15.dp), tint = C.ok)
                                        Text(" ID verified", color = C.ok, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                if (p.isBusiness) Tag("Business", TagKind.Biz)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Actions(s, state, onBook, onWithdraw, onManage)
            }
        }
    }
}

@Composable
private fun SlotHeader(s: SlotDetail) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Board(Fmt.board(s.startsAt, s.endsAt), categoryOf(s.category), scale = BoardScale.Lg)
            slotStatusTag(s.status)?.let { (t, k) -> Tag(t, k) }
        }
        Text(Fmt.dateLong(s.startsAt) + " · IST", color = C.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        Text(s.title, Modifier.padding(top = 6.dp), fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 27.sp)
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (s.isRemote) MetaItem(SlotIcons.globe, "Remote") else MetaItem(SlotIcons.pin, listOfNotNull(s.areaText, s.city).joinToString(", ").ifBlank { "On-ground" })
            MetaItem(SlotIcons.users, policyCopy(s.policy))
            MetaItem(SlotIcons.clock, if (s.bookingMode == "approve") "Poster approves" else "Instant booking")
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Bottom) {
            Text(Fmt.money(s.payPerPerson), fontWeight = FontWeight.Bold, fontSize = 26.sp)
            Text(" each", color = C.ink3, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp).weight(1f))
            Text("${s.seatsTaken} of ${s.seats} seats taken", color = C.ink2, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
        }
        LinearProgressIndicator(
            progress = { if (s.seats == 0) 0f else s.seatsTaken / s.seats.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).clip(RoundedCornerShape(6.dp)),
            color = C.board, trackColor = C.line, drawStopIndicator = {},
        )
    }
}

/** Exact address, pin and reporting note only for the poster and confirmed people. */
@Composable
private fun Access(s: SlotDetail) {
    if (s.addressText != null || s.reportNote != null) {
        MBox {
            SectionLabel("Where to report")
            Spacer(Modifier.height(8.dp))
            s.addressText?.let { MetaItem(SlotIcons.pin, it) }
            s.reportNote?.let { Text(it, color = C.ink2, fontSize = 14.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp)) }
        }
    } else if (!s.isRemote) {
        Notice("The exact address and reporting note are shared once you're confirmed.", icon = SlotIcons.lock)
    }
}

@Composable
private fun Actions(s: SlotDetail, state: SlotDetailUiState, onBook: () -> Unit, onWithdraw: () -> Unit, onManage: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.surface).padding(horizontal = 20.dp, vertical = 14.dp)) {
        val app = s.myApplication
        when {
            s.isMine -> SlotButton("Manage applicants", onManage, Modifier.fillMaxWidth(), height = 52.dp, icon = SlotIcons.users)
            state.isBusiness -> Text("Business accounts can't book slots", color = C.ink3, fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp))
            app != null && app.status in AppStatus.ACTIVE -> {
                val (t, k) = applicationTag(app.status, app.waitlistPos)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tag(t + (app.seatNo?.let { " · seat $it" } ?: ""), k)
                    Spacer(Modifier.weight(1f))
                    SlotButton("Cancel booking", onWithdraw, style = BtnStyle.Danger, small = true, loading = state.busy)
                }
                Text("Cancelling a confirmed seat within 18 hours of the start counts as a late cancel.", color = C.ink3, fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp))
            }
            app != null -> { val (t, k) = applicationTag(app.status); Tag(t, k) }
            s.status !in setOf("open", "full") -> Text("Booking is closed for this slot.", color = C.ink3, fontSize = 14.sp)
            else -> SlotButton(
                when { s.bookingMode == "approve" -> "Apply for this slot"; s.status == "full" -> "Join the waitlist"; else -> "Book this slot" },
                onBook, Modifier.fillMaxWidth(), height = 52.dp, loading = state.busy,
            )
        }
    }
}
