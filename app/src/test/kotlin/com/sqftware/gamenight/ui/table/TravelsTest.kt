package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Soldier
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.table.dominoes
import com.sqftware.gamenight.table.faces
import com.sqftware.gamenight.ui.pieces.bills
import org.junit.Assert.assertEquals
import org.junit.Test

class TravelsTest {
    private val three = Card(Rank.THREE, Suit.CLUBS)
    private val seven = Card(Rank.SEVEN, Suit.HEARTS)
    private val king = Card(Rank.KING, Suit.SPADES)

    private fun table(vararg piles: Pair<String, List<Card?>>) = TableView(piles.map { (name, cards) -> PileView(PileId(name), name, PileLayout.ROW, cards) })

    private fun backs(count: Int) = List<Card?>(count) { null }

    private infix fun String.at(position: Int) = PiecePlace(PileId(this), position)

    private fun assertTravels(before: TableView, now: TableView, vararg travels: Pair<PiecePlace, PiecePlace>) = assertEquals(travels.toMap(), travels(before, now))

    @Test
    fun aCardSeenBothTimesTravelsFromWhereItLay() =
        assertTravels(table("hand" to listOf(three, seven, king), "pile" to listOf()), table("hand" to listOf(three, king), "pile" to listOf(seven)), ("pile" at 0) to ("hand" at 1))

    @Test
    fun aCardThatOnlyChangesPlaceInItsPileDoesNotTravel() = assertTravels(table("hand" to listOf(three, seven)), table("hand" to listOf(seven, three)))

    @Test
    fun aDrawnCardTravelsFromTheTopOfItsDeck() =
        assertTravels(table("deck" to backs(5), "hand" to listOf(king)), table("deck" to backs(4), "hand" to listOf(three, king)), ("hand" at 0) to ("deck" at 4))

    @Test
    fun aCardPlayedFromAHandNobodyElseSeesTravelsFromThatHand() =
        assertTravels(table("theirs" to backs(5), "pile" to listOf(king)), table("theirs" to backs(4), "pile" to listOf(king, three)), ("pile" at 1) to ("theirs" at 4))

    @Test
    fun aCardNobodySawTravelsFromTheGapItLeaves() {
        val dealt = table("row" to backs(3), "pile" to listOf())
        val one = table("row" to backs(2), "pile" to listOf(king)).withGaps(PileId("row"), 0)
        val two = table("row" to backs(1), "pile" to listOf(king, three)).withGaps(PileId("row"), 0, 1)

        assertTravels(dealt, one, ("pile" at 0) to ("row" at 0))
        assertTravels(one, two, ("pile" at 1) to ("row" at 0))
    }

    @Test
    fun ofTwoCardsAlikeTheOneThatLeavesAGapTravels() =
        assertTravels(table("row" to listOf(seven, seven, king), "pile" to listOf()), table("row" to listOf(seven, king), "pile" to listOf(seven)).withGaps(PileId("row"), 0), ("pile" at 0) to ("row" at 0))

    @Test
    fun ofTwoCardsAlikeTheOnePlayedTravels() {
        val (before, now) = table("hand" to listOf(seven, king, seven), "pile" to listOf()) to table("hand" to listOf(seven, king), "pile" to listOf(seven))

        for (played in listOf("hand" at 0, "hand" at 2)) assertEquals(mapOf(("pile" at 0) to played), travels(before, now, setOf(played)))
    }

    @Test
    fun handsThatChangeSeatsGoWhole() {
        fun hands(vararg sources: String?, mine: List<Card?>, left: Int, right: Int) = table("mine" to mine, "left" to backs(left), "right" to backs(right))
            .run { copy(piles = piles.zip(sources) { pile, source -> pile.copy(sources = listOfNotNull(source?.let(::PileId))) }) }

        val before = hands(null, null, null, mine = listOf(three, seven), left = 1, right = 2)
        val now = hands("right", "mine", "left", mine = listOf(king, seven), left = 2, right = 1)

        assertTravels(before, now, ("mine" at 0) to ("right" at 0), ("mine" at 1) to ("right" at 1), ("left" at 0) to ("mine" at 0), ("left" at 1) to ("mine" at 1), ("right" at 0) to ("left" at 0))
        assertEquals(listOf(three, seven, null), listOf("left" at 0, "left" at 1, "right" at 0).map(facesOnTheWay(before, now)::get))
        assertTravels(now, now)
    }

