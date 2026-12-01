package app.sparebirds.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.sparebirds.design.BoardSize
import app.sparebirds.design.SlotCategory
import app.sparebirds.design.SpareBirdsColors
import app.sparebirds.ui.theme.SpareBirdsFonts
import app.sparebirds.ui.theme.Tint

enum class BoardScale(val font: TextUnit, val pad: PaddingValues, val radius: Dp, val shadow: Float, val shadowAlpha: Float) {
    History(11.sp, PaddingValues(start = 7.dp, end = 7.dp, top = 6.dp, bottom = 5.dp), 5.dp, 1.5f, 0.32f),
    Sm(BoardSize.sm, PaddingValues(start = 9.dp, end = 9.dp, top = 7.dp, bottom = 6.dp), 6.dp, 1.5f, 0.32f),
    Md(BoardSize.md, PaddingValues(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 8.dp), 7.dp, 1.5f, 0.32f),
    Lg(BoardSize.lg, PaddingValues(start = 16.dp, end = 16.dp, top = 13.dp, bottom = 11.dp), 10.dp, 2f, 0.30f),
    Xl(BoardSize.xl, PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 13.dp), 12.dp, 3f, 0.28f),
}

/** The signature: a time slot lettered as a painted board, in its category colour. */
@Composable
fun Board(text: String, category: SlotCategory?, modifier: Modifier = Modifier, scale: BoardScale = BoardScale.Md) {
    val fill = category?.fill ?: SpareBirdsColors.board
    val ink = category?.text ?: Color.White
    // Promo boards carry dark lettering, so the "paint" shadow flips to a light one.
    val shadowColor = if (category == SlotCategory.PROMO) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = scale.shadowAlpha)
    Box(
        modifier
            .background(fill, RoundedCornerShape(scale.radius))
            .padding(scale.pad)
    ) {
        Text(
            text,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                fontFamily = SpareBirdsFonts.slab,
                fontSize = scale.font,
                lineHeight = scale.font,
                letterSpacing = 0.02.em,
                color = ink,
                shadow = Shadow(shadowColor, Offset(scale.shadow * 2f, scale.shadow * 2f), 0f),
            ),
        )
    }
}

/** A missed slot in the last-10 history: struck through, never painted. */
@Composable
fun MissedBoard(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(Tint.soft, RoundedCornerShape(5.dp))
            .borderInset(1.5.dp, Tint.missLine, 5.dp)
            .padding(horizontal = 7.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            style = TextStyle(
                fontFamily = SpareBirdsFonts.hind,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                lineHeight = 11.sp,
                color = SpareBirdsColors.bad,
                textDecoration = TextDecoration.LineThrough,
            ),
        )
    }
}

/** Wordmark in Alfa Slab One: yellow on the board, or board blue on light ground. */
@Composable
fun Wordmark(modifier: Modifier = Modifier, onLight: Boolean = false, size: TextUnit = 24.sp) {
    val color = if (onLight) SpareBirdsColors.board else SpareBirdsColors.yellow
    val shadow = if (onLight) SpareBirdsColors.yellow else SpareBirdsColors.boardInk
    Text(
        "SpareBirds",
        modifier = modifier,
        style = TextStyle(
            fontFamily = SpareBirdsFonts.slab,
            fontSize = size,
            lineHeight = size,
            letterSpacing = 0.01.em,
            color = color,
            shadow = Shadow(shadow, Offset(5f, 5f), 0f),
        ),
    )
}
