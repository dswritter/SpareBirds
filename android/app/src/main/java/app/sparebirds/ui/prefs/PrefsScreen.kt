package app.sparebirds.ui.prefs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.dbValue
import app.sparebirds.data.Preferences
import app.sparebirds.design.SlotCategory
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.IconTap
import app.sparebirds.ui.components.LinkText
import app.sparebirds.ui.components.Segmented
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.SlotChip
import app.sparebirds.ui.components.SlotSwitch
import app.sparebirds.ui.components.SlotTextField
import app.sparebirds.ui.components.card
import app.sparebirds.ui.theme.SlotIcons
import app.sparebirds.ui.theme.Tint

private val sliderColors
    @Composable get() = SliderDefaults.colors(thumbColor = C.surface, activeTrackColor = C.board, inactiveTrackColor = C.line, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)

private val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val parts = listOf("Morning", "Afternoon", "Evening")
private val scopes = listOf("nearby", "city", "remote")
private val payFloors = listOf(0, 300, 500, 800, 1000)

/** Screen 2 · Preferences, straight after sign-up (skippable). [onboarding] = first-run wording. */
@Composable
fun PrefsRoute(onboarding: Boolean, onDone: () -> Unit, onBack: () -> Unit, vm: PrefsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }
    BackHandler(enabled = state.page == 1) { vm.back() }
    PrefsScreen(
        state, onboarding,
        onBack = { if (!vm.back()) onBack() },
        onSkip = vm::skip,
        onUpdate = vm::update,
        onToggleCell = vm::toggleCell,
        onToggleCategory = vm::toggleCategory,
        onNext = vm::next,
        onSave = vm::save,
    )
}

@Composable
fun PrefsScreen(
    state: PrefsUiState,
    onboarding: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onUpdate: ((Preferences) -> Preferences) -> Unit,
    onToggleCell: (Int, Int) -> Unit,
    onToggleCategory: (String) -> Unit,
    onNext: () -> Unit,
    onSave: () -> Unit,
) {
    val p = state.prefs
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconTap(SlotIcons.back, "Back", onBack, Modifier.padding(start = 0.dp))
                Text(
                    if (onboarding) "Step ${state.page + 2} of 3" else "Explore preferences",
                    Modifier.weight(1f), textAlign = TextAlign.Center, color = C.ink3, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                )
                if (onboarding) LinkText("Skip", onSkip) else Spacer(Modifier.width(48.dp))
            }
            if (onboarding) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..2) Box(Modifier.weight(1f).height(5.dp).background(if (i <= state.page + 1) C.board else Tint.progressOff, RoundedCornerShape(5.dp)))
                }
            } else Spacer(Modifier.height(10.dp))

            if (state.page == 0) WhereWhen(state, p, onUpdate, onToggleCell) else WorkTypes(p, onUpdate, onToggleCategory)
            Spacer(Modifier.height(16.dp))
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp)) {
            if (state.page == 0) SlotButton("Continue · pick work types", onNext, Modifier.fillMaxWidth(), height = 52.dp)
            else SlotButton(if (onboarding) "Save and explore" else "Save preferences", onSave, Modifier.fillMaxWidth(), height = 52.dp, loading = state.saving)
        }
    }
}

@Composable
private fun Title(text: String, sub: String) {
    Text(text, Modifier.padding(top = 6.dp, bottom = 6.dp).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp, color = C.ink)
    Text(sub, color = C.ink2, fontSize = 15.sp, lineHeight = 21.sp)
}

@Composable
private fun Q(text: String) {
    Text(text, Modifier.padding(top = 18.dp, bottom = 10.dp).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 16.sp)
}

