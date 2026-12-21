package com.sqftware.gamenight.games.clue

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClueTest : GameContract<ClueState>(Clue) {
    /** Seldom accuses, for most of the game to be suggestions, but then mostly goes through with it. Half the time it gets on with its turn. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val isAccusing = Clue.back in snapshot.moves
        val unlikely = if (isAccusing) Clue.back else Clue.accuse
        val likely = snapshot.moves - unlikely

        return when {
            likely.isEmpty() || random.nextInt(20) == 0 -> snapshot.moves.random(random)
            isAccusing && Clue.accuse in likely -> Clue.accuse
            else -> likely.filter { it.settles }.takeIf { random.nextBoolean() }.orEmpty().ifEmpty { likely }.random(random)
        }
    }

    private val Move.settles get() = this == Clue.suggest || this == endTurn || this is Move.Play && Room.entries.any { it.pile == to }

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)

    private val crime = listOf<ClueCard>(Suspect.PLUM, Weapon.ROPE, Room.HALL)

    /** Ann's turn as Miss Scarlet, in the Lounge. Bea is Colonel Mustard, and Cy is Mrs. White. */
    private val start = ClueState(
        crime,
        listOf(listOf(Suspect.SCARLET, Room.STUDY), listOf(Suspect.MUSTARD, Weapon.KNIFE), listOf(Suspect.GREEN, Weapon.WRENCH, Room.LOUNGE)),
        Mansion.starts + Weapon.entries.zip(Room.entries) { weapon, room -> weapon to room.pile } + (Suspect.SCARLET to Room.LOUNGE.pile),
        first = ann,
        seed = 1,
        dice = listOf(1, 1),
    )

    private fun ClueState.after(move: Move, seat: Seat = turn) = Clue.play(this, seat, move)

    private fun ClueState.making(move: Move, seat: Seat = turn) = Clue.making(this, seat, move)

    private fun ClueState.moves(seat: Seat = turn) = Clue.legalMoves(this, seat)

    private fun ClueState.picking(vararg cards: ClueCard) = cards.fold(this) { state, card -> state.after(Move.Take(Clue.choice(card), Clue.picked)) }

    private fun ClueState.suggesting(suspect: Suspect, weapon: Weapon) = picking(suspect, weapon).making(Clue.suggest)

    private fun ClueState.accusing(vararg cards: ClueCard) = after(Clue.accuse).picking(*cards).after(Clue.accuse)

    private fun ClueState.showing(card: ClueCard, seat: Seat) = after(Move.Play(Clue.hand(seat), listOf(handOf(seat).indexOf(card)), Clue.shown), seat)

    private fun ClueState.shows(seat: Seat, pile: PileId): List<Piece?> = Clue.view(this, seat).piles.first { it.id == pile }.pieces

    private fun ClueState.notice(seat: Seat) = Clue.view(this, seat).notice?.text

    /** In the Conservatory, by the passage from the Lounge. */
    private val entered = start.making(Clue.passage)

    @Test
    fun allButTheSolutionIsDealtAndTheWeaponsAreInSixRooms() {
        for (players in Clue.players) {
            val dealt = Clue.start(players, Rules.DEFAULT, seed = 1)

            assertEquals(Deck.toSet(), (dealt.hands.flatten() + dealt.solution).toSet())
            assertEquals(Deck.size, dealt.hands.flatten().size + dealt.solution.size)
            assertTrue(dealt.hands.maxOf { it.size } - dealt.hands.minOf { it.size } <= 1)
            assertEquals(6, Weapon.entries.map(dealt.where::getValue).distinct().size)
            assertEquals(Suspect.SCARLET, dealt.suspect)
        }
    }

    @Test
    fun aSeatSeesNoCardsButItsOwnThoseShownToItAndThoseToPickFrom() = everyMatch { match, told ->
        for (viewer in match.seats) {
            val state = match.state
            val view = Clue.view(state, viewer)
            val faces = view.piles.filterNot { viewer == state.turn && it.id.name.startsWith("pick") }.flatMap { it.pieces }.filterIsInstance<PictureCard>()
            val shown = state.shown.filter { it.to == viewer }.map { it.card }
            val solved = state.solution.filter { state.isOver || state.phase is Phase.Looking && viewer == state.turn }

            assertEquals("$told, $viewer", emptySet<PictureCard>(), faces.toSet() - (state.handOf(viewer) + shown + solved).map { it.card }.toSet())
            for (other in state.secretFrom(viewer)) assertEquals("$told, $viewer", Clue.view(other, viewer), view)
        }
    }

    /** What might as well be so, for all that [viewer] may be told: other picks of the seat whose turn it is, and another card shown. */
    private fun ClueState.secretFrom(viewer: Seat): List<ClueState> {
        val naming = (phase as? Phase.Naming)?.takeIf { viewer != turn }
        val answer = onShow?.takeIf { viewer != it.by && viewer != it.to }

        return listOfNotNull(
            naming?.let { copy(phase = it.copy(picked = listOf(Suspect.PLUM, Weapon.ROPE, Room.HALL))) },
            answer?.let { seen -> copy(suggestion = suggestion.copy(shown = seen.copy(card = handOf(seen.by).first { it != seen.card }))) },
        )
    }

    @Test
    fun aTurnGoesOnWhileWhatComesOfItHappensByItself() {
        val suggested = entered.picking(Suspect.GREEN, Weapon.KNIFE).after(Clue.suggest)

        assertEquals(Phase.Suggested, suggested.phase)
        assertEquals("suggests Mr. Green, Knife, Conservatory", suggested.notice(bea))
        assertEquals(setOf(ann), Clue.waitingOn(suggested, able = emptySet()))
    }

    @Test
    fun whatCameOfASuggestionIsToldUntilTheNextTurnIsUnderWayAndWhatItWasUntilAnother() {
        val over = entered.suggesting(Suspect.SCARLET, Weapon.ROPE).after(endTurn)
        assertEquals("Nobody had any", over.notice(cy))

        for (move in listOf(Move.Roll(Clue.dice), Clue.accuse)) {
            val later = over.after(move).copy(turn = cy, phase = Phase.Starting)

            assertNull(later.notice(ann))
            assertTrue(Clue.view(later, ann).facts.any { "Rope" in it.label })
        }
    }

    @Test
    fun onlyWhatASeatHasSeenIsInItsNotebook() {
        val told = entered.suggesting(Suspect.GREEN, Weapon.KNIFE).showing(Weapon.KNIFE, bea)

        fun known(seat: Seat) = Clue.view(told, seat).notebook?.lines.orEmpty().filter { line -> line.marks.any { it.isNotEmpty() } }.associate { it.label to it.marks.indexOf("✓") }
        assertEquals(mapOf("Miss Scarlet" to 0, "Knife" to 1, "Study" to 0), known(ann))
        assertEquals(mapOf("Mr. Green" to 2, "Wrench" to 2, "Lounge" to 2), known(cy))
    }

    @Test
    fun whatItsNotebookRulesOutIsFadedForWhoeverPicksButCanStillBePicked() {
        val naming = entered.suggesting(Suspect.GREEN, Weapon.KNIFE).showing(Weapon.KNIFE, bea).after(Clue.accuse)
        val faded = Clue.view(naming, ann).piles.filter { it.faded.isNotEmpty() }.map { it.id }

        assertEquals(listOf(Suspect.SCARLET, Weapon.KNIFE, Room.STUDY).map(Clue::choice), faded)
        assertTrue(naming.moves().filterIsInstance<Move.Take>().map { it.from }.containsAll(faded))
    }

    @Test
    fun onlyACornerRoomHasAPassage() {
        assertEquals(Room.CONSERVATORY.pile, entered.spot)
        assertFalse(Clue.passage in start.copy(where = start.where + (Suspect.SCARLET to Room.HALL.pile)).moves())
    }

    @Test
    fun aSquareCanBeChangedForAnotherUntilTheTurnEndsButARoomCannot() {
        val hall = Mansion.squares.keys.first()
        val squares = Mansion.reach(hall, 2, emptySet()).filter { it in Mansion.squares }
        val moving = start.copy(where = start.where + (Suspect.SCARLET to hall), phase = Phase.Moving(hall, squares.toSet() + Room.LOUNGE.pile))
        assertFalse(endTurn in moving.moves())

        val walked = moving.after(Move.Play(hall, listOf(0), squares.first()))
        assertTrue(endTurn in walked.moves())
        assertEquals(squares.drop(1).toSet() + Room.LOUNGE.pile, walked.moves().filterIsInstance<Move.Play>().map { it.to }.toSet())

        val inside = walked.making(Move.Play(squares.first(), listOf(0), Room.LOUNGE.pile))
        assertEquals(Phase.Naming(listOf(Room.LOUNGE)), inside.phase)
    }

    @Test
    fun withNowhereToGoTheTurnCanOnlyEnd() = assertEquals(listOf(Clue.accuse, endTurn), start.copy(phase = Phase.Moving(Room.LOUNGE.pile, emptySet())).moves())

    @Test
    fun pickingAnotherOfTheSameSortReplacesIt() {
        val picked = entered.picking(Suspect.GREEN, Weapon.ROPE, Suspect.PLUM)

        assertEquals(listOf(Suspect.PLUM, Weapon.ROPE, Room.CONSERVATORY).map { it.card }, picked.shows(ann, Clue.picked))
        assertEquals(listOf(Suspect.GREEN.card), picked.shows(ann, Clue.choice(Suspect.GREEN)))
    }

    @Test
    fun aSuggestionBringsTheSuspectAndTheWeaponWhoseSeatMayThenSuggestThere() {
        val suggested = entered.suggesting(Suspect.MUSTARD, Weapon.KNIFE)
        assertEquals(setOf(Suspect.SCARLET, Suspect.MUSTARD, Weapon.KNIFE), suggested.tokensOn(Room.CONSERVATORY.pile).toSet())

        val next = suggested.copy(phase = Phase.Answered).after(endTurn)
        assertTrue(Clue.suggest in next.moves(bea))
        assertFalse(bea in next.copy(phase = Phase.Answered).after(endTurn).summoned)
    }

    @Test
    fun nobodyIsSummonedToTheRoomTheyAreIn() {
        val there = entered.copy(where = entered.where + (Suspect.MUSTARD to Room.CONSERVATORY.pile))

        assertEquals(emptySet<Seat>(), there.suggesting(Suspect.MUSTARD, Weapon.ROPE).summoned)
    }

    @Test
    fun theFirstToTheLeftWithAnyShowsOneOfThemToTheAskerAlone() {
        val asked = entered.suggesting(Suspect.GREEN, Weapon.WRENCH)
        assertEquals(Phase.Showing(cy), asked.phase)
        assertEquals(listOf(0, 1), asked.moves(cy).map { (it as Move.Play).positions.single() })

        val shown = asked.showing(Weapon.WRENCH, cy)
        assertEquals(listOf(Weapon.WRENCH.card, null, Weapon.WRENCH.card), shown.seats.map { shown.shows(it, Clue.shown).single() })
        assertEquals(listOf("shows you a card", "showed a card", "showed a card"), shown.seats.map { shown.notice(it) })
        assertEquals(listOf(Clue.accuse, endTurn), shown.moves())
        assertEquals("its place is kept", setOf(1), Clue.view(shown, cy).piles.first { it.id == Clue.hand(cy) }.gaps)
    }

    @Test
    fun whenNobodyHasAnyTheAskerMayEndTheTurnOrAccuse() {
        val asked = entered.suggesting(Suspect.SCARLET, Weapon.ROPE)

        assertEquals(Phase.Answered, asked.phase)
        assertEquals(listOf(Clue.accuse, endTurn), asked.moves())
    }

    @Test
    fun aRightAccusationWinsAndShowsEverybodyTheSolution() {
        val end = start.accusing(Room.HALL, Weapon.ROPE, Suspect.PLUM)

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea, cy))), Clue.outcome(end))
        for (seat in end.seats) assertEquals(crime.map { it.card }, end.shows(seat, Clue.solution))
    }

    @Test
    fun aWrongAccusationIsSeenByItsSeatAloneWhichIsThenOutButStillShowsCards() {
        val wrong = start.accusing(Suspect.GREEN, Weapon.ROPE, Room.HALL)
        assertEquals(crime.map { it.card }, wrong.shows(ann, Clue.solution))
        assertEquals(listOf(null, null, null), wrong.shows(bea, Clue.solution))

        val out = wrong.after(Clue.putBack)
        assertNull(Clue.outcome(out))
        assertEquals(setOf(ann), out.out)
        assertEquals(bea, out.turn)
        assertEquals(bea, out.copy(turn = cy, phase = Phase.Answered).after(endTurn).turn)

        val asked = out.copy(phase = Phase.Naming(listOf(Room.STUDY))).suggesting(Suspect.PEACOCK, Weapon.ROPE)
        assertEquals(Phase.Showing(ann), asked.phase)
    }

    @Test
    fun whoeverIsOutInFrontOfADoorGoesIn() {
        val door = Mansion.doors.entries.first { it.value == Room.LIBRARY }.key
        val wrong = start.copy(where = start.where + (Suspect.SCARLET to door)).accusing(Suspect.GREEN, Weapon.ROPE, Room.HALL)

        assertEquals(Room.LIBRARY.pile, wrong.after(Clue.putBack).where[Suspect.SCARLET])
    }

    @Test
    fun theLastOneLeftStillHasToSolveItOrNobodyWins() {
        val last = start.copy(out = setOf(bea)).accusing(Suspect.GREEN, Weapon.ROPE, Room.HALL).after(Clue.putBack)
        assertNull(Clue.outcome(last))
        assertEquals(cy, last.copy(phase = Phase.Answered).after(endTurn).turn)
        assertEquals(outcomeOf(listOf(setOf(cy), setOf(ann, bea))), Clue.outcome(last.accusing(Suspect.PLUM, Weapon.ROPE, Room.HALL)))

        val end = last.accusing(Suspect.GREEN, Weapon.ROPE, Room.HALL).after(Clue.putBack)
        assertEquals(outcomeOf(listOf(setOf(ann, bea, cy))), Clue.outcome(end))
        assertEquals("Nobody solved it", end.notice(ann))
        for (seat in end.seats) assertEquals(crime.map { it.card }, end.shows(seat, Clue.solution))
    }

    @Test
    fun anAccusationCanBeTakenBackButNotASuggestion() {
        assertEquals(start, start.after(Clue.accuse).picking(Suspect.PLUM).after(Clue.back))
        assertFalse(Clue.back in entered.moves())
    }

    @Test
    fun onlyWhoeverIsToMoveSeesWhereTheyCanGo() {
        val moving = start.after(Move.Roll(Clue.dice))

        assertTrue(moving.moves().filterIsInstance<Move.Play>().all { move -> Clue.view(moving, ann).piles.any { it.id == move.to } })
        assertEquals(Suspect.entries.count { moving.where[it] in Mansion.squares }, Clue.view(moving, bea).piles.count { it.id in Mansion.squares })
    }

    @Test
    fun aSuggestionThatNobodyCanAnswerCountsOnceEvenIfItsPlayerThenThinksTwice() {
        fun pick(vararg cards: ClueCard) = cards.map { ann to Move.Take(Clue.choice(it), Clue.picked) }.toTypedArray()

        val results = Clue.results(
            start,
            players = 3,
            ann to Clue.passage, *pick(Suspect.WHITE, Weapon.ROPE), ann to Clue.suggest,
            ann to Clue.accuse, ann to Clue.back, ann to Clue.accuse, *pick(Suspect.PLUM, Weapon.ROPE, Room.HALL), ann to Clue.accuse,
        )

        assertEquals(listOf(1, 0, 0), results.line("Suggestions"))
        assertEquals(listOf(1, 0, 0), results.line("Nobody had any"))
        assertEquals(listOf(0, 0, 1), results.line("Dragged to a room"))
    }
}