    /** A card in a row, one like it over a die where it [isThere], and what that shows. */
    private fun telling(die: Int, isThere: Boolean = true, isAdded: Boolean = false, rolls: List<Int> = emptyList()): TableView {
        fun cell(name: String, piece: Piece?, kind: PieceKind, vararg sources: String) =
            PileView(PileId(name), "", PileLayout.STACK, listOfNotNull(piece), PilePlace.Cell(0, 0), kind = kind, sources = sources.map(::PileId))

        val card = cell("card", king.takeIf { isThere }, PieceKind.CARD, "row").copy(tally = "+1")
        return table("row" to listOf(seven, king)).run { copy(piles = piles + card + cell("die", Die(die), PieceKind.DIE, *if (isAdded) arrayOf("side", "card") else arrayOf("side")).copy(rolls = rolls)) }
    }

    @Test
    fun aCardLikeOneOfItsSourceComesFromThere() {
        assertTravels(telling(3, isThere = false), telling(3), ("card" at 0) to ("row" at 1))
        assertTravels(telling(3), telling(3))
    }

    @Test
    fun aDieGoesHomeToWhereOneThatIsThrownLay() {
        val four = OddDie(DieShape.FOUR, Dye.YELLOW, "4")
        val twenty = OddDie(DieShape.TWENTY, Dye.RED)
        fun dice(home: List<Piece>, ring: List<Piece>) = TableView(
            listOf(
                PileView(PileId("home"), "", PileLayout.ROW, home, kind = PieceKind.DIE, rolls = home.map { 1 }, sources = listOf(PileId("ring"), PileId("other"))),
                PileView(PileId("ring"), "", PileLayout.STACK, ring, kind = PieceKind.DIE),
            ),
        )

        assertTravels(dice(listOf(twenty), listOf(four)), dice(listOf(four, twenty.copy(face = "17")), emptyList()), ("home" at 0) to ("ring" at 0))
    }

    @Test
    fun aDieIsTurnedByWhatIsAddedToItButNotAsItIsRolled() {
        assertEquals(listOf(Adding("+1", PileId("card"), PileId("die"))), addings(telling(3), telling(4, isAdded = true)))
        assertEquals("once", emptyList<Adding>(), addings(telling(4, isAdded = true), telling(4, isAdded = true)))
        assertEquals("not to one that was not there", emptyList<Adding>(), addings(table(), telling(4, isAdded = true)))

        assertEquals(mapOf(("die" at 0) to Die(3)), turnedOver(telling(3), telling(4, isAdded = true)))
        assertEquals("rolled", emptyMap<PiecePlace, Piece>(), turnedOver(telling(3), telling(4, rolls = listOf(1))))
    }

    @Test
    fun aGoalIsLitOnceItIsWonOrLostWhereItLay() {
        fun goals(vararg glow: Pair<Int, Glow>, deck: Deck? = Deck.GOALS, pieces: List<Piece?> = listOf(Print.FLUSH, Print.STRAIGHT).faces) =
            TableView(listOf(PileView(PileId("goals"), "", PileLayout.ROW, pieces, deck = deck, glow = mapOf(*glow))))
        val won = 0 to Glow.WON

        assertEquals(mapOf(("goals" at 1) to Glow.WON), lit(goals(won), goals(won, 1 to Glow.WON)))
        assertEquals(mapOf(("goals" at 0) to Glow.THREATENED), lit(goals(won), goals(0 to Glow.THREATENED)))
        assertEquals("only marked, or no more", emptyMap<PiecePlace, Glow>(), lit(goals(won), goals(1 to Glow.MOVED)))
        assertEquals("another goal", emptyMap<PiecePlace, Glow>(), lit(goals(pieces = listOf(Print.STRAIGHT).faces), goals(won)))
        assertEquals("not a goal", emptyMap<PiecePlace, Glow>(), listOf(king).let { lit(goals(deck = null, pieces = it), goals(won, deck = null, pieces = it)) })
    }

