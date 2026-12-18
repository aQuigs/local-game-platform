package com.sqftware.gamenight.games.handsandfeet

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.PICK_UP
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.canIGoOut
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.deck
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.discard
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.drawn
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.hand
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.no
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.partnersOption
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.place
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.startOver
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.yes
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandsAndFeetContractTest : CardGameContract<HandsAndFeetState>(HandsAndFeet) {
    override val seeds = 1L..2L

    override fun pack(players: Int, rules: Rules) = pack(HandsAndFeet.decks(players, rules), jokers = true)

    override fun asOnTable(pile: PileView) = if (pile.id.name.startsWith("meld")) pile.copy(label = "Book", layout = PileLayout.ROW) else pile

    /** Cards played at random seldom make a book, and nobody would ever go out. */
    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.playing(random)
}

/**
 * The move of a player with some sense, from what its seat sees: it picks up when it can, lays every book it can while each stays right, with a wild
 * only to make or finish a dirty one, and discards what it needs least. Before its team lays down, it starts laying only what makes the minimum. Now and then it does anything at all.
 */
private fun Snapshot.playing(random: Random): Move {
    val any = moves.random(random).let { if (it is Move.Play && it.most != null) it.copy(positions = it.positions.shuffled(random).take(random.nextInt(1, it.most!! + 1)).sorted()) else it }
    val plays = moves.filterIsInstance<Move.Play>()

    return when {
        random.nextInt(20) == 0 -> any
        yes in moves -> if (random.nextInt(4) > 0) yes else no
        canIGoOut in moves && random.nextInt(3) == 0 -> canIGoOut
        else -> plays.firstOrNull { it.word == PICK_UP }
            ?: moves.firstOrNull { it is Move.Flip || it == nextRound }
            ?: plays.firstOrNull { it.most == null && it.to != discard }
            ?: laying(plays)
            ?: discarding(plays)
            ?: startOver.takeIf { it in moves }
            ?: any
    }
}

private fun Snapshot.cardsOf(pile: PileId) = view.pile(pile)?.pieces.orEmpty().filterIsInstance<Card>()

private fun Snapshot.laying(plays: List<Move.Play>): Move.Play? {
    val from = plays.firstOrNull()?.from ?: return null
    val held = cardsOf(from)
    val minimum = view.facts.firstOrNull { it.label == "Lay down" && from.seat in it.seats }?.value?.toInt()
    val books = plays.filter { it.most != null && it.to != discard }
    val sensible = books.mapNotNull { play -> play.sensible(held, cardsOf(play.to)) }
    val planned = held.planned().flatten()

    // Laying down, it starts only with the minimum in hand, and keeps two cards
    val isLaying = minimum == null || startOver in moves || planned.sumOf { it.points } >= minimum && planned.size <= held.size - 2

    return sensible.maxByOrNull { it.positions.size }?.takeIf { isLaying }
}

/** The books in a hand: every rank of three naturals or more, or two and a wild. */
private fun List<Card>.planned(): List<List<Card>> {
    val wilds = filter { it.isWild }.iterator()
    val naturals = filterNot { it.isWild || it.rank == Rank.THREE }.groupBy { it.rank }.values

    return naturals.filter { it.size >= 2 }.mapNotNull { if (it.size >= 3) it else if (wilds.hasNext()) it + wilds.next() else null }
}

/** What of [held] it plays to a book of [there]: a new book from its plan, or naturals and, while the book is dirty and has room, wilds. */
private fun Move.Play.sensible(held: List<Card>, there: List<Card>): Move.Play? {
    val most = checkNotNull(most)
    val chosen = if (there.isEmpty()) {
        held.positionsOf(held.planned().firstOrNull().orEmpty()).takeIf { it.size in 3..most }
    } else {
        val naturals = positions.filterNot { held[it].isWild }
        val room = minOf(3, there.count { !it.isWild } + naturals.size) - there.count { it.isWild }
        val wilds = if (there.none { it.isWild }) emptyList() else positions.filter { held[it].isWild }.take(minOf(room, 7 - there.size - naturals.size).coerceAtLeast(0))
        (naturals + wilds).take(most).sorted()
    }

    return chosen?.takeIf { it.isNotEmpty() }?.let { copy(positions = it) }
}

