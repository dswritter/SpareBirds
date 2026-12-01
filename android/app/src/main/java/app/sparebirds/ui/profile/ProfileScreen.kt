package app.sparebirds.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.data.AppStatus
import app.sparebirds.data.Earnings
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Avatar
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.BtnStyle
import app.sparebirds.ui.components.EmptyState
import app.sparebirds.ui.components.IconTap
import app.sparebirds.ui.components.LinkText
import app.sparebirds.ui.components.MBox
import app.sparebirds.ui.components.MissedBoard
import app.sparebirds.ui.components.Muted
import app.sparebirds.ui.components.SectionLabel
import app.sparebirds.ui.components.Segmented
import app.sparebirds.ui.components.SettingRow
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.SlotSwitch
import app.sparebirds.ui.components.SlotTextField
import app.sparebirds.ui.components.Wordmark
import app.sparebirds.ui.theme.SlotIcons
import app.sparebirds.ui.theme.SpareBirdsFonts
import app.sparebirds.ui.theme.Tint

@Composable
fun ProfileRoute(onSignIn: () -> Unit, onPrefs: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    ProfileScreen(state, onSignIn, onPrefs, vm::setWhatsapp, { vm.showEarnings(true) }, { vm.showSettings(true) }, vm::startEdit, vm::signOut, vm::load)
    if (state.showEarnings) EarningsSheet(state, vm::setPeriod) { vm.showEarnings(false) }
    if (state.showSettings) SettingsSheet(state, vm::startEdit, onPrefs, vm::signOut) { vm.showSettings(false) }
    state.edit?.let { EditSheet(it, state.isBusiness, vm::updateEdit, vm::saveEdit, vm::cancelEdit) }
}

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onSignIn: () -> Unit,
    onPrefs: () -> Unit,
    onWhatsapp: (Boolean) -> Unit,
    onEarnings: () -> Unit,
    onSettings: () -> Unit,
    onEdit: () -> Unit,
    onSignOut: () -> Unit,
    onRetry: () -> Unit,
) {
    app.sparebirds.ui.common.LightStatusBarIcons()
    Column(Modifier.fillMaxSize().background(C.ground).verticalScroll(rememberScrollState())) {
        val p = state.profile
        // .m-pf-top
        Column(Modifier.fillMaxWidth().background(C.board).windowInsetsPadding(WindowInsets.statusBars).padding(start = 20.dp, end = 8.dp, top = 0.dp, bottom = 30.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (!state.guest) IconTap(SlotIcons.gear, "Settings", onSettings, tint = Color(0xFFC9D3F2)) else Spacer(Modifier.height(48.dp))
            }
            if (state.guest) {
                Wordmark(size = 26.sp)
                Text("Your reliability, earnings and boards live here.", color = Tint.heroText, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp, end = 12.dp))
            } else if (p != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Avatar(if (p.isBusiness) p.businessName ?: p.displayName else p.displayName, p.id, square = p.isBusiness, size = 58.dp, ring = C.yellow)
                    Column(Modifier.weight(1f)) {
                        Text(if (p.isBusiness) p.businessName ?: p.displayName else p.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 25.sp)
                        val sub = if (p.isBusiness) listOfNotNull(p.homeArea ?: p.city, "business account").joinToString(" · ")
                        else listOfNotNull(p.homeArea ?: p.city, p.createdAt?.let { "since ${Fmt.monthYear(it)}" }).joinToString(" · ")
                        Text(sub, color = Tint.heroText, fontSize = 13.5.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(SlotIcons.shield, null, Modifier.size(15.dp), tint = Tint.verifiedOnBoard)
                            Text(
                                if (p.idVerified) (if (p.isBusiness) " Owner ID verified" else " ID & phone verified") else " Phone verified",
                                color = Tint.verifiedOnBoard, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            } else Spacer(Modifier.height(58.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp).offset(y = (-12).dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                state.guest -> EmptyState("Sign in to see your profile", "Show-up rate, earnings and your last 10 slots appear once you've booked or posted.", icon = SlotIcons.user, action = "Sign in" to onSignIn)
                state.loading -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.board) }
                state.error != null -> EmptyState("Couldn't load your profile", state.error, icon = SlotIcons.alert, action = "Try again" to onRetry)
                state.isBusiness -> BusinessBody(state, onEdit, onSignOut)
                else -> PersonBody(state, onPrefs, onWhatsapp, onEarnings, onSignOut)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Stats4(items: List<Triple<String, String, Boolean>>) {
    MBox {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { (value, label, ok) ->
                Column(
                    Modifier.weight(1f).background(Tint.soft, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp, vertical = 10.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(value, style = TextStyle(fontFamily = SpareBirdsFonts.slab, fontSize = 18.sp, lineHeight = 20.sp, color = if (ok) C.ok else C.board))
                    Text(label, color = C.ink3, fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun BigMoney(amount: Int, side: String) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Fmt.money(amount), style = TextStyle(fontFamily = SpareBirdsFonts.slab, fontSize = 30.sp, lineHeight = 32.sp, color = C.ink))
        Muted(side, Modifier.padding(bottom = 3.dp))
    }
}

@Composable
private fun PersonBody(state: ProfileUiState, onPrefs: () -> Unit, onWhatsapp: (Boolean) -> Unit, onEarnings: () -> Unit, onSignOut: () -> Unit) {
    val s = state.stats
    Stats4(
        listOf(
            Triple(s.showUpRate?.let { "${it.toInt()}%" } ?: "–", "Show-up", s.showUpRate != null),
            Triple("${s.slotsDone}", "Done", false),
            Triple(s.ratingAvg?.let { "%.1f".format(it) } ?: "–", "Rating", false),
            Triple("${s.slotsPosted}", "Posted", false),
        )
    )
    MBox {
        SectionLabel("Earnings · ${state.monthName}") { LinkText("Details", onEarnings, size = 13f) }
        BigMoney(state.month.earned, "${state.month.earnedSlots} ${if (state.month.earnedSlots == 1) "slot" else "slots"}")
        WeekBars(state.weeks)
        val hint = listOfNotNull(
            state.month.awaiting.takeIf { it > 0 }?.let { "${Fmt.money(it)} awaiting payment" },
            state.month.paidOut.takeIf { it > 0 }?.let { "${Fmt.money(it)} paid out on your posts" },
        ).joinToString(" · ").ifBlank { "Earnings are recorded as posters mark your slots complete. Pay is settled directly." }
        Muted(hint, Modifier.padding(top = 8.dp))
    }
    MBox {
        SectionLabel("Last 10 slots")
        Spacer(Modifier.height(10.dp))
        if (state.history.isEmpty()) Muted("Your finished slots will show here as boards.", size = 13.5f)
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            state.history.sortedByDescending { it.slot.startsAt }.forEach { h ->
                val day = Fmt.dayShort(h.slot.startsAt)
                if (h.status == AppStatus.COMPLETED) Board(day, categoryOf(h.slot.category), scale = BoardScale.History)
                else MissedBoard(day, Modifier.semantics { contentDescription = "$day, missed" })
            }
        }
    }
    MBox(padding = 0.dp) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingRow(SlotIcons.sliders, "Preferences", state.prefsLabel, onPrefs)
            SettingRow(SlotIcons.cal, "Availability", null, onPrefs)
            SettingRow(SlotIcons.msg, "WhatsApp updates", trailing = { SlotSwitch(state.whatsapp, onWhatsapp, "WhatsApp updates") })
            SettingRow(SlotIcons.logout, "Sign out", null, onSignOut, divider = false)
        }
    }
}

@Composable
private fun WeekBars(weeks: List<WeekBar>) {
    if (weeks.isEmpty()) return
    val max = weeks.maxOf { it.amount }.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(70.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        weeks.forEach { w ->
            Column(
                Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = "${w.label}: ${Fmt.money(w.amount)}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    Modifier.widthIn(max = 44.dp).fillMaxWidth().weight(1f, fill = false)
                        .fillMaxHeight((w.amount / max.toFloat()).coerceAtLeast(0.06f))
                        .background(if (w.now) C.board else Tint.weekBar, RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                )
                Text(w.label, color = C.ink3, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun BusinessBody(state: ProfileUiState, onEdit: () -> Unit, onSignOut: () -> Unit) {
    val b = state.biz
    Stats4(
        listOf(
            Triple("${state.stats.slotsPosted}", "Slots posted", false),
            Triple(b.paidOnTimePct?.let { "$it%" } ?: "–", "Paid on time", b.paidOnTimePct != null),
            Triple(state.stats.ratingAvg?.let { "%.1f".format(it) } ?: "–", "From workers", false),
            Triple("${state.regulars.size}", "Regulars", false),
        )
    )
    MBox {
        SectionLabel("Spent on slots · ${state.monthName}")
        BigMoney(b.spentMonth, "${b.slotsMonth} ${if (b.slotsMonth == 1) "slot" else "slots"} · ${b.peopleMonth} people")
        val avg = if (b.peopleMonth > 0) "${Fmt.money(b.spentMonth / b.peopleMonth)} average per person" else null
        val open = if (b.openThisWeekend > 0) "${b.openThisWeekend} ${if (b.openThisWeekend == 1) "slot" else "slots"} open this weekend" else null
        Muted(listOfNotNull(avg, open).joinToString(" · ").ifBlank { "Spend is recorded as you mark people paid. Pay is settled directly." }, Modifier.padding(top = 6.dp))
    }
    MBox {
        SectionLabel("Your regulars")
        Spacer(Modifier.height(10.dp))
        if (state.regulars.isEmpty()) Muted("Save people who did great work from a slot's Confirmed list. They'll be suggested for your next slots.", size = 13.5f)
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            state.regulars.take(4).forEach { r -> r.worker?.let { Avatar(it.displayName, r.workerId, size = 30.dp) } }
            Muted("Offer your next slot to them first", size = 13.5f)
        }
    }
    MBox(padding = 0.dp) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingRow(SlotIcons.store, "Business details", if (state.profile?.homeArea.isNullOrBlank()) "Add details" else state.profile?.homeArea, onEdit)
            SettingRow(SlotIcons.id, "Account type", "Business · posts only")
            SettingRow(SlotIcons.logout, "Sign out", null, onSignOut, divider = false)
        }
    }
}

@Composable
private fun EarningsSheet(state: ProfileUiState, onPeriod: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.surface) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Earnings", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Segmented(listOf("This week", state.monthName, "All time"), state.period, onPeriod, Modifier.fillMaxWidth(), groupLabel = "Period")
            val e: Earnings? = state.periodEarnings
            if (e == null) CircularProgressIndicator(Modifier.size(24.dp), color = C.board)
            else {
                Line("Earned and paid", Fmt.money(e.earned), "${e.earnedSlots} completed slots")
                Line("Awaiting payment", Fmt.money(e.awaiting), "Done, not yet marked paid")
                Line("Expected", Fmt.money(e.expected), "Confirmed slots still to come")
                Line("Paid out on your posts", Fmt.money(e.paidOut), "What you paid people")
            }
            Muted("A record only. Money is settled directly between you and the poster.")
        }
    }
}

@Composable
private fun Line(title: String, value: String, sub: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp); Muted(sub) }
        Text(value, style = TextStyle(fontFamily = SpareBirdsFonts.slab, fontSize = 18.sp, color = C.ink))
    }
}

@Composable
private fun SettingsSheet(state: ProfileUiState, onEdit: () -> Unit, onPrefs: () -> Unit, onSignOut: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.surface) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            Text("Settings", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))
            SettingRow(SlotIcons.user, if (state.isBusiness) "Business details" else "Edit profile", null, onEdit)
            if (!state.isBusiness) SettingRow(SlotIcons.sliders, "Explore preferences", state.prefsLabel, { onDismiss(); onPrefs() })
            SettingRow(SlotIcons.logout, "Sign out", null, onSignOut, divider = false)
        }
    }
}