    @Test
    fun aPieceGoesToAnotherPlaceInItsOwnRowOnlyWherePlacesAreNumbered() {
        fun row(vararg prints: Print?, isNumbered: Boolean = true) =
            TableView(listOf(PileView(PileId("row"), "", PileLayout.ROW, prints.map { print -> print?.let(::PrintedCard) }, isNumbered = isNumbered)))
        val (flush, straight, kicker) = listOf(Print.FLUSH, Print.STRAIGHT, Print.KICKER)
        val swapped = mapOf(("row" at 0) to ("row" at 2), ("row" at 2) to ("row" at 0))

        assertEquals(swapped, reordered(row(flush, straight, kicker), row(kicker, straight, flush)))
        assertEquals("nor does one hidden", emptyMap<PiecePlace, PiecePlace>(), reordered(row(null, straight), row(null, straight)))
        assertEquals("no place there means anything", emptyMap<PiecePlace, PiecePlace>(), reordered(row(flush, kicker, isNumbered = false), row(kicker, flush, isNumbered = false)))
        assertEquals("all are put in order", mapOf(("row" at 0) to ("row" at 0), ("row" at 2) to ("row" at 1)), reordered(row(flush, straight, isNumbered = false), row(flush, kicker, straight)))
    }

    @Test
    fun aPieceThatIsHiddenWhereItLiesHasNotBeenTurnedOver() {
        fun board(kind: PieceKind, piece: Piece?) = TableView(listOf(PileView(PileId("cell"), "", PileLayout.STACK, listOf(piece), PilePlace.Cell(0, 0), kind = kind)))

        assertEquals(emptyMap<PiecePlace, Piece>(), turnedOver(board(PieceKind.PIN, Orb(Dye.RED)), board(PieceKind.PIN, null)))
        assertEquals(emptyMap<PiecePlace, Piece>(), turnedOver(board(PieceKind.SOLDIER, Soldier(Dye.RED, SoldierRole.SPY)), board(PieceKind.SOLDIER, Soldier(Dye.RED))))
    }

    @Test
    fun aPieceNeverTravelsFromWhereOneOfAnotherKindLay() {
        fun only(name: String, kind: PieceKind) = TableView(listOf(PileView(PileId(name), "", PileLayout.STACK, listOf(null), kind = kind)))

        assertTravels(only("face", PieceKind.PORTRAIT), only("question", PieceKind.PHRASE))
    }

    @Test
    fun aCardNeverTravelsFromWhereOneOfAnotherDeckLay() {
        fun only(name: String, deck: Deck) = TableView(listOf(PileView(PileId(name), "", PileLayout.ROW, listOf(null), deck = deck)))

        assertTravels(only("vote", Deck.TABLEAU), only("role", Deck.LOYALTY))
    }

    @Test
    fun aCardDrawnOutOfSightTravelsToo() =
        assertTravels(table("deck" to backs(5), "theirs" to backs(2)), table("deck" to backs(4), "theirs" to backs(3)), ("theirs" at 2) to ("deck" at 4))

    @Test
    fun aCardTurnedOverWhereItLiesDoesNotTravel() = assertTravels(table("column" to backs(1)), table("column" to listOf(three)))

    @Test
    fun aCardPlayedAndAnotherDrawnEachTravel() = assertTravels(
        table("deck" to backs(5), "hand" to listOf(three, seven), "pile" to listOf()),
        table("deck" to backs(4), "hand" to listOf(seven, king), "pile" to listOf(three)),
        ("pile" at 0) to ("hand" at 0),
        ("hand" at 1) to ("deck" at 4),
    )

    @Test
    fun theCardsOfATrickTravelEachFromItsOwnPlaceToWhereTheyAreHidden() = assertTravels(
        table("mine" to listOf(three), "theirs" to listOf(seven), "won" to backs(2)),
        table("mine" to listOf(), "theirs" to listOf(), "won" to backs(4)),
        ("won" at 2) to ("mine" at 0),
        ("won" at 3) to ("theirs" at 0),
    )

    @Test
    fun aCardDrawnAsATrickIsTakenStillTravelsFromTheDeck() = assertTravels(
        table("won" to listOf(), "deck" to backs(5), "trick" to listOf(three), "hand" to listOf()),
        table("won" to backs(1), "deck" to backs(4), "trick" to listOf(), "hand" to listOf(king)),
        ("won" at 0) to ("trick" at 0),
        ("hand" at 0) to ("deck" at 4),
    )

