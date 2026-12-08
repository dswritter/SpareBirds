package app.sparebirds.ui.explore

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Avatar
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.BtnStyle
import app.sparebirds.ui.components.EmptyState
import app.sparebirds.ui.components.LinkText
import app.sparebirds.ui.components.MetaItem
import app.sparebirds.ui.components.Notice
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.Tag
import app.sparebirds.ui.components.TagKind
import app.sparebirds.ui.components.Wordmark
import app.sparebirds.ui.components.cardShadow
import app.sparebirds.ui.theme.SlotIcons
import app.sparebirds.ui.theme.Tint
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Screen 3 · Explore: the swipe stack fed by slots_nearby. */
@Composable
fun ExploreRoute(onOpenSlot: (String) -> Unit, onFilters: () -> Unit, onSignIn: () -> Unit, vm: ExploreViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.onLocationAsked(); vm.load()
    }
    ExploreScreen(
        state,
        onOpen = { onOpenSlot(it.slot.id) },
        onSkip = vm::skip,
        onBook = vm::book,
        onSave = vm::save,
        onFilters = onFilters,
        onSignIn = onSignIn,
        onRetry = vm::load,
        onAllowLocation = { permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) },
        onDismissLocation = vm::onLocationAsked,
    )
}

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onOpen: (ExploreCard) -> Unit,
    onSkip: () -> Unit,
    onBook: (ExploreCard) -> Unit,
    onSave: (ExploreCard) -> Unit,
    onFilters: () -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    onAllowLocation: () -> Unit,
    onDismissLocation: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Wordmark(onLight = true, size = 22.sp)
            Spacer(Modifier.weight(1f))
            SlotButton(state.filterLabel, onFilters, style = BtnStyle.Ghost, small = true, icon = SlotIcons.sliders)
        }
        if (state.isGuest) {
            Row(
                Modifier.fillMaxWidth().background(Tint.guest).padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(SlotIcons.eye, null, Modifier.size(16.dp), tint = C.yellowInk)
                Text("Browsing as a guest", Modifier.weight(1f), color = C.yellowInk, fontSize = 13.5.sp)
                LinkText("Sign in", onSignIn, size = 13.5f)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 20.dp).padding(top = 12.dp)) {
            if (state.askLocation) {
                Notice("See slots near you? SpareBirds uses your location only to measure distance.", Modifier.padding(bottom = 10.dp), icon = SlotIcons.pin, action = "Allow" to onAllowLocation)
            } else state.fallbackNote?.let { Notice(it, Modifier.padding(bottom = 10.dp), icon = SlotIcons.pin) }

            val card = state.current
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.board) }
                state.notConfigured -> EmptyState("Backend not configured", "Add SUPABASE_URL and SUPABASE_ANON_KEY to android/local.properties, then rebuild. See docs/setup.md.", icon = SlotIcons.alert)
                state.error != null -> EmptyState("Couldn't load slots", state.error, icon = SlotIcons.alert, action = "Try again" to onRetry)
                card == null -> EmptyState(
                    if (state.cards.isEmpty()) "Nothing up for grabs yet" else "That's everything for now",
                    if (state.cards.isEmpty()) "Try a wider distance or more work types." else "New slots appear all week. Check back soon.",
                    icon = SlotIcons.compass,
                    action = if (state.cards.isEmpty()) "Change preferences" to onFilters else "Start over" to onRetry,
                )
                else -> {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Text(Fmt.relativeDay(card.slot.startsAt), Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${state.index + 1} of ${state.cards.size}", color = C.ink3, fontSize = 13.sp)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)) {
                        CardStack(state, card, onOpen, onSkip, onBook)
                    }
                    SwipeActions(card, state, onSkip, onBook, onSave)
                }
            }
        }
    }
}