@Composable
private fun EditSheet(e: EditState, isBusiness: Boolean, onUpdate: ((EditState) -> EditState) -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (isBusiness) "Business details" else "Edit profile", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            if (isBusiness) SlotTextField(e.businessName, { v -> onUpdate { it.copy(businessName = v.take(120)) } }, label = "Business name")
            else SlotTextField(e.name, { v -> onUpdate { it.copy(name = v.take(80)) } }, label = "Your name")
            SlotTextField(e.area, { v -> onUpdate { it.copy(area = v.take(120)) } }, label = "Area", placeholder = "e.g. Koramangala")
            SlotTextField(e.city, { v -> onUpdate { it.copy(city = v.take(80)) } }, label = "City")
            if (!isBusiness) SlotTextField(e.skills, { v -> onUpdate { it.copy(skills = v) } }, label = "Skills (comma separated)", placeholder = "Event help, Maths tuition")
            SlotTextField(e.bio, { v -> onUpdate { it.copy(bio = v.take(600)) } }, label = if (isBusiness) "About the business" else "About you", singleLine = false, minHeight = 80.dp)
            SlotButton("Save", onSave, Modifier.fillMaxWidth(), loading = e.saving)
            SlotButton("Cancel", onDismiss, Modifier.fillMaxWidth(), style = BtnStyle.Ghost)
        }
    }
}
