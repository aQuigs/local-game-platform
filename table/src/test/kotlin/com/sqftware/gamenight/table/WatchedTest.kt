package com.sqftware.gamenight.table

import com.sqftware.gamenight.cards.cards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchedTest {
    private val hand = PileId("hand", Seat(0))
    private val pile = PileId("pile")

    private fun table(vararg piles: PileView, notice: Notice? = null, facts: List<Fact> = emptyList()) = TableView(piles.toList(), notice, facts)

    private fun pile(vararg pieces: Piece?, id: PileId = pile, label: String = "") = PileView(id, label, PileLayout.ROW, pieces.toList())

    @Test
    fun aFaceIsShownWhereEverySeatSeesItAndLiesFaceDownWhereAnySeatSeesItSo() {
        val (seven, king) = cards("7H KS")

        val watched = watched(listOf(table(pile(seven, king)), table(pile(seven, null))), before = null)

        assertEquals(listOf(seven, null), watched.piles.single().pieces)
    }

    @Test
    fun aSoldierWhoseRankOneSeatSeesShowsFromBehind() {
        val marshal = Soldier(Dye.RED, SoldierRole.MARSHAL)

        val watched = watched(listOf(table(pile(marshal)), table(pile(Soldier(Dye.RED)))), before = null)

        assertEquals(listOf(Soldier(Dye.RED)), watched.piles.single().pieces)
    }

    @Test
    fun aTokenOnlyOneSeatMayLookAtShowsItsBack() {
        val back = Token(1, "Kanohi")
        val hau = Token(2, "Kanohi Hau", back = back)

        val watched = watched(listOf(table(pile(hau, id = hand)), table(pile(back, id = hand))), before = null)

        assertEquals(listOf(back), watched.piles.single().pieces)
        assertEquals(listOf(hau), watched(listOf(table(pile(hau)), table(pile(hau))), before = null).piles.single().pieces)
    }

    @Test
    fun aPileThatSeatsSeeWithDifferentFacesStaysAsItWasUntilTheyAgree() {
        val (seven, king) = cards("7H KS")
        val before = table(pile(seven))

        assertEquals(before.piles, watched(listOf(table(pile(seven)), table(pile(king))), before).piles)
        assertEquals(emptyList<PileView>(), watched(listOf(table(pile(seven)), table(pile(king))), before = null).piles)
        assertEquals(listOf(king), watched(listOf(table(pile(king)), table(pile(king))), before).piles.single().pieces)
    }

    @Test
    fun aHandIsLaidOutAsTheOthersSeeIt() {
        val (seven) = cards("7H")

        val watched = watched(listOf(table(PileView(hand, "Hand", PileLayout.SPREAD, listOf(seven))), table(pile(seven, id = hand))), before = null)

        assertEquals(PileLayout.ROW, watched.piles.single().layout)
    }

    @Test
    fun aHandledHandThatIsHeldOutToOneSeatLiesAsTheRestSeeIt() {
        val inHand = PileView(hand, "Hand", PileLayout.SPREAD, listOf(null, null), isHandled = true)
        val heldOut = inHand.copy(id = PileId("offered"), layout = PileLayout.ROW, place = PilePlace.Owned(Seat(0)))

        assertEquals(listOf(inHand), watched(listOf(table(inHand.copy(pieces = cards("7H KS"))), table(heldOut)), before = null).piles)
    }

    @Test
    fun handsThatEachSeatHasOnTheBoardButForItsOwnLieAtTheirSeatsWithTheRestMovedUp() {
        val hands = seats(3).map { PileView(PileId("hand", it), "Hand", PileLayout.SPREAD, listOf(null)) }
        val views = seats(3).map { seat ->
            val others = hands - hands[seat.index]

            table(hands[seat.index], *others.mapIndexed { row, it -> it.copy(place = PilePlace.Cell(0, row, Shade.BARE)) }.toTypedArray(), pile(id = PileId("name", others.first().id.seat)).copy(place = PilePlace.Cell(1, 0, Shade.BARE)), pile().copy(place = PilePlace.Cell(0, 2, Shade.BARE)))
        }

        assertEquals((hands + pile().copy(place = PilePlace.Cell(0, 0, Shade.BARE))).toSet(), watched(views, before = null).piles.toSet())
    }

    @Test
    fun whatEachSeatHasNearestToItselfOnABoardLiesAsTheFirstSeesIt() {
        val views = seats(2).map { seat -> table(*seats(2).map { pile(cards("7H").single(), id = PileId("reserve", it)).copy(place = PilePlace.Cell(0, if (it == seat) 9 else 0, Shade.BARE)) }.toTypedArray()) }

        assertEquals(views.first().piles, watched(views, before = null).piles)
    }

    @Test
    fun whatIsLeftFromBeforeMakesWayForWhatEverySeatNowSeesInItsPlace() {
        fun at(column: Int, name: String) = pile(id = PileId(name)).copy(place = PilePlace.Cell(column, 0, Shade.BARE))
        val before = table(at(0, "one"), at(1, "two"))

        assertEquals(before.piles, watched(listOf(table(at(0, "one")), before), before).piles)
        assertEquals(listOf(at(1, "one")), watched(listOf(table(at(1, "one")), table(at(1, "one"), at(2, "two"))), before).piles)
    }

    @Test
    fun onAPrintedBoardAHandOnItAndTheRestLieWhereTheyArePrinted() {
        val hand = PileView(PileId("hand", Seat(1)), "Hand", PileLayout.SPREAD, listOf(null))
        val across = hand.copy(place = PilePlace.Cell(0, 9, Shade.BARE))
        val space = pile().copy(place = PilePlace.Cell(0, 5, Shade.BARE))
        val views = listOf(across, hand).map { TableView(listOf(space, it), board = PrintedBoard.REICHSTAG) }

        assertEquals(listOf(space, across), watched(views, before = null).piles)
    }

    @Test
    fun aPileThatLoomsForSomeSeatsLiesWhereTheOthersSeeIt() {
        val lit = Tower(3, picture = TowerPicture.GOLD_KEY, isOut = true)
        val out = PileView(pile, "Tower", PileLayout.STACK, listOf(lit), PilePlace.Looming, kind = PieceKind.PROP)
        val dark = out.copy(pieces = listOf(lit.unlit), place = PilePlace.Cell(0, 0))

        assertEquals(dark, watched(listOf(table(out), table(dark)), before = null).piles.single())
    }

    @Test
    fun aBoardLiesAsTheFirstSeatSeesItWithNothingToLookAtClosely() {
        val (seven) = cards("7H")
        val views = List(2) { seat -> TableView(listOf(PileView(pile, "", PileLayout.ROW, listOf(seven), PilePlace.Cell(seat, 0))), turned = seat + 1, closely = PilePlace.Cell(0, 0)) }

        assertEquals(views.first().copy(closely = null), watched(views, before = null))
    }

    @Test
    fun aPileMissingFromSomeViewStaysAsItWasAndOneInNoneIsGone() {
        val (seven) = cards("7H")
        val before = table(pile(seven))

        assertEquals(before.piles, watched(listOf(table(pile(seven)), table()), before).piles)
        assertEquals(emptyList<PileView>(), watched(listOf(table(), table()), before).piles)
    }

    @Test
    fun anEmptyPlaceThatOnlySomeSeeIsGoneIfItIsTheirOwnAndElseStaysSoThatNobodyIsToldWhoSeesIt() {
        val (seven) = cards("7H")

        assertEquals(emptyList<PileView>(), watched(listOf(table(pile(id = hand)), table()), before = table(pile(seven, id = hand))).piles)
        assertEquals(listOf(pile()), watched(listOf(table(pile()), table()), before = table(pile())).piles)
    }

    @Test
    fun aBoardIsCoveredOnlyWithWhatEverySeatSeesOnIt() {
        val (seven, king) = cards("7H KS")
        val square = pile(seven, id = PileId("square")).copy(place = PilePlace.Cell(0, 0))
        val cover = pile(id = PileId("cover")).copy(place = PilePlace.Cell(0, 0, Shade.CHOICE))
        fun covered(shown: Piece) = table(square, pile(shown).copy(place = PilePlace.Cell(1, 0, Shade.CHOICE)), cover)

        assertEquals(listOf(square), watched(listOf(covered(seven), covered(king)), before = null).piles)
        assertEquals(covered(king), watched(listOf(covered(king), covered(king)), before = null))
    }

    @Test
    fun aPileIsAsLongAsTheLongestAndAFaceThatOnlySomeSeeIsNotShown() {
        val (seven, king) = cards("7H KS")
        // As a hat that its owner sees by sort, and the other as so many dice
        val own = PileView(hand, "Hat", PileLayout.SPREAD, listOf(seven, king), counts = listOf(2, 1))
        val theirs = PileView(hand, "Hat", PileLayout.STACK, listOf(null, null, null))

        val watched = watched(listOf(table(own), table(theirs)), before = null).piles.single()

        assertEquals(theirs, watched)
        assertEquals(emptyList<PileView>(), watched(listOf(table(pile(seven, king)), table(pile(seven))), before = null).piles)
    }

    @Test
    fun whatSeatsSeeDifferentlyOfAPileTheyAgreeOnIsLeftOutAndSecretsAlways() {
        val (seven) = cards("7H")
        val mine = PileView(pile, "Point 1", PileLayout.COLUMN, listOf(seven), glow = mapOf(0 to Glow.MOVED), secret = listOf(seven))
        val yours = PileView(pile, "Point 24", PileLayout.COLUMN, listOf(seven), glow = mapOf(0 to Glow.MOVED))

        assertEquals(PileView(pile, "", PileLayout.COLUMN, listOf(seven), glow = mapOf(0 to Glow.MOVED)), watched(listOf(table(mine), table(yours)), before = null).piles.single())
    }

    @Test
    fun aSpotToBetOnShowsWhatEveryoneHasBetThereAsOthersBets() {
        fun spot(chips: List<Int>, theirs: List<Int>) = PileView(pile, "Pass", PileLayout.STACK, emptyList(), kind = PieceKind.CASINO_CHIP, chips = chips, theirs = theirs, paid = 5)

        val watched = watched(listOf(table(spot(chips(5), chips(25))), table(spot(chips(25), chips(5)))), before = null).piles.single()

        assertEquals(PileView(pile, "Pass", PileLayout.STACK, emptyList(), kind = PieceKind.CASINO_CHIP, theirs = chips(30)), watched)
        assertEquals(emptyList<PileView>(), watched(listOf(table(spot(chips(5), emptyList())), table(spot(emptyList(), emptyList()))), before = null).piles)
    }

    @Test
    fun aNoticeIsShownWhileEverySeatHasItAndKeptWhileAnyStillDoes() {
        val won = Notice("wins", Seat(0), Sound.CHEER)
        val lost = Notice("wins", Seat(0), Sound.BUST)
        val asked = Notice("Resign the game?")

        assertEquals(won, watched(listOf(table(notice = won), table(notice = won)), before = null).notice)
        assertEquals(Notice("wins", Seat(0)), watched(listOf(table(notice = won), table(notice = lost)), before = null).notice)
        assertEquals(won, watched(listOf(table(notice = asked), table(notice = won)), before = table(notice = won)).notice)
        assertNull(watched(listOf(table(notice = asked), table()), before = table(notice = won)).notice)
    }

    @Test
    fun factsAreThoseEverySeatHasWithPartnersSaidOfTheSideAndNeverASecret() {
        val score = Fact("Points", "5", setOf(Seat(0), Seat(2)))
        val mine = TableView(emptyList(), facts = listOf(Fact("Points", "5", setOf(Seat(0))), Fact("Bid", "3", isSecret = true)), partners = setOf(Seat(2)))
        val dealer = Fact("Dealer", seats = setOf(Seat(1)))

        assertEquals(listOf(score), watched(listOf(mine, table(facts = listOf(score, Fact("Bid", "3", isSecret = true)))), before = null).facts)
        assertEquals(listOf(dealer), watched(listOf(table(facts = listOf(dealer)), table()), before = table(facts = listOf(dealer))).facts)
    }

    @Test
    fun whatEverySeatIsToldAlikeIsShownOrElseWhatWasAndNothingThatIsOneSeatsOwn() {
        val sheet = Sheet(listOf(SheetLine("Total", listOf("3", "5"), sum = true)))
        val asked = TableView(emptyList(), sheet = sheet, ask = "Your turn", hasKeyboard = true, draws = 1, partners = setOf(Seat(1)), holdsTaps = false, ticks = 100)

        assertEquals(TableView(emptyList(), sheet = sheet, ticks = 100), watched(listOf(asked, asked), before = null))
        val earlier = TableView(emptyList(), sheet = Sheet(listOf(SheetLine("Total", listOf("0", "0"), sum = true))))
        assertEquals(earlier, watched(listOf(TableView(emptyList(), sheet = sheet), TableView(emptyList())), earlier))
    }
}