@Composable
private fun CardStack(state: ExploreUiState, card: ExploreCard, onOpen: (ExploreCard) -> Unit, onSkip: () -> Unit, onBook: (ExploreCard) -> Unit) {
    val dx = remember(card.slot.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Box(Modifier.padding(bottom = 32.dp)) {
            // The two cards peeking behind, with just their boards showing.
            state.cards.getOrNull(state.index + 2)?.let { BackCard(it, 40.dp, 0.9f, 0.55f) }
            state.cards.getOrNull(state.index + 1)?.let { BackCard(it, 22.dp, 0.95f, 0.85f) }
            FrontCard(
                card, state.isBusiness,
                Modifier
                    .offset { IntOffset(dx.value.roundToInt(), 0) }
                    .graphicsLayer { rotationZ = -1.5f + dx.value / 40f }
                    .pointerInput(card.slot.id) {
                        detectDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    val threshold = size.width * 0.28f
                                    when {
                                        dx.value < -threshold -> { dx.animateTo(-size.width * 1.4f, tween(180)); onSkip() }
                                        dx.value > threshold && !state.isBusiness -> { dx.animateTo(0f, tween(180)); onBook(card) }
                                        else -> dx.animateTo(0f, tween(200))
                                    }
                                }
                            },
                            onDrag = { change, amount -> change.consume(); scope.launch { dx.snapTo(dx.value + amount.x) } },
                        )
                    }
                    .clickable(role = Role.Button, onClickLabel = "Open slot details") { onOpen(card) }
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Skip") { onSkip(); true },
                            CustomAccessibilityAction("Book") { onBook(card); true },
                        )
                    },
            )
        }
    }
}

@Composable
private fun BoxScope.BackCard(card: ExploreCard, dy: Dp, scale: Float, alpha: Float) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.matchParentSize()
            .graphicsLayer { translationY = dy.toPx(); scaleX = scale; scaleY = scale; this.alpha = alpha }
            .cardShadow(shape, 10.dp).background(C.surface, shape).padding(18.dp)
    ) {
        Board(Fmt.timeOnly(card.slot.startsAt, card.slot.endsAt), categoryOf(card.slot.category))
    }
}

@Composable
private fun FrontCard(card: ExploreCard, isBusiness: Boolean, modifier: Modifier) {
    val s = card.slot
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().cardShadow(shape, 14.dp).background(C.surface, shape).clip(shape).padding(18.dp)) {
        Board(Fmt.board(s.startsAt, s.endsAt), categoryOf(s.category), scale = BoardScale.Xl)
        Text(s.title, Modifier.padding(top = 16.dp, bottom = 4.dp), fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        val where = listOfNotNull(
            if (s.isRemote) "Remote" else Fmt.distance(s.distanceM),
            s.areaText ?: s.city,
        ).joinToString(" · ")
        if (where.isNotBlank()) MetaItem(if (s.isRemote) SlotIcons.globe else SlotIcons.pin, where, Modifier.padding(top = 6.dp))
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.money(s.payPerPerson), Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 26.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Avatar(s.posterName, s.posterId, square = s.posterIsBusiness, size = 22.dp)
                Text(s.posterName, color = C.ink2, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (s.posterIsBusiness) Tag("Business", TagKind.Biz)
            }
        }
        if (card.why.isNotEmpty()) {
            Canvas(Modifier.fillMaxWidth().padding(top = 14.dp).height(1.dp)) {
                drawLine(C.line2, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                card.why.forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(SlotIcons.check, null, Modifier.size(16.dp), tint = C.ok)
                        Text(line, color = C.ink2, fontSize = 14.sp)
                    }
                }
            }
        }
        if (isBusiness) Text("Business accounts can't book slots", color = C.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun SwipeActions(card: ExploreCard, state: ExploreUiState, onSkip: () -> Unit, onBook: (ExploreCard) -> Unit, onSave: (ExploreCard) -> Unit) {
    val saved = card.slot.id in state.saved
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        RoundAction("Skip", SlotIcons.xBold, 58.dp, C.surface, C.bad, onSkip)
        if (!state.isBusiness) {
            val label = if (card.slot.bookingMode == "approve") "Apply" else "Book"
            RoundAction(label, SlotIcons.checkBold, 72.dp, C.board, androidx.compose.ui.graphics.Color.White, { onBook(card) })
        }
        RoundAction(if (saved) "Saved" else "Save", SlotIcons.bookmark, 58.dp, if (saved) C.bizBg else C.surface, C.board, { onSave(card) })
    }
}

@Composable
private fun RoundAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, size: Dp, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size).shadow(8.dp, CircleShape, spotColor = C.ink.copy(alpha = 0.4f)).background(bg, CircleShape).clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(if (size > 60.dp) 30.dp else 24.dp), tint = fg) }
        Text(label, color = C.ink3, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
    }
}

