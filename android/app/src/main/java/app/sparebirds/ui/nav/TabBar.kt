package app.sparebirds.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.theme.SlotIcons

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Explore(Routes.EXPLORE, "Explore", SlotIcons.compass),
    MySlots(Routes.MY_SLOTS, "My slots", SlotIcons.cal),
    Post(Routes.POST, "Post", SlotIcons.plus),
    Community(Routes.COMMUNITY, "Community", SlotIcons.chat),
    Profile(Routes.PROFILE, "Profile", SlotIcons.user),
}

/** Explore · My slots · Post (centre, yellow) · Community · Profile. */
@Composable
fun TabBar(selected: Tab?, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(C.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Tab.entries.forEach { tab ->
                val on = tab == selected
                Column(
                    Modifier.weight(1f).heightIn(min = 52.dp)
                        .selectable(selected = on, role = Role.Tab) { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom),
                ) {
                    if (tab == Tab.Post) {
                        Box(
                            Modifier.offset(y = (-12).dp).size(48.dp)
                                .shadow(8.dp, RoundedCornerShape(14.dp), spotColor = C.yellowInk.copy(alpha = 0.6f))
                                .background(C.yellow, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(tab.icon, null, Modifier.size(22.dp), tint = C.yellowInk) }
                    } else Icon(tab.icon, null, Modifier.size(22.dp), tint = if (on) C.board else C.ink3)
                    Text(tab.label, color = if (on) C.board else C.ink3, fontSize = 11.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 2.dp))
                }
            }
        }
    }
}
