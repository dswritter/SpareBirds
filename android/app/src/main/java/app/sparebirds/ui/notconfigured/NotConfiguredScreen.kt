package app.sparebirds.ui.notconfigured

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import app.sparebirds.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.BtnStyle
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.Wordmark
import app.sparebirds.ui.theme.Tint

/** Shown when android/local.properties has no SUPABASE_URL / SUPABASE_ANON_KEY. */
@Composable
fun NotConfiguredScreen(onLookAround: () -> Unit, onGallery: (() -> Unit)?) {
    app.sparebirds.ui.common.LightStatusBarIcons()
    Column(
        Modifier.fillMaxSize().background(C.board).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Image(painterResource(R.drawable.logo_mark_on_dark), contentDescription = null, modifier = Modifier.size(72.dp))
        Wordmark(size = 34.sp)
        Text("Backend not configured", Modifier.semantics { heading() }, color = C.surface, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp)
        Text(
            "This build has no Supabase project. Add these two lines to android/local.properties and rebuild. docs/setup.md has the rest.",
            color = Tint.heroText, fontSize = 16.sp, lineHeight = 23.sp,
        )
        Text(
            "SUPABASE_URL=https://<ref>.supabase.co\nSUPABASE_ANON_KEY=<anon key>",
            Modifier.fillMaxWidth().background(C.boardInk, RoundedCornerShape(10.dp)).padding(14.dp),
            color = C.yellow, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp,
        )
        Text("Only the anon key belongs in the app. Never the service-role key.", color = Tint.heroText, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        SlotButton("Look around anyway", onLookAround, Modifier.fillMaxWidth(), style = BtnStyle.Yellow)
        if (onGallery != null) SlotButton("Preview screens with sample data", onGallery, Modifier.fillMaxWidth(), style = BtnStyle.OnBoard)
    }
}
