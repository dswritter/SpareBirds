package app.sparebirds.ui.theme

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The mockup's stroke icon set (24×24, round caps), redrawn as ImageVectors. Tint via Icon(). */
object SlotIcons {
    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"

    private fun rect(x: Float, y: Float, w: Float, h: Float, rx: Float) =
        "M${x + rx},${y}h${w - 2 * rx}a$rx,$rx 0 0 1 $rx,$rx" + "v${h - 2 * rx}a$rx,$rx 0 0 1 ${-rx},$rx" +
            "h${-(w - 2 * rx)}a$rx,$rx 0 0 1 ${-rx},${-rx}" + "v${-(h - 2 * rx)}a$rx,$rx 0 0 1 $rx,${-rx}z"

    private fun icon(name: String, stroke: Float = 1.8f, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = stroke,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val pin = icon("pin", 1.8f, "M12 21s-7-6.2-7-11.5A7 7 0 0 1 19 9.5C19 14.8 12 21 12 21z", circle(12f, 9.5f, 2.5f))
    val check = icon("check", 1.8f, "M5 12.5l4.5 4.5L19 7.5")
    val checkBold = icon("checkBold", 2.6f, "M5 12.5l4.5 4.5L19 7.5")
    val shield = icon("shield", 1.8f, "M12 3l7 3v5.5c0 4.4-3 8-7 9.5-4-1.5-7-5.1-7-9.5V6l7-3z", "M9 12l2 2 4-4")
    val x = icon("x", 1.8f, "M6 6l12 12M18 6L6 18")
    val xBold = icon("xBold", 2.2f, "M6 6l12 12M18 6L6 18")
    val bookmark = icon("bookmark", 1.8f, "M7 4h10v16l-5-3.5L7 20V4z")
    val compass = icon("compass", 1.8f, circle(12f, 12f, 9f), "M15.5 8.5l-2 5-5 2 2-5 5-2z")
    val cal = icon("cal", 1.8f, rect(4f, 5f, 16f, 15f, 2f), "M4 10h16M9 3v4M15 3v4")
    val chat = icon("chat", 1.8f, "M4 6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7l-4 4v-4H6a2 2 0 0 1-2-2V6z", "M8 9h8M8 12h5")
    val user = icon("user", 1.8f, circle(12f, 8f, 4f), "M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6")
    val msg = icon("msg", 1.8f, "M4 12a8 8 0 1 1 3.4 6.5L4 20l1.3-3.6A8 8 0 0 1 4 12z")
    val globe = icon("globe", 1.8f, circle(12f, 12f, 9f), "M3 12h18M12 3c2.5 2.7 3.6 5.7 3.6 9s-1.1 6.3-3.6 9c-2.5-2.7-3.6-5.7-3.6-9S9.5 5.7 12 3z")
    val sliders = icon("sliders", 1.8f, "M4 7h10M18 7h2M4 17h4M12 17h8", circle(16f, 7f, 2f), circle(10f, 17f, 2f))
    val back = icon("back", 1.8f, "M15 6l-6 6 6 6")
    val plus = icon("plus", 2.6f, "M12 5v14M5 12h14")
    val plusThin = icon("plusThin", 1.8f, "M12 5v14M5 12h14")
    val bell = icon("bell", 1.8f, "M6 16V11a6 6 0 1 1 12 0v5l1.5 2h-15L6 16z", "M10 20.5a2 2 0 0 0 4 0")
    val alert = icon("alert", 1.8f, "M12 4l9 16H3l9-16z", "M12 10v4M12 17v.5")
    val store = icon("store", 1.8f, "M4 9l1.5-5h13L20 9", "M4 9h16v2a3 3 0 0 1-5.3 1.9A3 3 0 0 1 12 14a3 3 0 0 1-2.7-1.1A3 3 0 0 1 4 11V9z", "M5 13.5V20h14v-6.5M10 20v-4h4v4")
    val heart = icon("heart", 1.8f, "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z")
    val reply = icon("reply", 1.8f, "M10 8L5 12l5 4M5 12h9a5 5 0 0 1 5 5v1")
    val users = icon("users", 1.8f, circle(9f, 8f, 3.5f), "M2.5 20c1-3.5 3.6-5.5 6.5-5.5s5.5 2 6.5 5.5", "M16 4.8a3.5 3.5 0 0 1 0 6.4M18 14.8c1.7.8 2.9 2.6 3.5 5.2")
    val wallet = icon("wallet", 1.8f, "M4 7h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a1 1 0 0 1-1-1V7z", "M4 7l11-3v3", circle(16f, 13.5f, 1.2f))
    val gear = icon("gear", 1.8f, circle(12f, 12f, 3f), "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z")
    val chev = icon("chev", 1.8f, "M9 6l6 6-6 6")
    val id = icon("id", 1.8f, rect(3f, 5f, 18f, 14f, 2f), circle(9f, 11f, 2.2f), "M5.8 16c.6-1.6 1.8-2.4 3.2-2.4s2.6.8 3.2 2.4M14.5 10h4M14.5 13.5h3")
    val lock = icon("lock", 1.8f, rect(5f, 11f, 14f, 9f, 2f), "M8 11V8a4 4 0 0 1 8 0v3")
    val eye = icon("eye", 1.8f, "M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z", circle(12f, 12f, 3f))
    val logout = icon("logout", 1.8f, "M10 5H6a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h4", "M15 8l4 4-4 4M19 12H9")
    val clock = icon("clock", 1.8f, circle(12f, 12f, 9f), "M12 7v5l3 2")
}
