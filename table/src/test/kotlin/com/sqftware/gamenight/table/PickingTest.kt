package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The table offers what the legal moves allow and nothing else, whatever game they come from. */
class PickingTest {
    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val unseen = PileId("unseen", ann)
    private val laid = PileId("laid", ann)
    private val heap = PileId("heap")
    private val other = PileId("other")

    private val three = Card(Rank.THREE, Suit.CLUBS)
    private val sevens = listOf(Card(Rank.SEVEN, Suit.HEARTS), Card(Rank.SEVEN, Suit.SPADES))
    private val nine = Card(Rank.NINE, Suit.DIAMONDS)

    /** A hand of 3, 7, 7, 9 over three cards nobody sees, beside a heap. */
    private fun view(inHand: List<Card?> = listOf(three) + sevens + nine, onHeap: List<Card?> = listOf(Card(Rank.SIX, Suit.CLUBS))) = TableView(
        listOf(
            PileView(hand, "Hand", PileLayout.SPREAD, inHand),
            PileView(unseen, "Unseen", PileLayout.ROW, listOf(null, null, null)),
            PileView(laid, "Laid", PileLayout.ROW, emptyList()),
            PileView(heap, "Heap", PileLayout.STACK, onHeap),
            PileView(other, "Other", PileLayout.STACK, emptyList()),
        ),
    )

    private fun play(vararg positions: Int, from: PileId = hand, to: PileId = heap) = Move.Play(from, positions.toList(), to)

    /** Either seven, both of them, or the nine: the three beats nothing. */
    private val aboveTheSix = listOf(play(1), play(2), play(1, 2), play(3))

    /** Touches cards one after another, as a player does, each against what the touch before it left picked. */
    private fun touching(moves: List<Move>, vararg positions: Int, pile: PileId = hand, view: TableView = view()): Offer =
        positions.fold(Offer(view, moves)) { offer, position -> Offer(view, moves, offer.touch(pile, position)) }

    @Test
    fun aTouchOnWhatIsAskedForPointsAtItAtOnce() {
        val pointsAt = Move.PointAt(heap, 0)
        val offer = Offer(view(), listOf(pointsAt, play(1)))

        assertEquals(pointsAt, offer.playing(heap, 0))
        assertNull("which is no way to play one", offer.playing(hand, 1))
        assertEquals("nor is the whole of its pile touched", emptyMap<PileId, Move>(), offer.touches)
    }

    @Test
    fun aPieceWithWordsForItIsPickedAndHasAButtonForEach() {
        val words = listOf("Give 1", "Give 5").map { Move.PointAt(unseen, 1, it) }
        val offered = words + Move.PointAt(unseen, 2, "Use") + play(1) + play(2)
        val picked = touching(offered, 1, pile = unseen)

        assertEquals(emptyList<Move>(), Offer(view(), offered).wanted)
        assertNull(Offer(view(), offered).playing(unseen, 1))
        assertFalse(Offer(view(), offered).canTouch(unseen, 0))
        assertEquals(words, picked.wanted)
        assertEquals("touching it again puts it back", emptyList<Move>(), touching(offered, 1, 1, pile = unseen).wanted)
        assertEquals("another is picked in its place", listOf("Use"), touching(offered, 1, 2, pile = unseen).wanted.map { it.word })
        assertEquals("as is a card that is played", listOf(1), Offer(view(), offered, picked.touch(hand, 1)).pick?.positions)
        assertNull("it stays picked only while there is a word for it", Offer(view(), offered - words.toSet(), picked.pick).pick)
    }

    private val write = Move.Write("Guess", least = 2, most = 4, spaced = true)

    /** Types keys one after another, each after what the last one left typed. */
    private fun typing(keys: String, vararg moves: Move): Offer = keys.fold(Offer(view(), moves.toList(), chosen = write)) { offer, key -> Offer(view(), moves.toList(), chosen = offer.type(key)) }

    @Test
    fun wordsAreTypedALetterAtATimeWithASpaceBetweenThem() {
        assertEquals(listOf("", "A", "A B", "AB", "ABCD"), listOf(" ", " A", "A  B", "ABC${Offer.BACK}", "ABCDE").map { typing(it, write).typed?.text })
        assertNull(typing("A", write).written)
        assertEquals("typed with a space after it", write.copy(text = "AB"), typing("AB ", write).written)
    }

    @Test
    fun onlyWhatWasAskedForCanBeWritten() {
        assertEquals(listOf(true, true), listOf("AB", "A B").map { write.covers(write.copy(text = it)) })
        assertEquals(emptyList<String>(), listOf("", "A", "ABCDE", "  ", " AB", "ab", "A1", "A  B").filter { write.covers(write.copy(text = it)) })
        assertFalse(write.copy(spaced = false).covers(write.copy(spaced = false, text = "A B")))
        assertFalse(write.covers(write.copy(most = 9, text = "ABCDE")))
    }

    @Test
    fun signsAreWrittenOnlyWhereThereAreKeysForThem() {
        val signed = write.copy(signs = "12^")

        assertEquals(listOf("A1 ^", "AB"), listOf("A1 ^", "AB").filter { signed.covers(signed.copy(text = it)) })
        assertEquals(emptyList<String>(), listOf("A3", "1 ", "A_").filter { signed.covers(signed.copy(text = it)) })
        assertEquals("1 ^", "1 3^".fold(signed) { typed, key -> Offer(view(), listOf(signed), chosen = typed).type(key)!! }.text)
        assertEquals("A", typing("A1", write).typed?.text)
    }

    @Test
    fun aSignIsSaidByItsKeyIfThereIsOne() {
        val calls = listOf(Move.Say("7"), Move.Say("^"))

        assertEquals(setOf('7', '^'), Offer(view().copy(hasKeyboard = true, signs = "7^"), calls).keys.keys)
        assertEquals(calls, Offer(view().copy(hasKeyboard = true), calls).says)
    }

