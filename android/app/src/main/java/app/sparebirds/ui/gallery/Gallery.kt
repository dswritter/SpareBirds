package app.sparebirds.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.IconTap
import app.sparebirds.ui.components.Muted
import app.sparebirds.ui.components.card
import app.sparebirds.ui.theme.SlotIcons

/**
 * Debug-only design review: renders each screen's stateless content with sample UI state,
 * so the screens can be checked against the mockup before a Supabase project exists.
 * Entries come from src/debug; release builds ship an empty list. Not a backend: no data
 * path reads from here.
 */
data class GalleryEntry(val title: String, val content: @Composable () -> Unit)

@Composable
fun GalleryScreen(onOpen: (Int) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTap(SlotIcons.back, "Back", onBack)
            Text("Screen previews", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Muted("Sample data, debug builds only.", Modifier.padding(bottom = 12.dp))
        DebugGallery.entries.forEachIndexed { i, e ->
            Text(
                e.title,
                Modifier.fillMaxWidth().padding(bottom = 10.dp).card(12.dp, 0.dp).clickable(role = Role.Button) { onOpen(i) }.heightIn(min = 48.dp).padding(14.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun GalleryItemScreen(index: Int) {
    DebugGallery.entries.getOrNull(index)?.content?.invoke()
}
