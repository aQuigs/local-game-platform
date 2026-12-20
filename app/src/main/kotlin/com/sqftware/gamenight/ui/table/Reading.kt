package com.sqftware.gamenight.ui.table

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView

/** The pile whose cards are laid out over the middle of the table to be read, if any. */
class Reading {
    var pile: PileId? by mutableStateOf(null)

    fun turn(to: PileId) {
        pile = to.takeIf { it != pile }
    }
}

internal val LocalReading = staticCompositionLocalOf { Reading() }

/** Which pile is read at the table of [ui], until something that lies under it is to be touched. */
@Composable
internal fun rememberReading(ui: TableUi): Reading {
    val isAsked = ui.moves.values.flatten().any { it is Move.PointAt && it.word == null && ui.view.pile(it.pile)?.place is PilePlace.Cell }
    val reading = remember(isAsked) { Reading() }
    val isOpen = ui.view.reading(reading.pile) !== ui.view

    BackHandler(enabled = isOpen) { reading.pile = null }
    // Or it would open again by itself with the next cards that lie there
    SideEffect { if (!isOpen) reading.pile = null }

    return reading
}

/** Whether most of its cards, which have words on them, lie under others. A hand has all the room there is already. */
internal val PileView.isToRead: Boolean get() = pieces.count { it is ScannedCard } > 1 && layout != PileLayout.SPREAD

/** With the cards of the pile that is [read] laid out over the middle, as those to choose from are, which come before it. The page's `reading` has it the same. */
internal fun TableView.reading(read: PileId?): TableView {
    val pile = piles.firstOrNull { it.id == read && it.isToRead } ?: return this
    val cells = piles.mapNotNull { it.place as? PilePlace.Cell }.takeIf { cells -> cells.isNotEmpty() && cells.none { it.shade == Shade.CHOICE } } ?: return this

    val over = PilePlace.Cell(0, 0, Shade.CHOICE, cells.maxOf { it.column + it.columns }, cells.maxOf { it.row + it.rows })
    // Its place is kept for it, or all else would move
    val kept = pile.copy(id = PileId("read", pile.id.seat), pieces = emptyList(), sideways = emptySet(), counters = emptyMap())

    return copy(piles = piles.flatMap { if (it.id != read) listOf(it) else listOf(kept, it.copy(layout = PileLayout.SPREAD, place = over, label = "", tally = "", sideways = emptySet())) })
}

/** Opens a pile whose cards are [to be read][isToRead] with a touch that does nothing else, and [closes][isOpen] it with the next. */
@Composable
internal fun Modifier.read(pile: PileView, isOpen: Boolean): Modifier {
    if (!pile.isToRead && !isOpen) return this
    val reading = LocalReading.current

    return clickable(interactionSource = null, indication = null, onClickLabel = stringResource(if (isOpen) R.string.pile_shut else R.string.pile_read)) { reading.turn(pile.id) }
}
