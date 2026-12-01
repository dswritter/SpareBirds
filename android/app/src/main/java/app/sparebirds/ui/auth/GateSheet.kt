package app.sparebirds.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.LinkText
import app.sparebirds.ui.gate.GateRequest
import app.sparebirds.ui.theme.Tint

/** Screen 4 · the sign-in gate: a bottom sheet that keeps the slot in view, then resumes the action. */
@Composable
fun GateSheetHost(request: GateRequest?, onDismiss: () -> Unit) {
    if (request == null) return
    val vm: AuthViewModel = hiltViewModel(key = "gate")
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(request) { vm.reset() }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = C.surface,
        scrimColor = Tint.scrim,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(40.dp, 5.dp).background(C.line2, RoundedCornerShape(5.dp))) },
    ) {
        GateSheetContent(request, state, vm.actions(), onDismiss)
    }
}

@Composable
fun GateSheetContent(request: GateRequest, state: AuthUiState, actions: AuthActions, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
        Text(request.reason.title, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp)
        Text(if (request.slot != null) "Takes 20 seconds. Then you'll land right back on this slot." else "Takes 20 seconds. Then you'll carry on right where you were.", color = C.ink3, fontSize = 14.5.sp, modifier = Modifier.padding(top = 4.dp))
        request.slot?.let { s ->
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp).background(Tint.soft, RoundedCornerShape(12.dp)).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Board(Fmt.boardSmall(s.startsAt, s.endsAt), categoryOf(s.category), scale = BoardScale.Sm)
                Column(Modifier.weight(1f)) {
                    Text(s.title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, lineHeight = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.subtitle, color = C.ink3, fontSize = 13.sp)
                }
            }
        } ?: Box(Modifier.height(14.dp).width(1.dp))
        AuthForm(state, actions, inSheet = true)
        Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
            LinkText("Not now, keep exploring", onDismiss, size = 15f)
        }
    }
}
