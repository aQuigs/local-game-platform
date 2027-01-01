package com.sqftware.gamenight.games.solitaire

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.games.solitaire.Solitaire.column
import com.sqftware.gamenight.games.solitaire.Solitaire.drawn
import com.sqftware.gamenight.games.solitaire.Solitaire.finish
import com.sqftware.gamenight.games.solitaire.Solitaire.home
import com.sqftware.gamenight.games.solitaire.Solitaire.turn
import com.sqftware.gamenight.games.solitaire.Solitaire.turnBack
import com.sqftware.gamenight.games.solitaire.Solitaire.waste
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.backToYours
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolitaireContractTest : GameContract<SolitaireState>(Solitaire) {
    override val seeds = 1L..2L

    /** Resigns once in so many moves, to see more of a game than its first few. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val resign = EarlyEnd.RESIGNING.ask

        return if (resign in snapshot.moves && random.nextInt(30) == 0) resign else (snapshot.moves - resign).random(random)
    }

    override fun inReach(state: SolitaireState, seat: Seat) = state.seats.map { other ->
        Solitaire.view(state.copy(hands = state.hands.with(seat, state.hands[seat.index].copy(watched = other.takeIf { it != seat }))), seat)
    }

    override fun checks(playthrough: Playthrough<SolitaireState>): List<MatchCheck<SolitaireState>> =
        super.checks(playthrough) + ::everyoneHasAWholePackInOrder + ::nobodySeesAHiddenCardOrOneOfAnotherThatTheyHaveNotSeen

    private fun everyoneHasAWholePackInOrder(match: Match<SolitaireState>, told: String) {
        for (layout in match.state.hands.map { it.layout }) {
            val cards = layout.run { stock + waste + drawn + homes.flatten() + columns.flatMap { it.down + it.up } }

            assertEquals(told, PACK, cards.size)
            assertEquals(told, standardDeck().toSet(), cards.toSet())
            assertTrue(told, layout.columns.all { it.up.isNotEmpty() || it.down.isEmpty() })
            for ((upper, lower) in layout.columns.flatMap { it.up.zipWithNext() }) {
                assertTrue("$told: $lower on $upper", upper.rank.aceLow == lower.rank.aceLow + 1 && upper.suit.isRed != lower.suit.isRed)
            }
            for (home in layout.homes) {
                assertEquals(told, (1..home.size).toList(), home.map { it.rank.aceLow })
                assertTrue(told, home.distinctBy { it.suit }.size <= 1)
            }
        }
    }

    private fun nobodySeesAHiddenCardOrOneOfAnotherThatTheyHaveNotSeen(match: Match<SolitaireState>, told: String) = match.seats.forEach { seat ->
        val hand = match.state.hands[seat.index]
        val hidden = match.state.hands[(hand.watched ?: seat).index].layout.run { stock + columns.flatMap { it.down } }
        val shown = match.snapshot(seat).view.piles.flatMap { it.pieces }.filterIsInstance<Card>()

        assertEquals("$told, $seat", emptyList<Card>(), shown.filter { it in hidden })
        if (hand.ended == null) assertTrue("$told, $seat", shown.all(hand.layout::hasShown))
    }
}

class SolitaireTest {
    private val a = Seat(0)
    private val b = Seat(1)

    /** Columns are written from the top of each, with those that lie face down before a bar. */
    private fun layout(vararg columns: String, stock: String = "", homes: List<String> = emptyList()) = Layout(
        cards(stock),
        List(COLUMNS) { index -> columns.getOrElse(index) { "" }.split("|").map(::cards).let { Column(it.dropLast(1).flatten(), it.last()) } },
        homes = List(HOMES) { cards(homes.getOrElse(it) { "" }) },
    )

    private fun game(layout: Layout, players: Int = 1, rules: Rules = movesShown) = Solitaire.deal(players, layout, rules)

    private fun SolitaireState.making(move: Move, seat: Seat = a) = Solitaire.making(this, seat, move)

    private fun SolitaireState.playing(from: PileId, position: Int, to: PileId) = making(Move.Play(from, listOf(position), to))

    private fun SolitaireState.resigned(seat: Seat = a) = making(EarlyEnd.RESIGNING.ask, seat).making(EarlyEnd.RESIGNING.yes, seat)

    private fun SolitaireState.after(seconds: Int) = (1..seconds).fold(this) { state, _ -> Solitaire.timeUp(state) }

    private fun SolitaireState.shown(pile: PileId) = Solitaire.view(this, a).piles.first { it.id == pile }.pieces

    /** Where seat a may play a card from each pile that it may play one from at all. */
    private fun SolitaireState.plays(): Map<PileId, Set<PileId>> = Solitaire.legalMoves(this, a).filterIsInstance<Move.Play>().groupBy({ it.from }, { it.to }).mapValues { it.value.toSet() }

    private val SolitaireState.layout get() = hands.first().layout
    private val SolitaireState.moves get() = hands.first().moves

    private fun suit(suit: String, last: Int = 13) = "A 2 3 4 5 6 7 8 9 10 J Q K".split(' ').take(last).joinToString(" ") { it + suit }

    /** Only the kings are yet to go home. */
    private val nearlyDone = layout("KC", "KD", "KH", "KS", homes = listOf("C", "D", "H", "S").map { suit(it, last = 12) })

    @Test
    fun everyoneIsDealtTheSameSevenColumnsWithOnlyTheirLastCardsFaceUp() {
        val layouts = Solitaire.start(3, Rules.DEFAULT, seed = 1).hands.map { it.layout }

        assertEquals(1, layouts.distinct().size)
        assertEquals((0..6).map { it to 1 }, layouts.first().columns.map { it.down.size to it.up.size })
        assertEquals(24, layouts.first().stock.size)
    }

    @Test
    fun aColumnTakesACardOneLowerOfTheOtherColorAndAnEmptyOneOnlyAKing() {
        val state = game(layout("7S", "6H", "6S", "8D", "2C KC"))

        assertEquals(
            mapOf(column(a, 0) to setOf(column(a, 3)), column(a, 1) to setOf(column(a, 0)), column(a, 4) to setOf(column(a, 5), column(a, 6))),
            state.plays(),
        )
    }

    @Test
    fun aCardTakesThoseOnItAlongAndTheOneUnderItIsTurnedUp() {
        val state = game(layout("4C 2D | 7S 6H 5S", "8D")).playing(column(a, 0), 2, column(a, 1))

        assertEquals(listOf(Column(cards("4C"), cards("2D")), Column(emptyList(), cards("8D 7S 6H 5S"))), state.layout.columns.take(2))
        assertEquals(1, state.moves)
    }

    @Test
    fun partOfWhatLiesFaceUpCanBePlayed() {
        val state = game(layout("8D 7S 6H", "7C")).playing(column(a, 0), 2, column(a, 1))

        assertEquals(listOf(cards("8D 7S"), cards("7C 6H")), state.layout.columns.take(2).map { it.up })
    }

    @Test
    fun eachSuitGoesHomeInOrderFromItsAceAndItsLastCardCanComeBack() {
        val plays = game(layout("AC", "3S 2H", "2C", "3C", homes = listOf("AH"))).plays()

        assertEquals(setOf(home(a, 1), home(a, 2), home(a, 3)), plays.getValue(column(a, 0)).filterTo(mutableSetOf()) { it.name.startsWith("home") })
        assertEquals(setOf(home(a, 0), column(a, 3)), plays[column(a, 1)])
        assertEquals(setOf(column(a, 2)), plays[home(a, 0)])
    }

    @Test
    fun theDeckIsTurnedOneCardAtATimeAndThenBackOver() {
        val turned = game(layout(stock = "5C 9D")).making(turn(a))
        val all = turned.making(turn(a))
        val over = all.making(turnBack(a))

        assertEquals(listOf(cards("9D"), cards("9D 5C"), emptyList<Card>()), listOf(turned, all, over).map { it.layout.run { waste + drawn } })
        assertFalse(turn(a) in Solitaire.legalMoves(all, a))
        assertEquals(cards("5C 9D"), over.layout.stock)
        assertEquals(3, over.moves)
    }

    @Test
    fun ofThreeTurnedAtATimeTheLastIsPlayedAndThenTheOneUnderIt() {
        val turned = game(layout("6C", "JS", stock = "2C 5D 10H 9S"), rules = movesShown.with(Solitaire.drawOption, 3)).making(turn(a))

        assertEquals(cards("9S 10H 5D"), turned.shown(drawn(a)))
        assertEquals(mapOf(drawn(a) to setOf(column(a, 0))), turned.plays())

        val played = turned.playing(drawn(a), 2, column(a, 0))
        assertEquals(cards("9S 10H"), played.shown(drawn(a)))
        assertEquals(mapOf(drawn(a) to setOf(column(a, 1))), played.plays())

        val again = played.making(turn(a))
        assertEquals(listOf(cards("9S 10H"), cards("2C")), listOf(again.shown(waste(a)), again.shown(drawn(a))))
    }

    @Test
    fun onceAllThoseLastTurnedOverArePlayedTheOneFromBeforeThemCanBe() {
        val state = game(layout("6C", "JS", stock = "5D 10H")).making(turn(a)).making(turn(a))

        assertEquals(mapOf(waste(a) to setOf(column(a, 1))), state.playing(drawn(a), 0, column(a, 0)).plays())
    }

    @Test
    fun onceNothingIsHiddenTheRestGoHomeAtAMoveACard() {
        val finished = game(nearlyDone).after(seconds = 65).making(finish)

        assertFalse(finish in Solitaire.legalMoves(game(nearlyDone.copy(stock = cards("KC"))), a))
        assertEquals(Notice("You did it in 4 moves and 1:05!", sound = Sound.CHEER), Solitaire.view(finished, a).notice)
    }

    @Test
    fun finishingFillsTheHomesThatWereNotStarted() {
        val spades = suit("S").split(' ').reversed().joinToString(" ")

        assertEquals(listOf("H", "S", "C", "D").map { cards(suit(it)) }, layout(spades, homes = listOf(suit("H"), "", suit("C"), suit("D"))).finished().homes)
    }

    @Test
    fun theFewestMovesWinAmongThoseWhoFinishAndThenTheLeastTime() {
        val start = game(nearlyDone, players = 2)
        val longer = start.playing(home(a, 0), 11, column(a, 1)).playing(column(a, 1), 1, home(a, 0))

        assertNull(Solitaire.outcome(longer.making(finish)))
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a)), mapOf(0 to "fewer moves")), Solitaire.outcome(longer.making(finish).after(9).making(finish, b)))
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b)), mapOf(0 to "less time")), Solitaire.outcome(start.making(finish).after(1).making(finish, b)))
        assertEquals(outcomeOf(listOf(setOf(a, b))), Solitaire.outcome(start.making(finish).making(finish, b)))
    }

    @Test
    fun whoeverFinishesBeatsWhoeverDoesNotAndThenTheMostCardsHomeWin() {
        val start = game(nearlyDone, players = 2)
        val stuck = start.playing(column(a, 0), 0, home(a, 0)).resigned().resigned(b)

        assertEquals(outcomeOf(listOf(setOf(b), setOf(a))), Solitaire.outcome(start.resigned().making(finish, b)))
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Solitaire.outcome(stuck))
        assertEquals(Notice("wins with 49 of 52 cards home", a), Solitaire.view(stuck, b).notice)
    }

    @Test
    fun onlyOnceSomeoneIsDoneAreTheOthersWaitedOn() {
        fun SolitaireState.waitedOn() = Solitaire.waitingOn(this, able = seats.toSet())
        val start = game(nearlyDone, players = 2)

        assertEquals(listOf(emptySet(), setOf(b)), listOf(start, start.making(finish)).map { it.waitedOn() })
    }

    @Test
    fun aPlayerCanThinkBetterOfResigning() {
        val asked = game(nearlyDone).making(EarlyEnd.RESIGNING.ask)

        assertEquals(listOf(EarlyEnd.RESIGNING.yes, EarlyEnd.RESIGNING.no), Solitaire.legalMoves(asked, a))
        assertEquals(game(nearlyDone), asked.making(EarlyEnd.RESIGNING.no))
    }

    @Test
    fun anotherPlayersCardsCanBeLookedAtButForThoseNotYetSeenUntilOnesOwnGameIsOver() {
        val ahead = game(layout("AC", stock = "KS"), players = 2).making(turn(b), b).making(Move.Play(column(b, 0), listOf(0), home(b, 0)), b)
        val watching = ahead.making(Move.Point(b))

        assertEquals(cards("AC"), watching.shown(home(b, 0)))
        assertEquals(listOf(null), watching.shown(drawn(b)))
        assertEquals(cards("KS"), ahead.resigned().making(Move.Point(b)).shown(drawn(b)))
        assertEquals(listOf(backToYours), Solitaire.legalMoves(watching, a))
        assertEquals(ahead, watching.making(backToYours))
    }

    @Test
    fun whoeverWatchesSeesTheBoardOfWhoeverIsAheadButForCardsThatSomeoneHasYetToTurnUp() {
        val ahead = game(layout("AC", stock = "KS"), players = 2).making(turn(b), b).making(Move.Play(column(b, 0), listOf(0), home(b, 0)), b)
        fun SolitaireState.watched(pile: PileId) = Solitaire.matchFrom(this, 2).watching.view.pile(pile)?.pieces

        assertEquals(cards("AC"), ahead.watched(home(b, 0)))
        assertEquals(listOf(null), ahead.watched(drawn(b)))
        assertEquals(cards("KS"), ahead.resigned().watched(drawn(b)))
    }

    @Test
    fun everyoneSeesHowFarEachHasGot() {
        val state = game(nearlyDone, players = 2).after(seconds = 65).playing(column(a, 0), 0, home(a, 0)).resigned(b)

        assertEquals(
            listOf(Fact("Time", "1 min"), Fact("Home", "49", setOf(a)), Fact("Moves", "1", setOf(a)), Fact("Home", "48", setOf(b)), Fact("Moves", "0", setOf(b)), Fact("Resigned", seats = setOf(b))),
            Solitaire.view(state, a).facts,
        )
    }
}
