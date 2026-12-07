package com.sqftware.gamenight.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** What a card and the cloth under it are painted with; the Material scheme has no roles for these. */
@Immutable
data class TableColors(
    val cardFace: Color,
    val cardInk: Color,
    val cardRed: Color,
    val cardBack: Color,
    val cardBackPattern: Color,
    val cardEdge: Color,
    /** An empty place where a pile sits. */
    val slot: Color,
    /** Rings what the player may touch now. */
    val playable: Color,
    /** Laid over a card that cannot be played now, among others that can. */
    val dimmed: Color,
)

private val Felt = Color(0xFF14432E)
private val FeltRaised = Color(0xFF1C5A3F)
private val Cream = Color(0xFFFBF7EC)
private val Ink = Color(0xFF1E1B16)
private val Gold = Color(0xFFE6B95C)
private val Outline = Color(0xFF6FA287)

// One look in light and dark: a card table is the same cloth at any hour
private val Scheme = darkColorScheme(
    primary = Gold,
    onPrimary = Ink,
    secondary = Cream,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF2F7354),
    onSecondaryContainer = Cream,
    background = Felt,
    onBackground = Cream,
    surface = Felt,
    onSurface = Cream,
    surfaceVariant = FeltRaised,
    onSurfaceVariant = Color(0xFFCFE3D6),
    surfaceContainer = FeltRaised,
    surfaceContainerHigh = FeltRaised,
    surfaceContainerHighest = Color(0xFF256B4C),
    outline = Outline,
    // Around an outlined button, where anything fainter is lost against the cloth
    outlineVariant = Outline,
)

private val Colors = TableColors(
    cardFace = Cream,
    cardInk = Ink,
    cardRed = Color(0xFFC0362C),
    cardBack = Color(0xFF2B3A67),
    cardBackPattern = Color(0xFF4A5C94),
    cardEdge = Color(0xFFB9B2A0),
    slot = Color(0x33FFFFFF),
    playable = Gold,
    dimmed = Felt.copy(alpha = 0.55f),
)

val LocalTableColors = staticCompositionLocalOf { Colors }

@Composable
fun GameNightTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTableColors provides Colors) {
        MaterialTheme(colorScheme = Scheme) {
            // A surface stretches what is directly on it, which would undo a test's smaller screen
            Surface(Modifier.fillMaxSize()) { Box { content() } }
        }
    }
}