    @Test
    fun aLetterIsSaidByItsKeyIfThereAreAny() {
        val call = Move.Say("E")
        val keyed = Offer(view().copy(hasKeyboard = true), listOf(call))

        assertEquals(mapOf('E' to call), keyed.keys)
        assertEquals(emptyList<Move>(), keyed.says)
        assertEquals(listOf(call), Offer(view(), listOf(call)).says)
    }

    @Test
    fun whatIsThereToStartFromIsTypedOver() {
        val begun = write.copy(text = "ABC")

        assertEquals("AB", Offer(view(), listOf(begun)).type(Offer.BACK)?.text)
        assertEquals("AB", Offer(view(), listOf(begun), chosen = begun.copy(text = "AB")).typed?.text)
    }

    @Test
    fun touchingAPileTypesItsSignOrTakesBackAllFromThatOn() {
        val write = Move.Write("Lock in", 2, 2, signs = "AB", letters = false, at = listOf(heap, other))
        fun typed(vararg touches: PileId) = touches.fold(Offer(view(), listOf(write))) { offer, pile -> Offer(view(), listOf(write), chosen = offer.touches.getValue(pile)) }

        assertEquals(listOf("B", "BA", "B", ""), listOf(listOf(other), listOf(other, heap), listOf(other, heap, heap), listOf(other, heap, other)).map { typed(*it.toTypedArray()).typed?.text })
        assertNull(typed(other).written)
        assertEquals(write.copy(text = "BA"), typed(other, heap).written)
        assertEquals("nor does a key type it twice", "B", typed(other).type('B')?.text)
    }

    @Test
    fun whatIsTypedIsReadWithWhatIsStillToCome() {
        assertEquals(listOf("_", "AB_", "ABCD"), listOf("", "AB", "ABCD").map { write.copy(text = it).line })
        assertEquals(listOf("_", "250_", "2,500_", "1,000,000"), listOf("", "250", "2500", "1000000").map { Move.Write("Bid", 1, 7, text = it, signs = "0123456789", letters = false).line })
        assertEquals(listOf("_E _T", "HE _T", "HE IT"), listOf("", "H", "HI").map { Move.Write("Guess", 2, 2, text = it, blanks = "_E _T").line })
    }

    @Test
    fun onlyACardSomePlayHoldsCanBePicked() {
        val offer = Offer(view(), aboveTheSix)

        assertEquals(listOf(false, true, true, true), (0..3).map { offer.canTouch(hand, it) })
        assertFalse(offer.canTouch(unseen, 0))
        assertNull(offer.touch(hand, 0))
        assertNull(offer.pick)
    }

    @Test
    fun aCardJoinsThePickIfSomePlayHoldsItWithEverythingPickedAlready() {
        assertEquals(listOf(1, 2), touching(aboveTheSix, 1).touch(hand, 2)?.positions)
    }

    @Test
    fun aCardNoPlayHoldsWithAnythingPickedReplacesThePick() {
        assertEquals(listOf(3), touching(aboveTheSix, 1).touch(hand, 3)?.positions)
        assertEquals(listOf(3), touching(aboveTheSix, 1, 2).touch(hand, 3)?.positions)
    }

    @Test
    fun aCardThatCouldBePlayedWithOnlySomeOfThePickLeavesItAsItIs() {
        val pairs = listOf(play(0, 1), play(1, 2))
        val offer = touching(pairs, 0, 1)

        assertEquals(listOf(0, 1), offer.touch(hand, 2)?.positions)
        assertFalse(offer.canTouch(hand, 2))
        assertTrue(offer.canPlay(hand, 2))
        // Once the card it does not go with is put back, it can join
        assertEquals(listOf(1, 2), touching(pairs, 0, 1, 0).touch(hand, 2)?.positions)
    }

    @Test
    fun aCardNoPlayHoldsLeavesThePickAsItIs() {
        assertEquals(listOf(1), touching(aboveTheSix, 1).touch(hand, 0)?.positions)
    }

    @Test
    fun aPickThatIsTheWholeOfAPlayIsReadyToPlay() {
        assertEquals(emptyMap<PileId, Move>(), Offer(view(), aboveTheSix).ready)
        assertEquals(mapOf(heap to play(1)), touching(aboveTheSix, 1).ready)
        assertEquals(mapOf(heap to play(1, 2)), touching(aboveTheSix, 2, 1).ready)
    }

    @Test
    fun aPickedCardIsPutBackByTouchingItAgain() {
        val offer = touching(aboveTheSix, 1, 2, 1)

        assertEquals(listOf(2), offer.pick?.positions)
        assertFalse(offer.isPicked(hand, 1))
        assertNull(touching(aboveTheSix, 1, 1).pick)
    }

    @Test
    fun aPlayOfSeveralCardsIsReadyOnlyOnceAllOfThemArePicked() {
        // Any three of six, as when a hand is thinned before play
        val six = List(6) { Card(Rank.entries[it], Suit.CLUBS) }
        val anyThree = (0..5).flatMap { a -> (a + 1..5).flatMap { b -> (b + 1..5).map { c -> play(a, b, c, to = laid) } } }
        val view = view(inHand = six)

        assertEquals(emptyMap<PileId, Move>(), touching(anyThree, 0, 4, view = view).ready)

        val full = touching(anyThree, 0, 4, 2, view = view)
        assertEquals(mapOf(laid to play(0, 2, 4, to = laid)), full.ready)
        assertEquals(listOf(true, false, true, false, true, false), (0..5).map { full.isPicked(hand, it) })
        // One card too many costs the player none of the three
        assertEquals(listOf(0, 4, 2), full.touch(hand, 5)?.positions)
    }

