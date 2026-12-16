package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.pieces
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** What tells a move that is only set aside for its seat's next turn from one made now: a blue of its own, never the gold of those. */
internal val Ahead = Color(0xFF6CB8FF)

const val PREMOVE_TAG = "premove"

/**
 * What the seat here may set aside for its next turn while it waits, each by making its first move, and the one it has [queued] until
 * [onTakeBack]. There are none where seats share a device.
 */
class Premoves(private val offered: List<Premove> = emptyList(), val queued: Premove? = null, val onTakeBack: () -> Unit = {}) {
    val areOffered: Boolean get() = offered.isNotEmpty()

    /** What making [move] sets aside, if anything. */
    fun startedBy(move: Move): Premove? = offered.firstOrNull { it.first.covers(move) }?.startingWith(move)

    fun offers(move: Move): Boolean = startedBy(move) != null

    /** Whether the piece at [place] is one that what is set aside starts with. */
    fun holds(place: PiecePlace): Boolean = queued?.first?.pieces?.contains(place) == true

    /** Whether what is set aside starts by putting its pieces on [pile]. */
    fun aims(pile: PileId): Boolean = (queued?.first as? Move.Play)?.to == pile

    /** How a button that makes [move] tells that it only sets it aside: edged in [Ahead], and filled with it once it has. Null for any other. */
    @Composable
    fun look(move: Move?): Pair<ButtonColors, BorderStroke?>? = when {
        move == null -> null
        move == queued?.first -> ButtonDefaults.buttonColors(Ahead, LocalTableColors.current.cardInk) to null
        offers(move) -> ButtonDefaults.outlinedButtonColors(contentColor = Ahead) to BorderStroke(1.5.dp, Ahead)
        else -> null
    }
}

internal val LocalPremoves = compositionLocalOf { Premoves() }

/** What rings all that a seat can touch: gold for what it does now, and [Ahead] while it can only set a move aside. */
internal val touchable: Color
    @Composable get() = if (LocalPremoves.current.areOffered) Ahead else LocalTableColors.current.playable

/** Says [what] is set aside, and takes it back at a touch. */
@Composable
internal fun PremoveChip(what: String, onTakeBack: () -> Unit, modifier: Modifier = Modifier) {
    val ink = LocalTableColors.current.cardInk

    // Drawn smaller than it can be touched, to fit where a seat's hint is
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        InputChip(
            selected = true,
            onClick = onTakeBack,
            label = { Text(stringResource(R.string.premove, what), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.hint) },
            modifier = modifier.height(MaterialTheme.typography.hint.height() + 4.dp).testTag(PREMOVE_TAG),
            trailingIcon = { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.premove_take_back), Modifier.size(InputChipDefaults.IconSize)) },
            colors = InputChipDefaults.inputChipColors(selectedContainerColor = Ahead, selectedLabelColor = ink, selectedTrailingIconColor = ink),
        )
    }
}
