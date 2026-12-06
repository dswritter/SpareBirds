package app.sparebirds.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import app.sparebirds.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.design.SlotCategory
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.LinkText
import app.sparebirds.ui.components.Wordmark
import app.sparebirds.ui.components.card
import app.sparebirds.ui.theme.Tint

/** Screen 1 · Sign up / log in, with "Skip for now, just look around". */
@Composable
fun AuthRoute(onSignedIn: () -> Unit, onSkip: () -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.signedIn) { if (state.signedIn) onSignedIn() }
    AuthScreen(state, vm.actions(), onSkip)
}

@Composable
fun AuthScreen(state: AuthUiState, actions: AuthActions, onSkip: () -> Unit) {
    app.sparebirds.ui.common.LightStatusBarIcons()
    Column(
        Modifier.fillMaxSize().background(C.ground).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
    ) {
        // .auth-hero: the board-blue sign with the wordmark and three painted slots
        Column(
            Modifier.fillMaxWidth().background(C.board).windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 46.dp)
        ) {
            Image(painterResource(R.drawable.logo_mark_on_dark), contentDescription = null, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(6.dp))
            Wordmark(size = 34.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "Weekend and time-slot work near you. Pick up a slot, or post one.",
                color = Tint.heroText, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.widthIn(max = 300.dp),
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Board("SAT 10–2", SlotCategory.PROMO, scale = BoardScale.Sm)
                Board("SUN 8–1", SlotCategory.EVENTS, scale = BoardScale.Sm)
                Board("TUE 7–9 PM", SlotCategory.REMOTE, scale = BoardScale.Sm)
            }
        }
        Box(Modifier.padding(horizontal = 20.dp).offset(y = (-16).dp)) {
            AuthForm(state, actions, Modifier.card(18.dp, 18.dp))
        }
        Box(Modifier.fillMaxWidth().padding(bottom = 24.dp), contentAlignment = Alignment.Center) {
            LinkText("Skip for now, just look around", onSkip, size = 15f)
        }
    }
}