    @Test
    fun aPlayOfAnyFewCardsIsReadyWithEachNumberOfThemUpToTheMost() {
        val anyTwo = Move.Play(hand, listOf(0, 1, 2, 3), heap, most = 2)

        assertEquals(mapOf(heap to anyTwo.copy(positions = listOf(3))), touching(listOf(anyTwo), 3).ready)

        val full = touching(listOf(anyTwo), 3, 0)
        assertEquals(mapOf(heap to anyTwo.copy(positions = listOf(0, 3))), full.touches)
        assertEquals(listOf(3, 0), full.touch(hand, 1)?.positions)
    }

    @Test
    fun aPlayThatIsSpelledIsReadyWithTwoPiecesOrMoreInTheOrderTheyWereTouched() {
        val word = Move.Play(hand, listOf(0, 1, 2, 3), laid, most = 3, isSpelled = true)
        val moves = listOf(word, play(3))

        assertEquals("one alone spells nothing", mapOf(heap to play(3)), touching(moves, 3).ready)
        assertEquals(word.copy(positions = listOf(3, 0)), touching(moves, 3, 0).played)
        assertEquals(word.copy(positions = listOf(3, 0, 2)), touching(moves, 3, 0, 2).played)
        assertEquals("put back, and touched again after the rest", word.copy(positions = listOf(0, 2, 3)), touching(moves, 3, 0, 2, 3, 3).played)
        assertEquals("one too many", listOf(3, 0, 2), touching(moves, 3, 0, 2).touch(hand, 1)?.positions)
    }

    @Test
    fun aPickThatMayGoToMoreThanOnePileGoesToTheOneTouched() {
        val bea = PileId("hand", Seat(1))
        val eachWay = listOf(heap, other, bea).associateWith { play(1, to = it) }

        assertEquals(eachWay, touching(eachWay.values.toList(), 1).ready)
        assertEquals(eachWay, touching(eachWay.values.toList(), 1).touches)
    }

    @Test
    fun piecesInNoHandThatAreAllThereIsToPlayToSeveralPilesArePickedAlready() {
        val both = listOf(play(0, from = heap, to = laid), play(0, from = heap, to = other))
        val drawn = listOf(play(0, from = unseen, to = laid), play(0, from = unseen))

        for (moves in listOf(both, drawn)) assertEquals(moves.associateBy { it.to }, Offer(view(), moves).touches)
        for (moves in listOf(listOf(play(1), play(1, to = other)), both.take(1), both + play(3), both + Move.Say("Pass"), both + Move.Take(heap, hand))) {
            assertNull(Offer(view(), moves).pick)
        }

        val held = Offer(view(), both, live = emptyList())
        assertEquals(listOf(0), held.pick?.positions)
        assertEquals("picked, but not yet to be placed", emptyMap<PileId, Move>(), held.touches)
    }

    @Test
    fun theOnePieceForABoardIsPickedAlreadyUnlessATouchThereMeansSomethingElse() {
        val board = view().run { copy(piles = piles.map { if (it.id == laid || it.id == other) it.copy(place = PilePlace.Cell(0, 0)) else it }) }
        val (one, turn) = play(1, to = laid) to Move.Flip(laid, laid)

        assertEquals(listOf(1), Offer(board, listOf(one)).pick?.positions)
        assertEquals("where a touch does something, but not there", listOf(1), Offer(board, listOf(one, Move.Flip(other, other))).pick?.positions)

        val either = listOf(one, turn)
        assertNull(Offer(board, either).pick)
        assertEquals(mapOf<PileId, Move>(laid to turn), Offer(board, either).touches)
        assertEquals(mapOf<PileId, Move>(laid to one), touching(either, 1, view = board).touches)

        val worded = Move.PointAt(hand, 1, "Drop it")
        fun wanted(vararg touched: Int) = touching(listOf(one, worded), *touched, view = board).run { pick?.positions to wanted }
        assertEquals("with a button for its word only once it is touched", listOf(emptyList(), listOf(worded), emptyList()).map { listOf(1) to it }, listOf(wanted(), wanted(1), wanted(1, 1)))
    }

    @Test
    fun aPieceOfASupplyStaysPickedUntilItIsTouchedAgainAndNothingIsTakenBackMeanwhile() {
        val board = view().run { copy(piles = piles.map { if (it.id == laid || it.id == other) it.copy(place = PilePlace.Cell(0, 0)) else if (it.id == heap) it.copy(layout = PileLayout.SUPPLY) else it }) }
        val (chip, back) = Pick(heap, listOf(0), board.piles.first { it.id == heap }.pieces) to Move.Take(laid, heap)
        fun bets(vararg to: PileId) = Move.Arrange(listOf(PiecePlace(heap, 0)), to.toList())

        assertEquals("not picked for its player", null, Offer(board, listOf(bets(laid, other))).pick)
        assertEquals(setOf(laid, other), Offer(board, listOf(bets(laid, other), back), chip).touches.keys)
        assertEquals("with no more room there", setOf(other), Offer(board, listOf(bets(other), back), chip).touches.keys)

        for (moves in listOf(listOf(back), emptyList())) {
            val offer = Offer(board, moves, chip)

            assertEquals("with none to be played", emptyMap<PileId, Move>(), offer.touches)
            assertEquals(setOf(heap), offer.picking)
            assertTrue(offer.canPlay(heap, 0))
            assertEquals(null, offer.touch(heap, 0))
        }
        assertEquals("put down", mapOf(laid to back), Offer(board, listOf(back)).touches)

        val counted = board.copy(piles = board.piles.map { if (it.id == heap) it.copy(counts = it.pieces.map { 2 }) else it })
        val build = listOf(play(0, from = heap, to = other))
        val elsewhere = listOf(play(0, from = unseen, to = laid), play(0, from = unseen, to = other))
        assertEquals("counted, and still to be played", heap, Offer(counted, build, chip.copy(offered = build)).pick?.from)
        assertEquals("all there is to do with it", heap, Offer(counted, build).pick?.from)
        assertEquals("bought only once it is touched", null, Offer(counted, listOf(Move.Play(heap, listOf(0), other, word = "Buy it"))).pick)
        assertEquals("counted, with only another to be played", unseen, Offer(counted, elsewhere, chip.copy(offered = build)).pick?.from)
    }

