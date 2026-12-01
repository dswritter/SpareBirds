// Generated from design/tokens.json by design/build-tokens.mjs. Do not edit by hand.
package app.sparebirds.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object SpareBirdsColors {
    val board = Color(0xFF16348A)
    val boardInk = Color(0xFF0D2265)
    val board2 = Color(0xFF2A4AA6)
    val yellow = Color(0xFFFFC62B)
    val yellowInk = Color(0xFF3A2A00)
    val ground = Color(0xFFEEF1F7)
    val surface = Color(0xFFFFFFFF)
    val ink = Color(0xFF11172A)
    val ink2 = Color(0xFF4A5268)
    val ink3 = Color(0xFF5C6479)
    val line = Color(0xFFDCE1EB)
    val line2 = Color(0xFFC9D0DE)
    val ok = Color(0xFF127A45)
    val okBg = Color(0xFFE4F4EA)
    val warn = Color(0xFF8F5400)
    val warnBg = Color(0xFFFFF1D6)
    val bad = Color(0xFFB4231C)
    val bizBg = Color(0xFFE4EAFB)
}

enum class SlotCategory(val fill: Color, val text: Color, val label: String) {
    EVENTS(Color(0xFFD3261E), Color(0xFFFFFFFF), "Events"),
    PROMO(Color(0xFFE9A800), Color(0xFF3A2A00), "Promo & errands"),
    TUITION(Color(0xFF127A45), Color(0xFFFFFFFF), "Tuition"),
    REMOTE(Color(0xFF2756D0), Color(0xFFFFFFFF), "Remote skills");
}

object SpareBirdsRadius {
    val chip = 999.dp
    val control = 10.dp
    val card = 12.dp
    val sheet = 24.dp
    val board = 7.dp
}

object SpareBirdsSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object SpareBirdsType {
    val displaySize = 34.sp
    val titleSize = 26.sp
    val headingSize = 20.sp
    val bodySize = 16.sp
    val labelSize = 14.sp
    val captionSize = 13.sp
}

object BoardSize {
    val sm = 12.5.sp
    val md = 15.sp
    val lg = 24.sp
    val xl = 27.sp
}
