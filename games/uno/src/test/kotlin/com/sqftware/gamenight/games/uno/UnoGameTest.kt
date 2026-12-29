package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** What both decks hold to. */
abstract class UnoGameContract(private val uno: UnoGame) : DeckGameContract<UnoState, ColorCard>(uno) {
    override val seeds = 1L..2L

    /** One that draws as often as it plays takes far too long to be rid of its cards. */
    override fun choose(snapshot: Snapshot, random: Random): Move =
        snapshot.moves.filterIsInstance<Move.Play>().takeIf { random.nextInt(4) > 0 }?.randomOrNull(random) ?: snapshot.moves.random(random)

    override fun pack(players: Int, rules: Rules) = uno.pack(players, rules)

    /** Only a wild is in the deck without a color. */
    override fun unmarked(piece: Piece?) = (piece as? ColorCard)?.copy(color = null)?.takeIf { it in uno.cards } ?: piece

    @Test
    fun seatsRaceOnlyWhileOneCanBeCaught() = everyMatch { match, told -> assertEquals(told, match.state.silent != null && match.able.isNotEmpty(), match.isRace) }

    @Test
    fun everyWildIsPicturedInEachColorItCanBeNamed() {
        val named = uno.cards.filter { it.color == null }.distinct().flatMap { wild -> CardColor.entries.map { wild.copy(color = it) } }

        assertEquals(emptyList<ColorCard>(), named.filterNot { uno.playedWith.pictures(it) })
    }
}

/** What the rules of either deck are tested with. Seat a is in turn, on a red 5. */
abstract class UnoGameTest(private val game: UnoGame) {
    protected val a = Seat(0)
    protected val b = Seat(1)
    protected val c = Seat(2)

    protected val eight = "G1 G2 G3 G4 G6 G7 G8 G9"

    protected fun game(vararg hands: String, deck: String = eight, pile: String = "R5", rules: Rules = Rules.DEFAULT) = game.deal(hands.map(::cards), cards(deck), cards(pile), rules)

    /** What comes of [move], with all that follows by itself. */
    protected open fun UnoState.making(seat: Seat, move: Move): UnoState = game.making(this, seat, move)

    protected fun UnoState.moves(seat: Seat = turn) = game.legalMoves(this, seat)

    protected fun UnoState.words(seat: Seat = turn) = moves(seat).filterIsInstance<Move.Say>().map { it.word }

    protected fun UnoState.playable() = moves().filterIsInstance<Move.Play>().map { table[game.hand(turn)][it.positions.single()] }

    protected fun UnoState.saying(word: String, seat: Seat = turn) = making(seat, moves(seat).single { it is Move.Say && it.word == word })

    /** Draws the cards that [seat] owes one at a time, all of them or only the so many there are. */
    protected fun UnoState.drawing(owed: Int, seat: Seat, cards: Int = owed) =
        (owed downTo owed - cards + 1).fold(this) { state, left -> state.saying("Draw ($left to go)", seat) }

    protected fun UnoState.play(text: String) = moves().first { it is Move.Play && table[game.hand(turn)][it.positions.single()] == card(text) }

    protected fun UnoState.playing(text: String) = making(turn, play(text))

    protected fun UnoState.held(seat: Seat) = table[game.hand(seat)]

    protected fun UnoState.assertTold(text: String, seat: Seat? = null, sound: Sound? = null) = assertEquals(Notice(text, seat, sound), game.notice(this, a))
}

/**
 * Bottom of the pile first, with the color of each before what it is: `R7`, `YS` for a skip, `YA` for a skip everyone, `GR` for a reverse, `GD` for a
 * discard all and `B+2`. Of the wilds, `W` has nothing more to it, `W4` draws, `WR4` reverses too, and `W?` is the roulette.
 */
internal fun cards(text: String) = text.split(" ").filter { it.isNotEmpty() }.map(::card)

internal fun card(text: String): ColorCard {
    val color = CardColor.entries.firstOrNull { it.name.first() == text.first() }
    val number = text.takeLastWhile { it.isDigit() }.toIntOrNull() ?: 0

    val sign = when (text.drop(1).trimEnd { it.isDigit() }) {
        "S" -> CardSign.SKIP
        "A" -> CardSign.SKIP_ALL
        "R" -> if (color == null) CardSign.WILD_REVERSE_DRAW else CardSign.REVERSE
        "D" -> CardSign.DISCARD_ALL
        "+" -> CardSign.PLUS
        "?" -> CardSign.WILD_ROULETTE
        else -> if (color != null) CardSign.NUMBER else if (number > 0) CardSign.WILD_DRAW else CardSign.WILD
    }

    return ColorCard(sign, number, color)
}