    @Test
    fun aPileAPickCanGoToIsTouchedForThatWhateverElseItCouldBeTouchedFor() {
        val turn = Move.Flip(heap, heap)
        val moves = listOf(play(1), turn, play(1, to = unseen), play(0, from = unseen, to = other))

        assertEquals(mapOf(heap to turn), Offer(view(), moves).touches)
        assertEquals(mapOf(heap to play(1), unseen to play(1, to = unseen)), touching(moves, 1).touches)
    }

    /** The heap goes onto the cards laid or the other pile, which goes nowhere but onto the heap. */
    private val wholePiles = listOf(Move.Take(heap, laid), Move.Take(heap, other), Move.Take(other, heap))

    private fun lifting(moves: List<Move>, vararg piles: PileId): Offer = piles.fold(Offer(view(), moves)) { offer, pile -> Offer(view(), moves, offer.lift(pile)) }

    @Test
    fun aPileWithSeveralPlacesToGoIsLiftedThenLaidOnTheOneTouched() {
        val before = Offer(view(), wholePiles)
        assertEquals(setOf(heap), before.lifts)
        assertEquals("one with a single place to go is moved at a touch", mapOf(other to wholePiles[2]), before.touches)
        assertEquals(listOf(wholePiles[2]), before.pressed)

        val lifted = lifting(wholePiles, heap)
        assertEquals(heap, lifted.pick?.from)
        assertEquals(mapOf(laid to wholePiles[0], other to wholePiles[1]), lifted.touches)
    }

    @Test
    fun aLiftedPileIsPutBackByTouchingItAgainAndForCardsOrAnotherPilePickedInstead() {
        val moves = wholePiles + Move.Take(unseen, heap) + Move.Take(unseen, laid) + aboveTheSix

        assertNull(lifting(moves, heap, heap).pick)
        assertEquals(unseen, lifting(moves, heap, unseen).pick?.from)
        assertEquals(listOf(1), lifting(moves, heap).touch(hand, 1)?.positions)
        assertEquals(heap, touching(moves, 1).lift(heap)?.from)
    }

    @Test
    fun aLiftedPileIsDroppedOnceItHasChangedOrHasNowhereToGo() {
        val picked = lifting(wholePiles, heap).pick

        assertNull(Offer(view(onHeap = emptyList()), wholePiles, picked).pick)
        assertNull(Offer(view(), emptyList(), picked).pick)
    }

    @Test
    fun aPileWithTwoPlacesToGoIsLiftedEvenWhileOneOfThemIsHeld() {
        val (toLaid, toOther) = wholePiles
        val moves = listOf(toLaid, toOther)
        val before = Offer(view(), moves, live = listOf(toLaid))

        assertEquals(setOf(heap), before.lifts)
        assertEquals(emptyMap<PileId, Move>(), before.touches)
        assertEquals(emptyList<Move>(), before.pressed)

        val lifted = Offer(view(), moves, before.lift(heap), live = listOf(toLaid))
        assertEquals("both are places to go", setOf(laid, other), lifted.ready.keys)
        assertEquals("and one can be gone to yet", mapOf(laid to toLaid), lifted.touches)
    }

    @Test
    fun aTableThatHidesMovesShowsWhereToDrawOnlyIfThereIsNoHandToPlayFromInstead() {
        val draw = Move.Flip(heap, hand)
        fun isShown(layout: PileLayout, vararg others: Move) =
            Offer(view().let { it.copy(piles = it.piles.map { pile -> pile.copy(layout = layout) }, hidesMoves = true) }, listOf(draw, *others)).shows(draw)

        assertTrue(isShown(PileLayout.SPREAD))
        assertFalse(isShown(PileLayout.SPREAD, play(0)))
        assertTrue("what is turned over beside its deck", isShown(PileLayout.FAN, play(0)))
        assertFalse(Offer(view().copy(hidesMoves = true), aboveTheSix).shows(play(1)))
    }

    @Test
    fun whereAnythingMayBeTriedOnlyWhatIsLegalAndGoesWithThePickIsPointedOut() {
        val anything = play(0, 1, 2, 3).copy(most = 4)
        fun shown(vararg picked: Int, legal: List<Move> = listOf(play(1, 2), play(2, 3))) =
            touching(listOf(anything) + legal, *picked, view = view().copy(hidesMoves = true)).let { offer -> (0..3).filter { offer.shows(hand, it) } }

        assertEquals(listOf(1, 2, 3), shown())
        assertEquals(listOf(1, 2), shown(1))
        assertEquals("which go together in none", emptyList<Int>(), shown(1, 3))
        assertEquals("with nothing to point out", emptyList<Int>(), shown(legal = emptyList()))
        assertEquals("yet all can be picked", listOf(0, 1), touching(listOf(anything, play(1, 2)), 0, 1, view = view().copy(hidesMoves = true)).pick?.positions)
    }

    @Test
    fun whereAnythingMayBeTriedAPlaceIsPointedOutOnlyForAPickThatMayGoThere() {
        val anything = play(0, 1, 2, 3).copy(most = 4)
        fun isShown(vararg picked: Int, legal: List<Move>) =
            touching(listOf(anything) + legal, *picked, view = view().copy(hidesMoves = true)).run { shows(checkNotNull(ready.values.singleOrNull())) }

        assertEquals(listOf(true, false), listOf(isShown(1, 2, legal = listOf(play(1, 2))), isShown(0, 2, legal = listOf(play(1, 2)))))
        assertTrue("where what is legal is as many as may be tried", isShown(0, 2, legal = listOf(anything)))
        assertFalse("with nothing legal", isShown(0, 2, legal = emptyList()))
    }