/** Threes first, red ones before black, then a card it holds fewest of, but never a wild while it has anything else. */
private fun Snapshot.discarding(plays: List<Move.Play>): Move.Play? {
    val discards = plays.filter { it.to == discard }
    val held = cardsOf(discards.firstOrNull()?.from ?: return null)

    return discards.minBy { play ->
        val card = held[play.positions.single()]
        when {
            card.rank == Rank.THREE -> if (card.suit.isRed) -2 else -1
            card.isWild -> 1_000
            else -> held.count { it.rank == card.rank } * 10 + card.points / 10
        }
    }
}

/** Seat a is in turn. */
class HandsAndFeetTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val sevenEights = "8S 8H 8D 8C 8S 8H 8D"

    /** Three clean books and three dirty ones. */
    private val sixBooks = listOf(sevenEights, "9S 9H 9D 9C 9S 9H 9D", "10S 10H 10D 10C 10S 10H 10D", "JS JH JD JC 2C 2D *S", "QS QH QD QC 2C 2D *S", "KS KH KD KC 2C 2D *S")

    /** Seat a's turn, against b alone unless more hands are given, with the books laid by a's team and by the next. A foot of none is one already picked up. */
    private fun game(
        vararg hands: String,
        feet: List<String>? = null,
        deck: String = "5C 6C 7C 8C 9C 10C",
        pile: String = "",
        books: List<String> = emptyList(),
        others: List<String> = emptyList(),
        round: Int = 1,
    ): HandsAndFeetState {
        val all = if (hands.size == 1) listOf(hands[0], "KS KH QD") else hands.toList()

        return HandsAndFeet.deal(all.map(::cards), (feet ?: all.map { "4C 5D 6H" }).map(::cards), cards(deck), cards(pile), listOf(books.map(::cards), others.map(::cards)), round)
    }

    /** Seat a's turn, drawn already, in its foot with [held], against b alone, with its team's [books]. */
    private fun inFoot(held: String, books: List<String> = sixBooks, round: Int = 1) = game(held, "KS", feet = listOf("", "4C"), books = books, round = round).copy(drawn = true)

    /** Where the next book of the seat in turn goes. */
    private val HandsAndFeetState.next get() = books.getValue(teams.first { turn in it }).last()

    private fun HandsAndFeetState.moves(seat: Seat = turn) = HandsAndFeet.legalMoves(this, seat)

    private fun HandsAndFeetState.make(move: Move, seat: Seat = turn) = HandsAndFeet.making(this, seat, move)

    private fun HandsAndFeetState.drawing() = make(Move.Flip(deck, hand(turn), "Draw two"))

    /** Where [text] lies in the hand of the seat in turn. */
    private fun HandsAndFeetState.at(text: String) = table[hand(turn)].positionsOf(cards(text))

    private fun HandsAndFeetState.play(text: String, to: PileId, word: String? = null) = Move.Play(hand(turn), at(text), to, word = word)

    private fun HandsAndFeetState.laying(text: String, to: PileId) = make(play(text, to))

    private fun HandsAndFeetState.discarding(text: String) = laying(text, discard)

    private fun HandsAndFeetState.offers(move: Move, seat: Seat = turn) = moves(seat).any { it.covers(move) }

    /** What the seat in turn is told of trying [move] while the table hides which moves are legal. */
    private fun HandsAndFeetState.refusal(move: Move) = HandsAndFeet.tries(this, turn).first { it.move.covers(move) }.refusal(move)

    private val HandsAndFeetState.mayDiscard get() = moves().any { it is Move.Play && it.to == discard }

    /** What the seat in turn is told. */
    private val HandsAndFeetState.told get() = HandsAndFeet.notice(this, turn)?.text

    private fun HandsAndFeetState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun HandsAndFeetState.facts(seat: Seat = turn) = HandsAndFeet.view(this, seat).facts

    /** What is wrong once a, laid down already, lays [text] as a new book, or null once it may discard. */
    private fun wrongWith(text: String) = game("$text 5C 6D", books = listOf("KS KH KD")).drawing().laying(text, place(2)).let { if (it.mayDiscard) null else it.told }

    @Test
    fun aBookIsOfOneRankWithTwoNaturalsAndNoMoreWildsThanThose() {
        assertNull(wrongWith("8S 8H 2C"))
        assertNull(wrongWith("8S 8H 2C 2D"))
        assertEquals("A book needs 3 cards, 2 of them natural", wrongWith("8S 2C 2D"))
        assertEquals("A book needs 3 cards, 2 of them natural", wrongWith("8S 8H"))
        assertEquals("A book can't mix 8s and 9s", wrongWith("8S 9S 9H"))
        assertEquals("Wild cards can't outnumber the naturals in your 8s", wrongWith("8S 8H 2C 2D *H"))
    }

    @Test
    fun aBookClosesAtSevenAndTakesNoWildsAfter() {
        val closed = game("8S 8H 8D 8C 2C 2D *H 5D 6D", books = listOf("KS KH KD")).drawing().laying("8S 8H 8D 8C 2C 2D *H", place(2))
        assertEquals("closes a dirty book of 8s", closed.told)
        assertEquals("its black top card says it is dirty", "" to PileLayout.STACK, HandsAndFeet.view(closed, b).pile(place(2))!!.run { label to layout })
        assertFalse("its top card is black", closed.table[place(2)].last().suit.isRed)

        assertEquals("Your 8s close at 7, so no more wild cards", wrongWith("8S 8H 8D 8C 2C 2D *H 2S"))

        // A wild may go in while the book has room, though naturals take it past 7 in the same play
        val roomy = game("8S 8H 2D 2S 5D 6D", books = listOf("8S 8H 8D 8C 2C")).drawing().laying("8S 8H 2D 2S", place(1))
        assertTrue(roomy.mayDiscard)
        val full = game("8S 8H 2D 2S 5D 6D", books = listOf("8S 8H 8D 8C 8S 2C")).drawing().laying("8H 2D 2S", place(1))
        assertEquals("Your 8s close at 7, so no more wild cards", full.told)
    }

    @Test
    fun aClosedBookTakesMoreNaturalsButNotWildsNorThrees() {
        val ready = game("8C 2C 3H 6D", books = listOf(sevenEights)).drawing()

        assertEquals(listOf(ready.at("8C")), ready.moves().filterIsInstance<Move.Play>().filter { it.to == place(1) }.map { it.positions })
        assertTrue(ready.moves().filterIsInstance<Move.Play>().filter { it.to == place(2) }.none { ready.at("3H").single() in it.positions })

        val added = ready.laying("8C", place(1))
        assertEquals(8, added.table[place(1)].size)
        assertEquals("its red top card says it is clean", "", HandsAndFeet.view(added, a).pile(place(1))!!.label)
        assertTrue("its top card is red", added.table[place(1)].last().suit.isRed)
        val black = game("5C 6D", books = listOf("8S 8C 8S 8C 8S 8C 8S")).drawing()
        assertEquals("with no red card to top it, it says so", "Clean", HandsAndFeet.view(black, a).pile(place(1))!!.label)

        val grown = game("5C 6D", books = listOf("$sevenEights 8C")).drawing()
        assertTrue("a book grown past 7 in an earlier turn is still right", grown.mayDiscard)
        assertEquals(Fact("Clean", "1", setOf(a)), grown.facts().first { it.label == "Clean" })
    }

    @Test
    fun theFirstPlayLaysDownTheRoundsMinimumInOneTurnOverAsManyPlaysAsItTakes() {
        val ready = game("10S 10H 10D 10C 10S 10H 10D 4S 4H 4D 4C 5C", round = 2).drawing()
        assertEquals(Fact("Lay down", "90", setOf(a)), ready.facts().last { a in it.seats })

        val tens = ready.laying("10S 10H 10D 10C 10S 10H 10D", place(1))
        assertFalse(tens.mayDiscard)
        assertEquals("70 of the 90 points to lay down", tens.told)

        val laidDown = tens.laying("4S 4H 4D 4C", tens.next)
        assertTrue(laidDown.mayDiscard)
        val over = laidDown.discarding("5C")
        assertEquals(listOf(Fact("Clean", "1", setOf(a)), Fact("Dirty", "0", setOf(a))), over.facts(a).filter { a in it.seats }.drop(1))

        val again = tens.make(startOver)
        assertEquals(ready.table, again.table)
        assertTrue(again.mayDiscard)
    }

    @Test
    fun theMinimumGrowsEachRound() {
        for ((round, isEnough) in listOf(1 to true, 2 to false)) {
            assertEquals(isEnough, game("AS AH AD 5C", round = round).drawing().laying("AS AH AD", place(1)).mayDiscard)
        }
        assertEquals(listOf("50", "90", "120", "150"), (1..4).map { round -> game("5C", round = round).facts().first { it.label == "Lay down" }.value })
    }

    @Test
    fun aPairOfTheTopDiscardTakesTheTopFiveAndLaysThePairAndTheTopCardInOneBook() {
        val dealt = game("AS AH", books = listOf("KS KH KD"), pile = "4C 5S 6S 7S 8S 9S AD")
        val picked = dealt.make(dealt.play("AS AH", place(2), PICK_UP))

        picked.assertPile("AS AH AD", place(2))
        picked.assertPile("4C 5S", discard)
        assertEquals(cards("6S 7S 8S 9S").toSet(), picked.table[hand(a)].toSet())
        assertEquals(3, picked.discarding("6S").table[hand(a)].size)

        val intoBook = game("AS AH 5C", books = listOf("AC AD AH"), pile = "5S AD")
        intoBook.make(intoBook.play("AS AH", place(1), PICK_UP)).assertPile("AC AD AH AS AH AD", place(1))
        assertFalse("not to another team's", intoBook.offers(intoBook.play("AS AH", place(3), PICK_UP)))
    }

    @Test
    fun aThreeOnTopBlocksAPickup() {
        val blocked = game("3S 3H 5C", pile = "AS 3C")

        assertEquals(listOf(Move.Flip(deck, hand(a), "Draw two")), blocked.moves())
        assertEquals("A three blocks the discards", blocked.refusal(blocked.play("3S 3H", place(1), PICK_UP)))
    }

    @Test
    fun aPickupBeforeLayingDownCountsTowardTheMinimumAndCanBeTakenBack() {
        val dealt = game("AS AH 5C", pile = "4C 5S AD", round = 2)
        val picked = dealt.make(dealt.play("AS AH", place(1), PICK_UP))
        assertEquals("60 of the 90 points to lay down", picked.told)

        val back = picked.make(startOver)
        back.assertPile("4C 5S AD", discard)
        assertEquals(listOf(Move.Flip(deck, hand(a), "Draw two")), back.moves())
        assertEquals(dealt.table, back.table)
    }

    @Test
    fun aPickupOnceLaidDownIsNotTakenBack() {
        val dealt = game("AS AH 5C 6D", pile = "4C 5S AD", books = listOf("KS KH KD"))
        val picked = dealt.make(dealt.play("AS AH", place(2), PICK_UP))

        assertFalse(startOver in picked.moves())
        assertTrue(picked.mayDiscard)
    }

    @Test
    fun aPickupThatEmptiesTheHandLaysDownEnoughAndGoesIntoTheFoot() {
        assertTrue(game("AS AH", pile = "AD").run { offers(play("AS AH", place(1), PICK_UP)) })
        assertFalse(game("AS AH", pile = "AD", round = 2).run { offers(play("AS AH", place(1), PICK_UP)) })

        val dealt = game("AS AH", pile = "AD", feet = listOf("4C 5D 6H", ""))
        val footed = dealt.make(dealt.play("AS AH", place(1), PICK_UP))
        footed.assertPile("4C 5D 6H", hand(a))
        assertTrue(footed.mayDiscard)
        assertFalse(startOver in footed.moves())
    }

    @Test
    fun inTheFootAPickupKeepsTwoCardsUnlessItsSeatCanGoOut() {
        val partners = listOf("4C", "KS", "QS", "JS")
        fun pickup(held: String, pile: String) = game(held, *partners.drop(1).toTypedArray(), feet = listOf("", "4C", "4C", "4C"), pile = pile).run { offers(play("AS AH", place(1), PICK_UP)) }

        assertFalse(pickup("AS AH", "9S AD"))
        assertTrue(pickup("AS AH", "8S 9S AD"))
        assertFalse("alone too", game("AS AH", "KS", feet = listOf("", "4C"), pile = "9S AD").run { offers(play("AS AH", place(1), PICK_UP)) })
        assertTrue("but to go out", game("AS AH", "KS", feet = listOf("", "4C"), pile = "9S AD", books = sixBooks).run { offers(play("AS AH", place(7), PICK_UP)) })
    }

    @Test
    fun aPlayThatEmptiesTheHandGoesStraightIntoTheFootAndTheTurnGoesOn() {
        val footed = game("8S 8H 8D", deck = "5C 6C 8C 8S", books = listOf("KS KH KD")).drawing().laying("8S 8H 8D 8C 8S", place(2))

        assertEquals(a, footed.turn)
        footed.assertPile("4C 5D 6H", hand(a))
        assertTrue(footed.mayDiscard)
        assertFalse(startOver in footed.moves())

        // Not before the minimum is laid down
        val short = game("4S 4H", deck = "5C 6C 4D 4C").drawing()
        assertFalse(short.offers(short.play("4S 4H 4D 4C", place(1))))
        assertTrue(short.offers(short.play("4S 4H 4D", place(1))))
    }

    @Test
    fun aDiscardThatEmptiesTheHandPicksUpTheFootForTheNextTurn() {
        val over = game("5C", deck = "9D 9H 6C 7C", books = listOf("6S 6H 6D", "7S 7H 7D")).drawing().laying("6C", place(1)).laying("7C", place(2)).discarding("5C")

        assertEquals(b, over.turn)
        over.assertPile("4C 5D 6H", hand(a))
        assertEquals("discards the 5♣ and picks up their foot", HandsAndFeet.notice(over, b)?.text)
    }

    @Test
    fun aPartnerAnswersCanIGoOutAndOnlyAYesLetsTheLastCardGo() {
        val dealt = game("5C KH", "4C", "4C", "4C", feet = listOf("", "4C", "4C", "4C"), books = sixBooks).copy(drawn = true)
        assertTrue(canIGoOut in dealt.moves())
        assertFalse(canIGoOut in inFoot("5C KH").moves())

        val asked = dealt.make(canIGoOut)
        assertEquals(emptyList<Move>(), asked.moves(a))
        assertEquals(listOf(yes, no), asked.moves(c))

        val out = asked.make(yes, c).laying("KH", place(6)).discarding("5C")
        assertEquals(a, out.wentOut)

        val refused = asked.make(no, c)
        assertFalse(canIGoOut in refused.moves())
        assertFalse(refused.offers(refused.play("KH", place(6))))
        assertEquals("Your partner said no", refused.refusal(refused.play("KH", place(6))))
    }

    @Test
    fun goingOutTakesThreeCleanAndThreeDirtyBooks() {
        val out = inFoot("5C").discarding("5C")
        assertEquals(Step.OVER, out.step)
        assertEquals(Notice("goes out!", a, Sound.CHEER), out.notice)

        val short = inFoot("5C", sixBooks.dropLast(1))
        assertFalse(short.mayDiscard)
        assertEquals("Close 3 clean and 3 dirty books to go out", short.refusal(short.play("5C", discard)))

        // Nor is all but the last card of a foot laid but to go out
        val laying = inFoot("8C 5C")
        assertTrue(laying.offers(laying.play("8C", place(1))))
        val notYet = inFoot("8C 5C", sixBooks.dropLast(1))
        assertEquals("Close 3 clean and 3 dirty books to go out", notYet.refusal(notYet.play("8C", place(1))))
    }

    @Test
    fun aWildDiscardSendsTheWholePileUnderTheDrawPile() {
        val over = game("2C 5D", deck = "KS QS", pile = "4C 5C", books = listOf("KS KH KD")).copy(drawn = true).discarding("2C")

        assertEquals(b, over.turn)
        over.assertPile("", discard)
        over.assertPile("2C 5C 4C KS QS", deck)
    }

    @Test
    fun aShortDrawPileGetsTheDiscardsButTheNewestFiveUnderItUnshuffled() {
        val drawn = game("5D", deck = "KS", pile = "4C 5C 6C 7C 8C 9C 10C").drawing()

        drawn.assertPile("6C 7C 8C 9C 10C", discard)
        drawn.assertPile("5C", deck)
        drawn.assertPile("5D KS 4C", hand(a))
        assertEquals("turns the discards over and draws two", drawn.told)

        game("5D", deck = "", pile = "4C 5C 6C").drawing().assertPile("6C", discard)
    }

    @Test
    fun theRoundEndsWhenNobodyCanDrawTwoThoughALoneDiscardCouldBePickedUp() {
        val over = game("5C 6D", "5S 5H", deck = "7H 8H").drawing().discarding("5C")

        assertEquals(Step.OVER, over.step)
        assertNull(over.wentOut)
    }

    @Test
    fun anotherTeamGoesOutAndYoursScoresItsBooksLessWhatItHolds() {
        val dealt = game("5C", "3H AS", feet = listOf("", ""), books = sixBooks, others = listOf(sevenEights, "JS JH JD JC 2C 2D *S", "9S 9H 9D 9C"))
        val over = dealt.copy(drawn = true, exact = setOf(a)).discarding("5C")

        assertEquals(mapOf(setOf(a) to 3 * 500 + 3 * 300 + 300 + 100, setOf(b) to 500), over.scores)
        assertEquals(listOf("2800", "500"), over.facts().filter { it.label == "This round" }.map { it.value })
    }

    @Test
    fun partnersSitAcrossAtFourAndSixAndEveryoneElsePlaysAlone() {
        fun teams(players: Int, rules: Rules = Rules.DEFAULT) = HandsAndFeet.start(players, rules, seed = 1).teams.map { team -> team.map { it.index }.toSet() }

        assertEquals(listOf(setOf(0, 2), setOf(1, 3)), teams(4))
        assertEquals(listOf(setOf(0, 3), setOf(1, 4), setOf(2, 5)), teams(6))
        assertEquals(List(4) { setOf(it) }, teams(4, Rules.DEFAULT.with(partnersOption, false)))
        for (players in listOf(2, 3, 5)) assertEquals(List(players) { setOf(it) }, teams(players))

        assertEquals(listOf(5, 7, 5, 11, 7), (2..6).map { HandsAndFeet.start(it, Rules.DEFAULT, seed = 1).table.cards.size / 54 })
    }

    @Test
    fun tiedHighCardsFlipAgainAndJokersAreHighest() {
        val cut = HandsAndFeet.deal(List(3) { emptyList() }, deck = cards("5C *H KS KH 4D")).copy(step = Step.CUT, cutting = seats(3).toSet())
        val tied = cut.make(Move.Flip(deck, drawn(a), "Flip"), a).make(Move.Flip(deck, drawn(b), "Flip"), b).make(Move.Flip(deck, drawn(c), "Flip"), c)

        assertEquals(setOf(b, c), tied.cutting)
        assertEquals("It's a tie, so {1} and {2} flip again", tied.notice?.text)

        val settled = tied.make(Move.Flip(deck, drawn(b), "Flip"), b).make(Move.Flip(deck, drawn(c), "Flip"), c)
        assertEquals(b, settled.starter)
        assertEquals(Step.GRAB, settled.step)
        assertEquals(5, settled.table[deck].size)
    }

    @Test
    fun eachGrabIsSquaredTo22AndGoesLeftAsAHandAndAFoot() {
        val grabbing = HandsAndFeet.start(3, Rules.DEFAULT, seed = 1).let { HandsAndFeet.onward(it.copy(cutting = emptySet(), starter = b))!! }
        val grabbed = seats(3).fold(grabbing) { state, seat -> state.make(Move.Flip(deck, HandsAndFeet.grab(seat), "Grab"), seat) }

        assertEquals(Step.PLAY, grabbed.step)
        assertEquals(b, grabbed.turn)
        assertEquals(List(3) { 11 }, seats(3).map { grabbed.table[hand(it)].size })
        assertEquals(List(3) { 11 }, seats(3).map { grabbed.table[HandsAndFeet.foot(it)].size })
        assertEquals(7 * 54 - 66, grabbed.table[deck].size + grabbed.table[discard].size)
    }

    @Test
    fun theLastRoundEndsTheGameWithItsStats() {
        val dealt = inFoot("5C", round = 4)
        val results = HandsAndFeet.results(dealt, 2, a to dealt.play("5C", discard))

        assertEquals(listOf(3, 0), results.line("Clean books"))
        assertEquals(listOf(1, 0), results.line("Went out"))
    }
}
