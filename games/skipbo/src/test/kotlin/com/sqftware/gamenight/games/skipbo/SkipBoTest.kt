package com.sqftware.gamenight.games.skipbo

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.games.skipbo.SkipBo.builds
import com.sqftware.gamenight.games.skipbo.SkipBo.cleared
import com.sqftware.gamenight.games.skipbo.SkipBo.deck
import com.sqftware.gamenight.games.skipbo.SkipBo.discards
import com.sqftware.gamenight.games.skipbo.SkipBo.hand
import com.sqftware.gamenight.games.skipbo.SkipBo.pass
import com.sqftware.gamenight.games.skipbo.SkipBo.stock
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipBoContractTest : DeckGameContract<SkipBoState, ColorCard>(SkipBo) {
    override val seeds = 1L..2L

    override fun pack(players: Int, rules: Rules) = SkipBo.pack(rules)

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    @Test
    fun aTurnStartsWithAFullHandWhileTheDeckLasts() = everyMatch { match, told ->
        with(match.state) {
            if (match.onward == null && match.outcome == null && isDrawing) assertTrue(told, table[hand(turn)].size == 5 || table[deck].isEmpty())
        }
    }
}

/** Numbers, or `W` for a Skip-Bo, bottom of the pile first. */
private fun cards(text: String) = text.split(" ").filter { it.isNotEmpty() }.map { if (it == "W") ColorCard(CardSign.WILD) else ColorCard(CardSign.NUMBER, it.toInt()) }

private fun upTo(top: Int) = (1..top).joinToString(" ")