    @Test
    fun whereAnythingMayBeTriedAButtonMakesTheOneMoveThatIsLegal() {
        val draw = Move.Flip(unseen, hand)
        val (one, another) = listOf(laid, heap).map { play(0, 1, 2, 3, to = it).copy(most = 1) }
        fun offer(vararg legal: Move, picked: IntArray = intArrayOf()) = touching(listOf(one, another) + legal, *picked, view = view().copy(hidesMoves = true))

        assertEquals(draw, offer(draw, draw).onlyTurn)
        assertNull("which would tell what is legal", offer(draw).onlyTurn)
        assertNull(offer(draw, draw, play(1)).onlyTurn)

        assertEquals(play(1), offer(play(1), picked = intArrayOf(1)).played)
        assertNull("with either to choose from", offer(play(1), play(1, to = laid), picked = intArrayOf(1)).played)
        assertNull("with none that is", offer(play(1), picked = intArrayOf(2)).played)
    }

    @Test
    fun aLoneLiveFlipAmongHeldMovesIsNotAllASeatCanDo() {
        val turn = Move.Flip(unseen, laid)
        val offer = Offer(view(), listOf(turn, Move.Flip(heap, laid)) + aboveTheSix, live = listOf(turn))

        assertNull(offer.onlyTurn)
        assertEquals(mapOf(unseen to turn), offer.touches)
    }

    @Test
    fun aCardIsPickedOnlyForAPlayThatIsLiveAndIsPlayableAllTheSame() {
        val offer = Offer(view(), aboveTheSix, live = listOf(play(1)))

        assertEquals(listOf(false, true, false, false), (0..3).map { offer.canTouch(hand, it) })
        assertEquals(listOf(false, true, true, true), (0..3).map { offer.canPlay(hand, it) })

        val picked = Offer(view(), aboveTheSix, offer.touch(hand, 1), live = listOf(play(1), play(2)))
        assertEquals("not joined for a pair that is held, nor put back for it", listOf(1), picked.touch(hand, 2)?.positions)
        assertEquals("kept for what it was made for, which cannot be played yet", listOf(1) to emptyMap<PileId, Move>(), Offer(view(), aboveTheSix, picked.pick, live = emptyList()).run { pick?.positions to touches })
    }

    @Test
    fun wordsAreOfferedInTheOrderTheGameGivesThem() {
        val words = listOf("Hit", "Stand", "Double").map { Move.Say(it) }

        assertEquals(words, Offer(view(), words + aboveTheSix).says)
        assertEquals(emptyMap<PileId, Move>(), Offer(view(), words).touches)
    }

    @Test
    fun aWordCanBeSaidByTouchingAnyPileItIsSaidAt() {
        val say = Move.Say("Collect", listOf(heap, laid))

        assertEquals(mapOf(heap to say, laid to say), Offer(view(), listOf(say)).touches)
        assertEquals("not yet", emptyMap<PileId, Move>(), Offer(view(), listOf(say), live = emptyList()).touches)
    }

    @Test
    fun aMoveThatUsingAFeatureOfTheTableMakesHasNoButton() {
        val said = Move.Say("Pass")
        val offer = Offer(view(), listOf(said) + Feature.entries.map(Move::Use))

        assertEquals(listOf(said), offer.says)
        assertEquals(emptyMap<PileId, Move>(), offer.touches)
    }

    @Test
    fun aWordThatLooksLikeATokenIsSaidInItsPlaceAndByAButtonOnlyWhereItHasNone() {
        val (placed, loose) = listOf(heap).let { Move.Say("Buy", it, token = Token(0, "Yes")) } to Move.Say("Move", token = Token(1, "Move"))
        val offer = Offer(view(), listOf(placed, loose))

        assertEquals(mapOf(heap to placed), offer.inPlace)
        assertEquals(mapOf(heap to placed), offer.touches)
        assertEquals(listOf(loose), offer.says)
    }

    @Test
    fun aCardNobodySeesIsPickedByItsPlace() {
        val blind = listOf(play(0, from = unseen), play(1, from = unseen), play(2, from = unseen))
        val offer = touching(blind, 1, pile = unseen)

        assertEquals(mapOf(heap to play(1, from = unseen)), offer.ready)
        assertEquals(listOf(0), offer.touch(unseen, 0)?.positions)
    }

    @Test
    fun aCardOfAnotherPileCannotJoinAPickAndSoReplacesIt() {
        val fromEither = listOf(play(1), play(0, from = unseen))

        assertEquals(Pick(unseen, listOf(0), listOf(null, null, null), isTouched = true), touching(fromEither, 1).touch(unseen, 0))
    }

    @Test
    fun aPickIsDroppedWhenItsPileChangesUnderItAndKeptWhenAnotherDoes() {
        val picked = touching(aboveTheSix, 1, 2).pick

        assertEquals(picked, Offer(view(onHeap = emptyList()), aboveTheSix, picked).pick)
        assertNull(Offer(view(inHand = listOf(three) + sevens), aboveTheSix, picked).pick)
    }

    @Test
    fun aPickIsDroppedOnceNoPlayHoldsIt() {
        val picked = touching(aboveTheSix, 1, 2).pick

        assertNull(Offer(view(), listOf(play(3)), picked).pick)
        assertNull(Offer(view(), emptyList(), picked).pick)
    }

    @Test
    fun aPickOutlastsAMomentOfItsSeatsTurnWithNothingToDo() {
        val picked = touching(aboveTheSix, 1, 2).pick
        fun between(now: Pick?, view: TableView = view()) = Offer(view, emptyList(), now, isWaitedOn = true)

        assertEquals(picked, between(picked).pick)
        assertEquals("another card waits for its play", listOf(true, true, false), listOf(1, 2, 3).map { between(picked).canTouch(hand, it) })
        assertEquals(picked, Offer(view(), aboveTheSix, between(picked).pick, live = emptyList()).pick)
        assertNull("it would go elsewhere, as a peg to the next row", Offer(view(), listOf(play(1, 2, to = laid)), between(picked).pick).pick)
        assertNull("its pile has changed", between(picked, view(inHand = listOf(three) + sevens)).pick)
    }