    @Test
    fun aCardThatEndsUpHiddenIsSeenOnItsWayOnlyWhereItCanHaveGoneNowhereElse() {
        fun seen(before: TableView, now: TableView) = facesOnTheWay(before, now).values.filterNotNull().toSet()

        assertEquals("a trick taken", setOf(three, seven), seen(table("trick" to listOf(three, seven), "won" to backs(2)), table("trick" to listOf(), "won" to backs(4))))
        assertEquals(
            "the last of a deck laid face down, and the deck made anew of what was won",
            emptySet<Piece>(),
            seen(table("deck" to backs(1), "won" to listOf(three, seven, king), "stake" to listOf()), table("deck" to backs(3), "won" to listOf(), "stake" to backs(1))),
        )
    }

    @Test
    fun cardsAlikeTravelEachFromItsOwnPlaceInTheOrderTheyLie() = assertTravels(
        table("mine" to listOf(seven), "theirs" to listOf(three, seven), "won" to listOf()),
        table("mine" to listOf(), "theirs" to listOf(three), "won" to listOf(seven, seven)),
        ("won" at 0) to ("mine" at 0),
        ("won" at 1) to ("theirs" at 1),
    )

    @Test
    fun aCardPlayedOnOneLikeItTravelsToTheTop() =
        assertTravels(table("hand" to listOf(seven), "pile" to listOf(seven)), table("hand" to listOf(), "pile" to listOf(seven, seven)), ("pile" at 1) to ("hand" at 0))

    @Test
    fun aCardDrawnThatIsLikeOneAlreadySeenTravelsFromTheDeck() =
        assertTravels(table("deck" to backs(5), "hand" to listOf(seven)), table("deck" to backs(4), "hand" to listOf(seven, seven)), ("hand" at 1) to ("deck" at 4))

    @Test
    fun chipsGoFromThePlaceThatHasFewerToTheOneThatHasMoreAndNeverFromABetOnAHand() {
        fun table(stack: List<Int>, pot: List<Int>, hand: List<Int>) = TableView(
            listOf("stack" to stack, "pot" to pot).map { (name, chips) -> PileView(PileId(name), "", PileLayout.STACK, emptyList(), chips = chips) } +
                PileView(PileId("hand"), "Hand", PileLayout.ROW, emptyList(), chips = hand),
        )

        val before = table(stack = listOf(5, 5), pot = listOf(1), hand = listOf(25))

        assertEquals(listOf(Payment(PileId("stack"), PileId("pot"), listOf(1, 1, 1))), payments(before, table(stack = listOf(5, 1, 1), pot = listOf(1, 1, 1, 1), hand = emptyList())))
        assertEquals(emptyList<Payment>(), payments(before, table(stack = listOf(25, 5, 5), pot = listOf(1), hand = emptyList())))
    }

    @Test
    fun cashGoesBetweenSeatsAndWhatNoneOfThemGainsOrLosesIsTheBanks() {
        fun bills(from: PileId, to: PileId, vararg worths: Int) = Payment(from, to, worths.toList(), money = Money.BILLS)
        fun paid(vararg now: Int) = payments(TableView(emptyList(), cash = listOf(1500, 1500, 100)), TableView(emptyList(), cash = now.toList()))
        val (ann, bea, cat) = List(3) { purse(Seat(it)) }
        val bank = purse(seat = null)

        assertEquals("rent", listOf(bills(ann, bea, 20, 5, 1)), paid(1474, 1526, 100))
        assertEquals("a property", listOf(bills(ann, bank, 100, 100, 100, 50)), paid(1150, 1500, 100))
        assertEquals("passing GO", listOf(bills(bank, cat, 100, 100)), paid(1500, 1500, 300))
        assertEquals("from each of the others", listOf(bills(ann, cat, 10), bills(bea, cat, 10)), paid(1490, 1490, 120))
        assertEquals("nothing", emptyList<Payment>(), paid(1500, 1500, 100))
        assertEquals("the first of a game", emptyList<Payment>(), payments(TableView(emptyList()), TableView(emptyList(), cash = listOf(1500))))
    }