@Composable
private fun WhereWhen(state: PrefsUiState, p: Preferences, onUpdate: ((Preferences) -> Preferences) -> Unit, onToggleCell: (Int, Int) -> Unit) {
    Title("Where and when should we look?", "This tunes Explore. Posting a slot works anywhere.")
    Q("How far will you travel?")
    Segmented(
        listOf("Nearby", "Whole city", "Remote only"),
        scopes.indexOf(p.scope).coerceAtLeast(0),
        { i -> onUpdate { it.copy(scope = scopes[i]) } },
        Modifier.fillMaxWidth(),
        groupLabel = "Distance",
    )
    if (p.scope == "nearby") {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                buildAnnotatedString {
                    append("Within ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp)) { append("${p.radiusKm} km") }
                },
                Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
            )
            Text("of ${state.place}", color = C.ink3, fontSize = 13.sp)
        }
        val sliderState = remember { SliderState(value = p.radiusKm.toFloat(), steps = 18, trackRange = 1f..20f) }
        LaunchedEffect(p.radiusKm) { if (sliderState.value.roundToInt() != p.radiusKm) sliderState.value = p.radiusKm.toFloat() }
        Slider(
            state = sliderState,
            onValueChange = { v: Float ->
                sliderState.value = v
                onUpdate { it.copy(radiusKm = v.roundToInt().coerceIn(1, 20)) }
            },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Distance in kilometres" },
            colors = sliderColors,
            thumb = { _: SliderState ->
                Box(Modifier.size(24.dp).shadow(3.dp, CircleShape).background(C.surface, CircleShape).border(2.dp, C.board, CircleShape))
            },
            track = { st: SliderState ->
                SliderDefaults.Track(sliderState = st, modifier = Modifier.height(5.dp), colors = sliderColors, drawStopIndicator = null, thumbTrackGapSize = 0.dp)
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Text("1 km", color = C.ink3, fontSize = 12.sp)
            Spacer(Modifier.weight(1f)); Text("10", color = C.ink3, fontSize = 12.sp); Spacer(Modifier.weight(1f))
            Text("20 km", color = C.ink3, fontSize = 12.sp)
        }
    } else if (p.scope == "city") {
        SlotTextField(
            p.city.orEmpty(), { v -> onUpdate { it.copy(city = v) } },
            Modifier.fillMaxWidth().padding(top = 12.dp),
            label = "City", placeholder = state.profileCity ?: "Your city",
        )
    } else {
        Text("Only remote work you can do from home.", color = C.ink3, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
    }
    if (p.scope != "remote") {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp).card(12.dp, 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SlotSwitch(p.includeRemote, { v -> onUpdate { it.copy(includeRemote = v) } }, "Also show remote work")
            Column(Modifier.weight(1f)) {
                Text("Also show remote work", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Work-from-home slots mixed into your feed.", color = C.ink3, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
    }

    Q("When are you usually free?")
    AvailabilityGrid(p, onToggleCell)

    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).card(12.dp, 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SlotSwitch(p.womenSafeFirst, { v -> onUpdate { it.copy(womenSafeFirst = v) } }, "Prefer women-safe gigs")
        Column(Modifier.weight(1f)) {
            Text("Prefer women-safe gigs", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Verified posters, public venues and women-only slots first.", color = C.ink3, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}

/** 7×3 grid stored as the 21-char availability string. */
@Composable
fun AvailabilityGrid(p: Preferences, onToggle: (Int, Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Spacer(Modifier.width(62.dp))
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = C.ink3, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }
        parts.forEachIndexed { part, partName ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(partName, Modifier.width(62.dp), color = C.ink3, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                for (day in 0..6) {
                    val on = p.isFree(day, part)
                    Box(
                        Modifier.weight(1f).height(44.dp)
                            .toggleable(value = on, role = Role.Checkbox) { onToggle(day, part) }
                            .semantics { contentDescription = "${days[day]} ${partName.lowercase()}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        val shape = RoundedCornerShape(7.dp)
                        Box(
                            Modifier.fillMaxWidth().height(34.dp).clip(shape)
                                .background(if (on) C.board else C.surface)
                                .then(if (on) Modifier else Modifier.border(1.dp, C.line2, shape))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkTypes(p: Preferences, onUpdate: ((Preferences) -> Preferences) -> Unit, onToggleCategory: (String) -> Unit) {
    Title("What kind of work?", "Pick every kind you'd say yes to. You can change this any time.")
    Q("Work types")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SlotCategory.entries.forEach { c ->
            SlotChip(c.label, c.dbValue in p.categories, { onToggleCategory(c.dbValue) }, dot = c.fill)
        }
    }
    Q("Minimum pay per slot")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        payFloors.forEach { v ->
            SlotChip(if (v == 0) "Any pay" else "${Fmt.money(v)}+", p.minPay == v, { onUpdate { it.copy(minPay = v) } })
        }
    }
    Text("Slots paying less than this won't show in Explore.", color = C.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
}