    @Test
    fun aPileToTurnOrToTakeIsOfferedAsItIs() {
        val turn = Move.Flip(unseen, laid)
        val take = Move.Take(heap, hand)
        val offer = Offer(view(), listOf(turn, take))

        assertEquals(mapOf(unseen to turn, heap to take), offer.touches)
        assertEquals(listOf(take), offer.pressed)
        assertFalse(offer.picks)
        assertFalse(offer.touchesPiles)
    }

    @Test
    fun aPileWhoseNameIsNotShownIsTakenByTouchAloneUnlessATouchOnItMeansSomethingElse() {
        val take = Move.Take(heap, hand)
        val heaps = view().piles.first { it.id == heap }.let { listOf(it.copy(label = ""), it.copy(layout = PileLayout.ROW)) }

        for (view in heaps.map { changed -> view().run { copy(piles = piles.map { if (it.id == heap) changed else it }) } }) {
            val offer = Offer(view, listOf(take))
            assertEquals(emptyList<Move>(), offer.pressed)
            assertEquals(mapOf(heap to take), offer.touches)
            assertTrue(offer.touchesPiles)

            for (other in listOf(Move.Flip(heap, laid), play(0, from = heap, to = hand))) {
                assertEquals("$other", listOf(take), Offer(view, listOf(take, other)).pressed)
            }
        }
    }

    @Test
    fun thePileAWholePickGoesToIsTouchedToPlayIt() {
        assertEquals(emptyMap<PileId, Move>(), Offer(view(), aboveTheSix).touches)
        assertEquals(mapOf(heap to play(1)), touching(aboveTheSix, 1).touches)
    }

    @Test
    fun aPickThatGoesToACellOfABoardIsPlayedByAButtonOnlyIfThereIsAWordForIt() {
        val board = view().run { copy(piles = piles.map { if (it.id == heap) it.copy(place = PilePlace.Cell(0, 0)) else it }) }

        for (word in listOf(null, "Trade")) {
            val move = play(1).copy(word = word)
            val offer = touching(listOf(move, play(3)), 1, view = board)

            assertEquals(move.takeIf { word != null }, offer.played)
            assertEquals(move, offer.touches[heap])
        }
    }

    @Test
    fun aPickWithSeveralPlacesToGoHasAButtonOnlyWhereTheyAreCalledTheSameAndThereIsAWordForOne() {
        val (toHeap, toOther) = listOf(play(1).copy(word = "New set"), play(1, to = other))

        fun played(vararg moves: Move, beside: String = "Heap") =
            touching(moves.toList(), 1, view = view().run { copy(piles = piles.map { if (it.id == other) it.copy(label = beside) else it }) }).played

        assertEquals(toHeap, played(toHeap, toOther))
        assertNull(played(toHeap.copy(word = null), toOther))
        assertNull(played(toHeap, toOther.copy(word = "Discard")))
        assertNull(played(toHeap, toOther, beside = "Discards"))
    }

    @Test
    fun noPileIsTouchedToPlayAPickThatIsNotWhole() = assertEquals(emptyMap<PileId, Move>(), touching(listOf(play(1, 2)), 1).touches)

    @Test
    fun noPileIsTouchedToTakeItWhileCardsArePickedOrWhenAnotherMoveIsMeantAsWell() {
        val take = Move.Take(heap, hand)
        val orPlay = listOf(take, play(1, 2))

        assertEquals(mapOf(heap to take), Offer(view(), listOf(take, play(1, 2, to = other))).touches)
        assertEquals(emptyMap<PileId, Move>(), Offer(view(), orPlay).touches)
        assertEquals(emptyMap<PileId, Move>(), touching(orPlay, 1).touches)
        assertEquals(mapOf(heap to play(1, 2)), touching(orPlay, 1, 2).touches)
        assertEquals(emptyMap<PileId, Move>(), Offer(view(), listOf(take, Move.Flip(heap, laid))).touches)
    }

    @Test
    fun aPileWhoseCardsArePickedIsNotTouchedWhole() {
        assertEquals(emptyMap<PileId, Move>(), Offer(view(), listOf(play(0, from = unseen), Move.Flip(unseen, laid))).touches)
    }

    @Test
    fun theChoiceOfPilesToTurnACardOfIsToldByTheNamesTheTableShows() {
        fun turns(vararg piles: PileId, and: List<Move> = emptyList()) = Offer(view(), piles.map { Move.Flip(it, hand) } + and).turns

        assertEquals(listOf("Heap", "Other"), turns(heap, other))
        assertEquals("a row shows no name", listOf("Heap", null), turns(heap, unseen))
        assertEquals("no choice", emptyList<String?>(), turns(heap))
        assertEquals("not all there is to do", emptyList<String?>(), turns(heap, other, and = listOf(play(1))))
        assertEquals("but to resign", listOf("Heap", "Other"), turns(heap, other, and = listOf(EarlyEnd.RESIGNING.ask)))
    }

    @Test
    fun whereAllThereIsToDoIsToTurnOneOfSeveralPilesThoseWithAWordHaveAButton() {
        val (draw, take) = Move.Flip(unseen, hand, "Draw") to Move.Flip(heap, hand, "Take the 6♣")

        assertEquals(listOf(take, draw), Offer(view(), listOf(take, draw)).flips)
        assertEquals("the one without a word is touched", listOf(draw), Offer(view(), listOf(Move.Flip(heap, hand), draw)).flips)
        assertEquals("not all there is to do", emptyList<Move>(), Offer(view(), listOf(take, draw, play(1))).flips)
        assertEquals("a lone one has its button already", emptyList<Move>(), Offer(view(), listOf(draw)).flips)
    }

