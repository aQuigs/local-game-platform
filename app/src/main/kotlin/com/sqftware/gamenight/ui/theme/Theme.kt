package com.sqftware.gamenight.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.PocketMake
import com.sqftware.gamenight.table.PoolMake
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Wording

/** What a card, a die, a block and the cloth under them are painted with; the Material scheme has no roles for these. */
@Immutable
data class TableColors(
    val cardFace: Color,
    val cardInk: Color,
    val cardRed: Color,
    val cardBack: CardBack,
    val faceStyle: FaceStyle,
    val cardEdge: Color,
    val dice: DiceSet,
    val dominoes: DominoSet,
    val blocks: BlockSet,
    val discs: DiscSet,
    val marbles: MarbleMake,
    val pool: PoolMake,
    val pockets: PocketMake,
    /** An empty place where a pile sits. */
    val slot: Color,
    /** Rings what the player may touch now. */
    val playable: Color,
    /** Laid over a card that cannot be played now, among others that can. */
    val dimmed: Color,
)

private val Cream = Color(0xFFFBF7EC)
private val Ink = Color(0xFF1E1B16)
private val Gold = Color(0xFFE6B95C)

// The same in light and dark: a card table is the same cloth at any hour
internal fun Felt.scheme() = darkColorScheme(
    primary = Gold,
    onPrimary = Ink,
    secondary = Cream,
    onSecondary = Ink,
    secondaryContainer = chosen,
    onSecondaryContainer = Cream,
    background = cloth,
    onBackground = Cream,
    surface = cloth,
    onSurface = Cream,
    surfaceVariant = raised,
    onSurfaceVariant = soft,
    surfaceContainer = raised,
    surfaceContainerHigh = raised,
    surfaceContainerHighest = highest,
    outline = outline,
    // Around an outlined button, where anything fainter is lost against the cloth
    outlineVariant = outline,
)

/** What lies on gold, in ink where it would be cream or gold. */
private val OnGold = darkColorScheme(primary = Ink, onPrimary = Gold, secondaryContainer = Ink, onSecondaryContainer = Gold, onSurface = Ink, onSurfaceVariant = Ink, outlineVariant = Ink)

/** [content] in the colors for what lies on gold while it is [onGold], and in those around it otherwise. */
@Composable
fun Gilded(onGold: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(if (onGold) OnGold else MaterialTheme.colorScheme) {
        CompositionLocalProvider(LocalContentColor provides if (onGold) Ink else LocalContentColor.current, content)
    }
}

private fun Look.colors() = TableColors(
    cardFace = Cream,
    cardInk = Ink,
    cardRed = Color(0xFFC0362C),
    cardBack = back,
    faceStyle = faces,
    cardEdge = Color(0xFFB9B2A0),
    dice = dice,
    dominoes = dominoes,
    blocks = blocks,
    discs = discs,
    marbles = marbles,
    pool = pool,
    pockets = pockets,
    slot = Color(0x33FFFFFF),
    playable = Gold,
    dimmed = felt.cloth.copy(alpha = 0.55f),
)

val LocalTableColors = staticCompositionLocalOf { Look().colors() }

@Composable
fun GameNightTheme(look: Look = Look(), wording: Wording = LocalWording.current, content: @Composable () -> Unit) {
    val colors = remember(look) { look.colors() }
    val scheme = remember(look.felt) { look.felt.scheme() }

    CompositionLocalProvider(LocalTableColors provides colors, LocalWording provides wording) {
        MaterialTheme(scheme) { Cloth(content) }
    }
}
