package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

/** A part of the show, from when its set is rolled on until there is nothing left to do or to see in it. */
@Serializable
sealed interface Act {
    /** Who has something to do, unless something happens by itself. */
    val turn: Seat?

    /** What [turn] is to decide. */
    val ask: String

    val notice: Notice

    /** What has been won in it so far, in dollars. */
    val winnings: Map<Seat, Int>

    /** What [turn] may do. */
    fun choices(): List<Choice<Act>>

    /** What happens by itself after a [pause], or null once it is over, or while it waits for its [turn]. */
    fun onward(): Act?

    val pause: Duration

    fun set(): List<PileView>
}

/** A game that the [contestant] plays alone. It is dealt before anyone knows who that will be. */
@Serializable
sealed interface PricingGame : Act {
    val contestant: Seat

    /** All that is priced or won in it. */
    val products: List<Product>

    fun playedBy(seat: Seat): PricingGame
}

internal const val DIGITS = "0123456789"

/** A number of up to [most] digits to type. */
internal fun number(word: String, most: Int) = Move.Write(word, 1, most, signs = DIGITS, letters = false)

/** The choice of a pile that stands for something. */
internal fun flip(pile: PileId) = Move.Flip(pile, pile)

/** A prize, so [tall], and under its name what the announcer says of it, or the doors that it is still behind. Each [of] several has piles of its own. */
internal fun onStage(prize: Product, row: Int = 0, tall: Int = 15, of: String = "", isShut: Boolean = false): List<PileView> = listOf(
    (if (isShut) Panel(PanelMake.DOORS) else Panel(PanelMake.STAGE, prize.name)).at(bare(0, row, 84, tall), PileId("stage$of")),
    Panel(PanelMake.PLAIN, if (isShut) "" else prize.line).at(bare(2, row + tall, 80, 6), PileId("line$of")),
)

internal fun tag(id: String, place: PilePlace.Cell, words: String, lead: String = "", isFaded: Boolean = false) =
    Panel(PanelMake.TAG, words, lead).at(place, PileId(id), isFaded = isFaded)

private val lecterns = listOf(PanelMake.RED_LECTERN, PanelMake.GREEN_LECTERN, PanelMake.GOLD_LECTERN, PanelMake.BLUE_LECTERN)

/** The [index]th lectern from the left. */
internal fun lectern(index: Int, place: PilePlace.Cell, words: String, lead: String, isFaded: Boolean = false) =
    Panel(lecterns[index % lecterns.size], words.ifEmpty { "–" }, lead).at(place, PileId("lectern$index"), isFaded = isFaded)

/** This as it is once it has been rolled so many [times]. */
internal fun Prop.at(place: PilePlace.Cell, label: String, times: Int) =
    PileView(PileId("prop"), label, PileLayout.STACK, listOf(this), place, kind = PieceKind.PROP, rolls = listOf(times))

/** Until it has come to rest, and a moment more. */
internal val Prop.rest: Duration get() = (millis + 400).milliseconds