    @Test
    fun aPlayThatTakesSoManyAtLeastWaitsForThem() {
        val anySet = play(0, 1, 2, 3, to = laid).copy(most = 4, least = 3, word = "Play set")
        val end = play(0, 1, 2, 3).copy(most = 2, least = 2, word = "Discard 2")
        fun made(vararg picked: Int) = touching(listOf(anySet, end), *picked).counted

        assertEquals("the one that takes the most lies last", listOf(end, anySet), made().keys.toList())
        assertEquals(listOf(null, null), made(1).values.toList())
        assertEquals("in the order they lie", listOf(end.copy(positions = listOf(1, 3)), null), made(3, 1).values.toList())
        assertEquals(listOf(null, anySet.copy(positions = listOf(0, 1, 3))), made(0, 1, 3).values.toList())
    }

    @Test
    fun turningACardIsAllASeatCanDoOnlyWhenEveryMoveTurnsTheSamePile() {
        val turn = Move.Flip(unseen, laid)

        assertEquals(turn, Offer(view(), listOf(turn)).onlyTurn)
        assertEquals("but to resign", turn, Offer(view(), listOf(turn, EarlyEnd.RESIGNING.ask)).onlyTurn)
        assertNull(Offer(view(), listOf(turn, Move.Flip(heap, laid))).onlyTurn)
        assertNull(Offer(view(), listOf(turn, play(1))).onlyTurn)
        assertNull(Offer(view(), emptyList()).onlyTurn)
    }

    @Test
    fun aCardPickedIsSwappedForTheOneTouchedNextInWhicheverPileItIs() {
        val swaps = listOf(0, 1).flatMap { held -> listOf(0, 1).map { Move.Swap(hand, held, unseen, it) } }

        val fromHand = touching(swaps, 1)
        val fromTable = touching(swaps, 0, pile = unseen)

        assertTrue(fromHand.canTouch(unseen, 0))
        assertFalse(fromHand.canTouch(unseen, 2))
        assertEquals(Move.Swap(hand, 1, unseen, 0), fromHand.swap(unseen, 0))
        assertEquals(Move.Swap(hand, 1, unseen, 0), fromTable.swap(hand, 1))
        assertEquals(listOf(0), fromHand.touch(hand, 0)?.positions)
        assertNull(fromHand.touch(hand, 1))
        assertNull(Offer(view(), swaps).swap(unseen, 0))
        assertEquals(emptyMap<PileId, Move>(), fromHand.ready)
    }

    @Test
    fun aPieceThatCanGoOnlyOneWayAloneIsPlayedAtATouchWhereItsPileSaysSo() {
        val atTouch = view().run { copy(piles = piles.map { if (it.id == hand) it.copy(playsAtTouch = true) else it }) }
        val moves = listOf(play(0), play(1), play(1, to = other), play(2), play(2, 3))
        val offer = Offer(atTouch, moves)

        assertEquals(play(0), offer.playing(hand, 0))
        assertEquals("two ways to go, or a piece to go with", listOf(null, null, null), listOf(1, 2, 3).map { offer.playing(hand, it) })
        assertNull(Offer(view(), moves).playing(hand, 0))
    }

    @Test
    fun whatItsPileSaysStartsOutPickedAndAnyButTheLastCanBePutBack() {
        val preset = view().run { copy(piles = piles.map { if (it.id == hand) it.copy(picked = setOf(1, 2)) else it }) }
        fun picked(vararg touched: Int, moves: List<Move> = aboveTheSix) = touching(moves, *touched, view = preset).pick?.positions

        assertEquals(play(1, 2), Offer(preset, aboveTheSix).played)
        assertEquals(listOf(listOf(2), listOf(2), listOf(1), listOf(3)), listOf(picked(1), picked(1, 2), picked(1, 1, 2), picked(3)))
        assertNull("no play takes them both", picked(moves = listOf(play(1), play(2))))
        assertEquals(emptyList<Move>(), ByTouch(preset, aboveTheSix).beyondReach())
    }

    private fun bidding(vararg bids: Bid) = Offer(view(), listOf(Move.Say("Liar!")) + bids.map { Move.Say("Bid $it", bid = it) })

    @Test
    fun bidsAreChosenFromInTheOrderTheyComeAndOnlyOtherWordsAreSaidByAButtonEach() {
        val offer = bidding(Bid(2, 5), Bid(2, 6), Bid(3, 2))

        assertEquals(listOf(Move.Say("Liar!")), offer.says)
        assertEquals(listOf(Bid(2, 5), Bid(2, 6), Bid(3, 2)), offer.bids.keys.toList())
        assertEquals(Move.Say("Bid ${Bid(3, 2)}", bid = Bid(3, 2)), offer.bids[Bid(3, 2)])
    }

    @Test
    fun theBidChosenIsTheFirstThereIsUntilAnotherIsChosenAndAgainOnceThatIsNoLongerOne() {
        fun chosen(bid: Bid?, of: List<Bid> = listOf(Bid(2, 5), Bid(2, 6), Bid(3, 2))) = Offer(view(), of.map { Move.Say("Bid", bid = it) }, chosen = bid?.let { Move.Say("Bid", bid = it) }).bid

        assertEquals(listOf(Bid(2, 5), Bid(2, 6), Bid(2, 5)), listOf(null, Bid(2, 6), Bid(4, 4)).map { chosen(it) })
        assertNull(chosen(Bid(2, 6), of = emptyList()))
    }

    @Test
    fun aBidOnAnotherFaceIsOfAsManyDiceOrElseOfTheNearestCountThereIs() {
        val offer = bidding(Bid(2, 5), Bid(2, 6), Bid(3, 2), Bid(3, 5), Bid(4, 2))

        assertEquals(Bid(2, 6), offer.nearest(2, Bid(1, 6)))
        assertEquals("no fewer 2s can be bid", Bid(3, 2), offer.nearest(2, Bid(1, 2)))
        assertEquals("nor any more 5s", Bid(3, 5), offer.nearest(4, Bid(1, 5)))
        assertNull(offer.nearest(2, Bid(1, 4)))
    }