    @Test
    fun penniesGoAsPenniesAndTellHowManyToWhom() {
        fun table(vararg cash: Int) = TableView(emptyList(), cash = cash.toList(), inPennies = true)
        val (ann, bea) = List(2) { purse(Seat(it)) }

        assertEquals(listOf(Payment(ann, bea, listOf(1, 1, 1), Money.PENNIES)), payments(table(5, 0), table(2, 3)))
        assertEquals("no more than are told apart", List(6) { 1 }, payments(table(12, 0), table(2, 0)).single().worths)
        assertEquals(mapOf(Seat(0) to -3, Seat(1) to 3), gains(table(5, 0), table(2, 3)))
        assertEquals("not of what isn't in them", emptyMap<Seat, Int>(), gains(TableView(emptyList(), cash = listOf(5)), TableView(emptyList(), cash = listOf(2))))
    }

    @Test
    fun onlySoManyBillsAreDrawnWhateverAnotherPhoneSends() {
        assertEquals(List(6) { 500 }, bills(Int.MAX_VALUE))
        assertEquals(emptyList<Int>(), bills(Int.MIN_VALUE))
    }

    /** Dice at seat [at], or in the middle, each by its face or null where it is not seen. */
    private fun dice(at: Int?, vararg faces: Int?) = PileView(PileId("dice", at?.let(::Seat)), "", PileLayout.ROW, faces.map { it?.let(::Die) }, kind = PieceKind.DIE)

    @Test
    fun diceNeverTravelThoughABidLooksLikeTheDiceItIsOn() =
        assertTravels(TableView(listOf(dice(0, 5, 2), dice(null))), TableView(listOf(dice(0, 5, 2), dice(null, 5, 5))))

    @Test
    fun diceAreRolledWhereTheyHaveBeenMoreOftenThanBeforeWhateverTheyShow() {
        fun rolled(before: PileView, now: PileView) = rolled(TableView(listOf(before)), TableView(listOf(now))).map { it.position }
        val once = dice(0, 5, 2, 3).copy(rolls = listOf(1, 1, 1))

        assertEquals("one kept, and one that fell as it lay", listOf(1, 2), rolled(once, dice(0, 5, 2, 6).copy(rolls = listOf(1, 2, 2))))
        assertEquals("hidden, and one fewer", listOf(0, 1), rolled(once, dice(0, null, null).copy(rolls = listOf(2, 2))))
        assertEquals("a bid is only set down", emptyList<Int>(), rolled(dice(null, 5), dice(null, 6, 6)))
        assertEquals("the first of a game", listOf(0, 1, 2), rolled(dice(0, null, null, null).copy(rolls = listOf(0, 0, 0)), once))
        assertEquals("only put there, to be rolled", emptyList<Int>(), rolled(once, dice(0, null, null, null, null)))
        assertEquals("and then rolled", listOf(0, 1, 2), rolled(dice(0, null, null, null), once))
    }

    @Test
    fun aPileTakenWholeTravelsCardByCardFromItsPlace() = assertTravels(
        table("pile" to listOf(three, seven), "hand" to listOf(king)),
        table("pile" to listOf(), "hand" to listOf(king, three, seven)),
        ("hand" at 1) to ("pile" at 0),
        ("hand" at 2) to ("pile" at 1),
    )

    @Test
    fun theLineTravelsWhereItsFirstDoubleIsToBeInTheMiddle() {
        val line = DominoLine(Domino(6, 4), left = dominoes("6-1"), right = dominoes("4-2 2-5"), spins = true)
        fun view(line: DominoLine, held: String) = TableView(line.views() + dominoPile(PileId("hand"), "", PileLayout.SPREAD, dominoes(held)))

        assertTravels(
            view(line, "5-5"),
            view(line.adding(Domino(5, 5), DominoLine.RIGHT), ""),
            ("start" at 0) to ("hand" at 0),
            ("left" at 0) to ("right" at 1),
            ("left" at 1) to ("right" at 0),
            ("left" at 2) to ("start" at 0),
            ("left" at 3) to ("left" at 0),
        )
    }

    @Test
    fun aDominoThatMakesRoomForADoubleIsLaidAnewWhereItWas() {
        fun view(right: String) = TableView(DominoLine(Domino(6, 6), right = dominoes(right)).views())

        assertEquals(emptySet<PiecePlace>(), relaid(view("6-4"), view("6-4 4-2")))
        assertEquals(setOf("right" at 1), relaid(view("6-4 4-2"), view("6-4 4-2 2-2")))
    }
}