/** Seat a is in turn. */
class SkipBoTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private fun game(
        hand: String,
        stock: String = "9 9",
        discards: List<String> = emptyList(),
        builds: List<String> = emptyList(),
        deck: String = "",
        cleared: String = "",
        others: List<String> = listOf("8 8 8 8"),
    ) = SkipBo.settled(
        SkipBo.deal(
            stocks = listOf(cards(stock)) + others.map { cards("9 9 9") },
            hands = (listOf(hand) + others).map(::cards),
            discards = discards.map(::cards),
            builds = builds.map(::cards),
            deck = cards(deck),
            cleared = cards(cleared),
        ),
    )

    private fun SkipBoState.moves() = SkipBo.legalMoves(this, turn)

    /** The top of [from], or the card at [at] in it, on [to]. */
    private fun SkipBoState.card(from: PileId, to: PileId, at: Int = table[from].lastIndex) = Move.Play(from, listOf(at), to)

    private fun SkipBoState.playing(from: PileId, to: PileId, at: Int = table[from].lastIndex) = SkipBo.making(this, turn, card(from, to, at))

    private fun SkipBoState.built() = moves().filterIsInstance<Move.Play>().filter { it.to in builds }

    private fun SkipBoState.assertPile(text: String, pile: PileId) = assertEquals(cards(text), table[pile])

    private fun SkipBoState.assertTold(text: String, seat: Seat? = a) = assertEquals(Notice(text, seat), SkipBo.notice(this, b))

    @Test
    fun everyoneIsDealtAStockAndTheFirstSeatDrawsFive() {
        for (players in SkipBo.players) {
            for ((rule, size) in mapOf(30 to if (players > 4) 20 else 30, 20 to 20, 10 to 10)) {
                val table = SkipBo.settled(Match.start(SkipBo, players, Rules.DEFAULT.with(SkipBo.stockOption, rule), seed = 1).state).table

                assertEquals(List(players) { size }, List(players) { table[stock(Seat(it))].size })
                assertEquals(listOf(5) + List(players - 1) { 0 }, List(players) { table[hand(Seat(it))].size })
                assertEquals((if (players > 6) 324 else 162) - players * size - 5, table[deck].size)
            }
        }
    }

    @Test
    fun aPileIsBuiltFromOneUpwardFromHandStockAndDiscards() {
        val dealt = game("1 3 4", stock = "9 3", discards = listOf("3 5", "5 3"), builds = listOf("1 2"))

        val expected = listOf(dealt.card(hand(a), builds[0], at = 1)) + builds.drop(1).map { dealt.card(hand(a), it, at = 0) } +
            listOf(discards(a)[1], stock(a)).map { dealt.card(it, builds[0]) }
        assertEquals(expected.toSet(), dealt.built().toSet())
        assertEquals(emptyList<Move>(), SkipBo.legalMoves(dealt, b))
    }

    @Test
    fun aSkipBoIsWhateverNumberComesNext() {
        val dealt = game("W 4", builds = listOf("1 2", upTo(11)))
        assertEquals(builds.map { dealt.card(hand(a), it, at = 0) }, dealt.built())

        val played = dealt.playing(hand(a), builds[0], at = 0)
        played.assertTold("plays a Skip-Bo as 3")
        assertEquals(listOf(played.card(hand(a), builds[0])), played.built())
    }

    @Test
    fun theStocksNextCardTurnsUpAtOnce() {
        val played = game("8", stock = "9 2 1").playing(stock(a), builds[0])

        played.assertTold("plays 1 from the stock")
        assertEquals(listOf(null) + cards("2"), SkipBo.view(played, b).piles.single { it.id == stock(a) }.pieces)
        assertEquals(listOf(played.card(stock(a), builds[0])), played.built())
    }

    @Test
    fun aHandPlayedOutIsFilledAgainInTheSameTurn() {
        val played = (1..5).fold(game("1 2 3 4 5", deck = "3 9 9 9 6 9")) { state, _ -> state.playing(hand(a), builds[0], at = 0) }

        played.assertPile("9 6 9 9 9", hand(a))
        assertEquals(played.card(hand(a), builds[0], at = 1), played.built().single())
    }

    @Test
    fun aHandIsFilledAtTheStartOfATurnAndNotInTheMiddleOfOne() {
        val played = game("1 5 5 5 5", deck = "7 7 7").playing(hand(a), builds[0], at = 0)
        played.assertPile("5 5 5 5", hand(a))

        val ended = played.playing(hand(a), discards(a)[2])
        ended.assertTold("discards 5")
        ended.assertPile("5", discards(a)[2])
        assertEquals(b, ended.turn)
        ended.assertPile("8 8 8 8 7", hand(b))
    }

    @Test
    fun aPileThatReachesTwelveIsSeenAndThenClearedAway() {
        val dealt = game("W 5", builds = listOf(upTo(11)), deck = "7 7 7 7")
        val complete = SkipBo.play(dealt, a, dealt.card(hand(a), builds[0], at = 0))
        complete.assertPile("${upTo(11)} W", builds[0])

        val swept = SkipBo.settled(complete)
        swept.assertPile("", builds[0])
        swept.assertPile("${upTo(11)} W", cleared)
    }

    @Test
    fun theClearedPilesBecomeTheDeckOnceItRunsOut() {
        val dealt = game("5", cleared = upTo(12), discards = listOf("6 6"))

        dealt.assertTold("The cleared piles are shuffled into a new deck", seat = null)
        assertEquals((1..12).toList(), (dealt.table[deck] + dealt.table[hand(a)].drop(1)).map { it.number }.sortedBy { it })
        dealt.assertPile("", cleared)
        dealt.assertPile("6 6", discards(a)[0])
    }

    @Test
    fun whoeverHasNothingToDrawOrDiscardPlaysOnOrPasses() {
        val dealt = game("", discards = listOf("1"))
        assertEquals(dealt.built() + pass, dealt.moves())
        assertEquals(4, dealt.built().size)

        val passed = SkipBo.making(dealt, a, pass)
        passed.assertTold("passes")
        assertEquals(b, passed.turn)
        assertTrue(pass !in passed.moves())
    }

    @Test
    fun allButTheStocksBecomeTheDeckOnceEveryHandIsEmptyAndNobodyCanPlay() {
        val stuck = game("", stock = "8 9 9", discards = listOf("5 6", "7"), builds = listOf("1 2"), others = listOf(""))

        stuck.assertTold("Nobody can play, so everything but the stocks is shuffled", seat = null)
        assertEquals(setOf(1, 2, 5, 6, 7), stuck.table[hand(a)].map { it.number }.toSet())
        stuck.assertPile("9 8 9", stock(a))

        val playable = game("", discards = listOf("5 6", "3"), builds = listOf("1 2"), others = listOf(""))
        assertEquals(listOf(playable.card(discards(a)[1], builds[0]), pass), playable.moves())
        assertEquals(listOf(pass), SkipBo.making(playable, a, pass).moves())
    }

    @Test
    fun itIsStillASeatsTurnWhileAPileIsClearedAway() {
        val dealt = game("W 5", builds = listOf(upTo(11)))
        val complete = SkipBo.play(dealt, a, dealt.card(hand(a), builds[0], at = 0))

        assertEquals(setOf(a), SkipBo.waitingOn(complete, emptySet()))
    }

    @Test
    fun whoeverPlaysAllOfAStockWinsAndTheOthersArePlacedByWhatIsLeftOfTheirs() {
        val dealt = game("5", stock = "1", others = listOf("", "", ""))
        val uneven = dealt.copy(table = dealt.table.moveTop(stock(b), 2, discards(b)[0]).moveTop(stock(Seat(3)), 1, discards(b)[1]))
        assertNull(SkipBo.outcome(uneven))

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b), setOf(Seat(3)), setOf(Seat(2)))), SkipBo.outcome(uneven.playing(stock(a), builds[0])))
    }
}