    @Test
    fun theNextBidUpOrDownIsPastAnyThatCannotBeMade() {
        val tricks = listOf(1, 2, 4).map { Move.Say("Bid $it", bid = Bid(it)) }
        fun next(from: Int, higher: Boolean) = Offer(view(), tricks, chosen = Move.Say("Bid $from", bid = Bid(from))).nextBid(higher)

        assertEquals(listOf(Bid(2), Bid(4), null), listOf(1, 2, 4).map { next(it, higher = true) })
        assertEquals(listOf(null, Bid(1), Bid(2)), listOf(1, 2, 4).map { next(it, higher = false) })
        assertEquals("not to a bid on another face", Bid(3, 5), bidding(Bid(2, 5), Bid(2, 6), Bid(3, 5)).nextBid(higher = true))
        assertNull(bidding().nextBid(higher = true))
    }

    private val dice = PileId("dice")
    private val rollAgain = Move.Roll(dice, listOf(0, 1, 2))
    private val inPencil = listOf(Move.Score("Ones", 1), Move.Score("Sixes", 12))

    /** Three dice of [faces]. */
    private fun rolled(vararg faces: Int) = TableView(listOf(PileView(dice, "", PileLayout.ROW, faces.map(::Die), kind = PieceKind.DIE)))

    @Test
    fun allTheDiceAreRolledButThosePicked() {
        val view = rolled(6, 1, 6)
        fun rolling(vararg kept: Int) = touching(listOf(rollAgain), *kept, pile = dice, view = view).rolling?.kept

        assertEquals(emptyList<Int>(), rolling())
        assertEquals(listOf(0, 2), rolling(2, 0))
        assertEquals("one touched again is put back", listOf(0), rolling(2, 0, 2))
        assertNull("there are none left to roll", rolling(0, 1, 2))
        assertFalse("none may be kept from a first roll", Offer(view, listOf(Move.Roll(dice))).canTouch(dice, 0))
    }

    @Test
    fun diceKeptStayPickedFromRollToRollEvenBeforeTheyCanBeRolledAgain() {
        val kept = touching(listOf(rollAgain), 0, 2, pile = dice, view = rolled(6, 1, 6)).pick
        fun pickedOf(view: TableView, vararg moves: Move) = Offer(view, moves.toList(), kept, live = emptyList()).pick?.positions

        assertEquals(listOf(0, 2), pickedOf(rolled(6, 4, 6), rollAgain))
        assertEquals("one was rolled after all", listOf(0), pickedOf(rolled(6, 4, 5), rollAgain))
        assertNull("there are no rolls left", pickedOf(rolled(6, 4, 6), inPencil.first()))
    }

    @Test
    fun aDieRolledSinceOthersWerePickedCanJoinThem() {
        val kept = touching(listOf(rollAgain), 0, pile = dice, view = rolled(6, 1, 2)).pick
        val joined = Offer(rolled(6, 6, 3), listOf(rollAgain), kept).touch(dice, 1)

        assertEquals(listOf(0, 1), Offer(rolled(6, 6, 3), listOf(rollAgain), joined).rolling?.kept)
    }

    @Test
    fun aLineIsScoredOnOnlyOnceItHasBeenChosenAndWhileItIsStillWorthThat() {
        fun chosen(score: Move.Score?) = Offer(rolled(6, 1, 6), inPencil, chosen = score).score

        assertEquals(inPencil.associateBy { it.line }, Offer(rolled(6, 1, 6), inPencil).scores)
        assertNull(chosen(null))
        assertEquals(inPencil[1], chosen(inPencil[1]))
        assertNull(chosen(Move.Score("Sixes", 18)))
    }

    @Test
    fun aPileThatCardsCanBePlayedToIsTakenByItsButtonAloneIfItHasOne() {
        val take = Move.Take(heap, hand)
        val named = Offer(view(), aboveTheSix + take)
        assertEquals(listOf(take), named.pressed)
        assertEquals(emptyMap<PileId, Move>(), named.touches)

        val move = Move.Take(laid, heap)
        val unnamed = Offer(view(), listOf(play(1, to = laid), move))
        assertEquals(emptyList<Move>(), unnamed.pressed)
        assertEquals(mapOf(laid to move), unnamed.touches)
    }

    @Test
    fun aPiecePickedIsTurnedByTouchingItAgainOrByItsButtonAndStaysPicked() {
        val (ship, boat) = listOf("ship", "boat").map { PileId(it, ann) }
        val squares = listOf(PileId("a1", ann), PileId("a2", ann))
        val turn = Move.Flip(ship, ship, "Turn")
        val moves = listOf(ship, boat).flatMap { from -> squares.map { Move.Play(from, listOf(0), it) } } + turn
        fun lying(token: Token) = TableView(
            squares.mapIndexed { row, it -> PileView(it, "", PileLayout.STACK, emptyList(), PilePlace.Cell(0, row)) } +
                PileView(ship, "Ship", PileLayout.STACK, listOf(token), PilePlace.Cell(1, 0, rows = 2)) + PileView(boat, "Boat", PileLayout.STACK, listOf(Token(2, "Boat")), PilePlace.Cell(2, 0)),
        )
        val across = lying(Token(0, "Ship"))
        val picked = Offer(across, moves).let { Offer(across, moves, it.touch(ship, 0)) }

        assertNull("before it is picked", Offer(across, moves).turn)
        assertEquals(turn, picked.turn)
        assertEquals(turn, picked.turning(ship, 0))
        assertEquals("while it is newly offered, for the touch to wait rather than put it back", turn, Offer(across, moves, picked.pick, live = moves - turn).turning(ship, 0))
        assertNull("not as a pile", picked.touches[ship])
        assertNull("of another", Offer(across, moves, picked.touch(boat, 0)).turn)
        assertTrue("once turned", Offer(lying(Token(1, "Ship")), moves, picked.pick).isPicked(ship, 0))
        assertEquals(emptyList<Move>(), ByTouch(across, moves).beyondReach())
    }
}
