package app.sparebirds.ui.post

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.core.dbValue
import app.sparebirds.core.shortLabel
import app.sparebirds.design.SlotCategory
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BtnStyle
import app.sparebirds.ui.components.FieldLabel
import app.sparebirds.ui.components.IconTap
import app.sparebirds.ui.components.LinkText
import app.sparebirds.ui.components.Muted
import app.sparebirds.ui.components.PickerField
import app.sparebirds.ui.components.Segmented
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.SlotChip
import app.sparebirds.ui.components.SlotTextField
import app.sparebirds.ui.components.Stepper
import app.sparebirds.ui.theme.SlotIcons
import app.sparebirds.ui.theme.Tint
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

private val policies = listOf("anyone_verified", "women_only", "saved_only")

/** Screen 5 · Post a slot via create_slot. */
@Composable
fun PostRoute(onClose: () -> Unit, onPosted: (String) -> Unit, vm: PostViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.createdId) { state.createdId?.let(onPosted) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.useMyLocation() }
    PostScreen(
        state, onClose, vm::update,
        onLocate = { permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) },
        onPost = { vm.post(true) }, onDraft = { vm.post(false) }, onDrafts = vm::loadDrafts, onCloseDrafts = vm::closeDrafts,
    )
}

@Composable
fun PostScreen(
    state: PostUiState,
    onClose: () -> Unit,
    onUpdate: ((PostUiState) -> PostUiState) -> Unit,
    onLocate: () -> Unit,
    onPost: () -> Unit,
    onDraft: () -> Unit,
    onDrafts: () -> Unit,
    onCloseDrafts: () -> Unit,
) {
    var picker by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTap(SlotIcons.x, "Close", onClose)
            Text("Post a slot", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            LinkText("Drafts", onDrafts)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SlotTextField(state.title, { v -> onUpdate { it.copy(title = v.take(120)) } }, label = "What do you need done?", placeholder = "e.g. Help me run a stall at the flea market")
            Column {
                FieldLabel("Kind of work")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SlotCategory.entries.forEach { c ->
                        SlotChip(c.shortLabel, state.category == c.dbValue, {
                            onUpdate { it.copy(category = c.dbValue, isRemote = if (c == SlotCategory.REMOTE) true else it.isRemote) }
                        }, dot = c.fill)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerField("Date", Fmt.dateLong(state.date), { picker = "date" }, Modifier.weight(1.2f))
                PickerField("From", Fmt.clock(state.startsAt()), { picker = "from" }, Modifier.weight(1f))
                PickerField("To", Fmt.clock(state.endsAt()), { picker = "to" }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    FieldLabel("People")
                    Stepper(state.seats, { v -> onUpdate { it.copy(seats = v) } }, 1, 200, "people")
                }
                SlotTextField(
                    state.pay, { v -> onUpdate { it.copy(pay = v.filter(Char::isDigit).take(6)) } },
                    Modifier.weight(1f), label = "Pay each", prefix = "₹", keyboardType = KeyboardType.Number, minHeight = 48.dp,
                )
            }
            Column {
                FieldLabel("Who can book")
                Segmented(listOf("Anyone", "Women only", "Saved"), policies.indexOf(state.policy), { i -> onUpdate { it.copy(policy = policies[i]) } }, Modifier.fillMaxWidth(), groupLabel = "Who can book")
            }
            Column {
                FieldLabel("How booking works")
                Segmented(listOf("Book instantly", "I approve"), if (state.bookingMode == "approve") 1 else 0, { i -> onUpdate { it.copy(bookingMode = if (i == 1) "approve" else "instant") } }, Modifier.fillMaxWidth(), groupLabel = "Booking mode")
            }
            Column {
                FieldLabel("Where")
                Segmented(listOf("On-ground", "Remote"), if (state.isRemote) 1 else 0, { i -> onUpdate { it.copy(isRemote = i == 1) } }, Modifier.fillMaxWidth(), groupLabel = "Where")
                AnimatedVisibility(!state.isRemote) {
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SlotButton(if (state.lat != null) "Update pin" else "Use my current location", onLocate, style = BtnStyle.Ghost, small = true, icon = SlotIcons.pin, loading = state.locating)
                            if (state.lat != null) Muted("Pinned · %.4f, %.4f".format(state.lat, state.lng))
                        }
                        SlotTextField(state.area, { v -> onUpdate { it.copy(area = v.take(120)) } }, label = "Area (shown to everyone)", placeholder = "e.g. Jyoti Nivas grounds, Koramangala")
                        SlotTextField(state.address, { v -> onUpdate { it.copy(address = v.take(200)) } }, label = "Exact address (confirmed people only)", placeholder = "Gate, building, landmark")
                        SlotTextField(state.reportNote, { v -> onUpdate { it.copy(reportNote = v.take(300)) } }, label = "Reporting note (confirmed people only)", placeholder = "Who to ask for, what to bring", singleLine = false, minHeight = 70.dp)
                    }
                }
            }
            SlotTextField(state.city, { v -> onUpdate { it.copy(city = v.take(80)) } }, label = "City")
            SlotTextField(state.description, { v -> onUpdate { it.copy(description = v.take(2000)) } }, label = "Details (optional)", placeholder = "What the work involves", singleLine = false, minHeight = 80.dp)

            // .preview: how the slot will read in Explore
            Row(Modifier.fillMaxWidth().background(Tint.soft, RoundedCornerShape(12.dp)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Board(state.boardText, categoryOf(state.category))
                Column(Modifier.weight(1f)) {
                    Text(state.title.ifBlank { "Your slot title" }, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(Fmt.money(state.payInt ?: 0), "${state.seats} ${if (state.seats == 1) "spot" else "spots"}", if (state.isRemote) "Remote" else state.area.ifBlank { null }).joinToString(" · "),
                        color = C.ink3, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            state.error?.let { Text(it, color = C.bad, fontSize = 14.sp) }
            Spacer(Modifier.height(4.dp))
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SlotButton("Save draft", onDraft, style = BtnStyle.Ghost, height = 52.dp, enabled = !state.posting)
            SlotButton("Post slot", onPost, Modifier.weight(1f), style = BtnStyle.Yellow, height = 52.dp, loading = state.posting)
        }
    }

    when (picker) {
        "date" -> DateDialog(state, { d -> onUpdate { it.copy(date = d) } }) { picker = null }
        "from" -> TimeDialog(state.from, { t -> onUpdate { it.copy(from = t) } }) { picker = null }
        "to" -> TimeDialog(state.to, { t -> onUpdate { it.copy(to = t) } }) { picker = null }
    }
    state.drafts?.let { drafts ->
        ModalBottomSheet(onDismissRequest = onCloseDrafts, containerColor = C.surface) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Drafts", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                if (drafts.isEmpty()) Muted("No drafts yet. \"Save draft\" keeps a slot private until you post it.", size = 14f)
                drafts.forEach { d ->
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) {
                        onUpdate { it.copy(title = d.title, category = d.category, seats = d.seats, pay = d.payPerPerson.toString(), isRemote = d.isRemote, area = d.areaText ?: "", policy = d.policy, bookingMode = d.bookingMode) }
                        onCloseDrafts()
                    }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Board(Fmt.boardSmall(d.startsAt, d.endsAt), categoryOf(d.category), scale = app.sparebirds.ui.components.BoardScale.Sm)
                        Column(Modifier.weight(1f)) {
                            Text(d.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Muted("Tap to copy into a new slot")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateDialog(state: PostUiState, onPick: (java.time.LocalDate) -> Unit, onDismiss: () -> Unit) {
    val today = Fmt.today()
    val dp = rememberDatePickerState(
        initialSelectedDateMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ dp.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }; onDismiss() }) { Text("Done") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        colors = DatePickerDefaults.colors(containerColor = C.surface),
    ) { DatePicker(dp, colors = DatePickerDefaults.colors(containerColor = C.surface, selectedDayContainerColor = C.board, todayDateBorderColor = C.board)) }
}

@Composable
private fun TimeDialog(initial: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val tp = rememberTimePickerState(initial.hour, initial.minute, is24Hour = false)
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ onPick(LocalTime.of(tp.hour, tp.minute)); onDismiss() }) { Text("Done") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        title = { Text("Pick a time (IST)") },
        containerColor = C.surface,
    ) { TimePicker(tp) }
}
