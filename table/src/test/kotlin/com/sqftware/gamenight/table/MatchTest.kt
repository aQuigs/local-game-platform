package com.sqftware.gamenight.table

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class MatchTest {
    // Seed 0 gives seat 0 the first turn
    private val start = Match.start(Countdown, players = 2, Rules.DEFAULT, seed = 0)

    private fun Match<Countdown.State>.afterPlaying(seat: Int, take: Int) =
        checkNotNull(play(Seat(seat), taking(take), version))

    @Test
    fun aSnapshotGivesASeatItsViewItsMovesAndWhoTheGameWaitsOn() {
        assertEquals(Snapshot(version = 0, Countdown.view(start.state, Seat(0)), moves = listOf(taking(1), taking(2)), offeredSince = 0, toAct = setOf(Seat(0)), outcome = null, atOnce = listOf(0, 1)), start.snapshot(Seat(0)))
        assertEquals(emptyList<Int>(), start.snapshot(Seat(1)).takes)
        assertEquals(10, start.snapshot(Seat(1)).left)
    }

    @Test
    fun onlyASeatThatWaitsAtAScreenOfItsOwnIsToldWhatItMaySetAside() {
        val ahead = object : Game<Countdown.State> by Countdown {
            override fun premoves(state: Countdown.State, seat: Seat) = listOf(Premove(taking(1)))
        }
        val dealt = Match.start(ahead, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0)
        val none = List(3) { emptyList<Premove>() }
        fun Match<Countdown.State>.listed() = (seats.map(::snapshot) + watching).map { it.premoves }

        assertEquals(listOf(emptyList(), listOf(Premove(taking(1))), emptyList()), dealt.listed())
        assertEquals("where the next to play may be looking on", none, dealt.onOnePhone().listed())
        assertEquals("once it is over", none, dealt.afterPlaying(0, 2).afterPlaying(1, 2).afterPlaying(0, 1).listed())
    }

    @Test
    fun anAcceptedMoveGivesTheNextMatchAndLeavesThisOneAsItWas() {
        val next = start.afterPlaying(seat = 0, take = 2)

        assertEquals(Snapshot(version = 1, Countdown.view(next.state, Seat(1)), moves = listOf(taking(1), taking(2)), offeredSince = 1, toAct = setOf(Seat(1)), outcome = null, atOnce = listOf(0, 1)), next.snapshot(Seat(1)))
        assertEquals(10, start.state.left)
    }

    @Test
    fun aMoveIsRefusedOutOfTurnOrWhenTheRulesDoNotAllowIt() {
        assertNull(start.play(Seat(1), taking(1), start.version))
        assertNull(start.play(Seat(0), taking(3), start.version))
    }

    @Test
    fun aMoveIsStaleOnceWhatItsSeatMayDoHasChangedSinceTheSnapshotItAnswers() {
        val twoMovesOn = start.afterPlaying(seat = 0, take = 1).afterPlaying(seat = 1, take = 1)

        // Seat 0 is offered the same moves as at the start, but its turn came round again in between
        assertNull(twoMovesOn.play(Seat(0), taking(1), seen = 0))
        assertNull(twoMovesOn.play(Seat(0), taking(1), seen = 3))
    }

    @Test
    fun seatsActingAtOnceDoNotMakeEachOtherStaleButASecondTapIs() {
        val taken = Match.start(Scramble, players = 2, Rules.DEFAULT, seed = 0).play(Seat(0), taking(1), seen = 0)!!

        assertNull("though it is offered the same again", taken.play(Seat(0), taking(1), seen = 0))
        assertEquals(8, taken.play(Seat(0), taking(1), seen = 1)?.state?.left)
        assertEquals(8, taken.play(Seat(1), taking(1), seen = 0)?.state?.left)
    }

    /** As [Countdown], where a seat may also try to take 3, unless it is shown that it cannot. */
    private class Guessing(override val hasHands: Boolean) : Game<Countdown.State> by Countdown {
        override fun tries(state: Countdown.State, seat: Seat) = listOf(1, 2, 3).map { Try(taking(it)) { "That's too many" } }
    }

    @Test
    fun whereMovesAreHiddenASeatIsOfferedAllItMayTryAndEverySeatIsToldThatTheyAre() {
        fun offered(rules: Rules) = seats(2).map { Match.start(Guessing(hasHands = true), players = 2, rules, seed = 0).snapshot(it) }.map { it.takes to it.view.hidesMoves }

        assertEquals(listOf(listOf(1, 2, 3) to true, emptyList<Int>() to true), offered(Rules.DEFAULT))
        assertEquals(listOf(listOf(1, 2) to false, emptyList<Int>() to false), offered(movesShown))
    }

    @Test
    fun aTryThatIsAlwaysOfferedIsBesideWhatIsLegalWhereMovesAreShown() {
        val (hand, pile) = PileId("hand", Seat(0)) to PileId("pile")
        val legal = Move.Play(hand, listOf(0, 2), pile)
        val game = object : Game<Countdown.State> by Countdown {
            override fun choices(state: Countdown.State, seat: Seat) = if (seat == state.turn) listOf(legal.then { state.copy(left = 0) }) else emptyList()

            override fun tries(state: Countdown.State, seat: Seat) = listOf(tryAny(hand, 3, pile, most = 2, always = true) { "That's no pair" }, Try(taking(1)))
        }
        val start = Match.start(game, players = 2, movesShown, seed = 0)
        val offered = start.snapshot(Seat(0))
        val anything = legal.copy(positions = listOf(0, 1, 2), most = 2)

        assertEquals(listOf(anything, legal) to true, offered.moves to offered.view.hidesMoves)
        assertEquals(0, start.play(Seat(0), legal, seen = 0)?.state?.left)
        assertEquals("That's no pair", start.play(Seat(0), anything.copy(positions = listOf(0, 1)), seen = 0)?.snapshot(Seat(0))?.view?.notice?.text)
    }

    @Test
    fun theEndOfAGameIsToldEvenToASeatWhoseLastTryWasRefused() {
        val atOnce = object : Game<Countdown.State> by Scramble {
            override fun tries(state: Countdown.State, seat: Seat) = listOf(1, 2, 3).map { Try(taking(it)) { "That's too many" } }
        }
        var match = Match.start(atOnce, players = 2, Rules.DEFAULT, seed = 0).afterPlaying(seat = 1, take = 3)
        assertEquals("That's too many", match.snapshot(Seat(1)).view.notice?.text)

        while (match.outcome == null) match = match.afterPlaying(seat = 0, take = 1)

        assertEquals(atOnce.view(match.state, Seat(1)).notice, match.snapshot(Seat(1)).view.notice)
    }

    @Test
    fun aTryThatIsNotLegalChangesNothingAndItsSeatAloneIsToldWhy() {
        val start = Match.start(Guessing(hasHands = true), players = 2, Rules.DEFAULT, seed = 0)
        val tried = start.afterPlaying(seat = 0, take = 3)

        assertEquals(start.state, tried.state)
        assertEquals(listOf("That's too many", "10"), seats(2).map { tried.snapshot(it).view.notice?.text })
        assertEquals("as a clock ticks", listOf("That's too many", "10"), seats(2).map { tried.timeUp().snapshot(it).view.notice?.text })
        assertNull("a second tap", tried.play(Seat(0), taking(3), seen = 0))
        assertEquals(listOf("8", "8"), tried.afterPlaying(seat = 0, take = 2).let { next -> seats(2).map { next.snapshot(it).view.notice?.text } })
    }

    @Test
    fun aRecordingNoLongerPlaysOnceOneOfItsMovesIsOnlyTried() {
        fun recording(take: Int) = Recording(seats = 2, seed = 0, still = 1, "", listOf(Recorded(Seat(0), taking(take), "")))

        assertNotNull(Guessing(hasHands = true).replayed(recording(2)))
        assertNull(Guessing(hasHands = true).replayed(recording(3)))
    }

    @Test
    fun timeRunsOutInARecordingWhileNobodyMoves() {
        val recording = Recording(seats = 2, seed = 0, still = 1, "", listOf(waited(3, "Nobody takes any."), Recorded(Seat(0), taking(2), "")))
        val played = checkNotNull(Dwindling.replayed(recording))

        assertEquals(listOf(10, 9, 8, 7, 5), played.map { (came, _) -> came.match.state.left })
        assertEquals(listOf(null, recording.moves[0], null, null, recording.moves[1]), played.map { (_, recorded) -> recorded })
        assertNull("where none is running", Countdown.replayed(recording))
    }

    @Test
    fun whereEveryoneIsBusyWithTheirOwnEachIsToldWhyUntilTheyMoveThemselves() {
        val game = object : Game<Countdown.State> by Scramble {
            override val takesTurns = false

            override fun tries(state: Countdown.State, seat: Seat) = listOf(1, 3).map { Try(taking(it)) { "That's too many" } }
        }
        val tried = seats(2).fold(Match.start(game, players = 2, Rules.DEFAULT, seed = 0)) { match, seat -> match.play(seat, taking(3), match.version)!! }
        fun Match<Countdown.State>.told() = seats(2).map { snapshot(it).view.notice?.text == "That's too many" }

        assertEquals(listOf(true, true), tried.told())
        assertEquals(listOf(true, false), tried.play(Seat(1), taking(1), tried.version)!!.told())
    }

    @Test
    fun whereNobodyHasAnythingToHideEveryoneIsToldWhyAndTheOthersWhoTried() {
        val tried = Match.start(Guessing(hasHands = false), players = 2, Rules.DEFAULT, seed = 0).afterPlaying(seat = 0, take = 3)

        assertEquals(listOf("That's too many", "{0}: That's too many"), seats(2).map { tried.snapshot(it).view.notice?.text })
    }

    @Test
    fun aPlayMadeOfManyToTryIsTheLegalOneOfThosePieces() {
        val (hand, pile) = PileId("hand", Seat(0)) to PileId("pile")
        val game = object : Game<Countdown.State> by Countdown {
            override fun choices(state: Countdown.State, seat: Seat) = if (seat == state.turn) listOf(Move.Play(hand, listOf(0, 2), pile).then { state.copy(left = 0) }) else emptyList()

            override fun tries(state: Countdown.State, seat: Seat) = listOf(tryAny(hand, 3, pile, most = 2))
        }
        val start = Match.start(game, players = 2, Rules.DEFAULT, seed = 0)
        fun playing(vararg positions: Int) = start.play(Seat(0), (start.snapshot(Seat(0)).moves.single() as Move.Play).copy(positions = positions.toList()), seen = 0)?.state?.left

        assertEquals(listOf(0, 10, 10, null), listOf(playing(0, 2), playing(0, 1), playing(2), playing(0, 1, 2)))
    }

    @Test
    fun whereSeatsActAtOnceTheGameWaitsOnlyOnThoseYetToAct() {
        // Each seat acts once, and here in order
        val once = object : Game<Countdown.State> by Scramble {
            override fun choices(state: Countdown.State, seat: Seat) = Scramble.choices(state, seat).filter { seat.index >= 10 - state.left }
        }
        val matches = seats(2).runningFold(Match.start(once, players = 3, Rules.DEFAULT, seed = 0)) { match, seat -> match.play(seat, taking(1), seen = 0)!! }

        assertEquals(List(3) { acted -> seats(3).drop(acted).toSet() }, matches.map { it.toAct })
    }

    @Test
    fun aSeatTheGameDoesNotWaitOnMayStillMove() {
        val waitingOnOne = object : Game<Countdown.State> by Scramble {
            override fun waitingOn(state: Countdown.State, able: Set<Seat>) = setOf(Seat(1))
        }
        val match = Match.start(waitingOnOne, players = 2, Rules.DEFAULT, seed = 0)

        assertEquals(setOf(Seat(1)), match.toAct)
        assertEquals(match.seats.toSet(), match.able)
        assertEquals(setOf(Seat(1)), match.snapshot(Seat(0)).toAct)
        assertEquals(9, match.play(Seat(0), taking(1), seen = 0)?.state?.left)
    }

    @Test
    fun inARaceAMoveIsTimedFromWhatPromptedItWhateverElseHasHappenedSince() {
        val race = object : Game<Countdown.State> by Scramble {
            override fun choices(state: Countdown.State, seat: Seat) = Scramble.choices(state, seat).map { it.move.then(prompt = (10 - state.left) / 2, effect = it.effect) }
        }
        val matches = generateSequence(Match.start(race, players = 2, Rules.DEFAULT, seed = 0)) { it.play(Seat(0), taking(1), it.version) }

        assertEquals(listOf(0, 0, 2, 2, 4), matches.take(5).map { it.snapshot(Seat(1)).promptedSince.first() }.toList())
        assertEquals("a word that answers something else is offered anew, though it reads the same", listOf(0, 0, 2, 2, 4), matches.take(5).map { it.snapshot(Seat(1)).offeredSince }.toList())
        assertEquals("only where a move is raced for", emptyList<Int>(), start.snapshot(Seat(0)).promptedSince)
    }

    @Test
    fun aPlayThatIsSpelledCoversTwoOfItsPiecesOrMoreInAnyOrder() {
        val word = Move.Play(PileId("hand"), listOf(0, 1, 2, 3), PileId("pile"), most = 3, isSpelled = true)
        fun covers(vararg positions: Int, isSpelled: Boolean = true) = word.covers(word.copy(positions = positions.toList(), isSpelled = isSpelled))

        assertEquals(listOf(true, true), listOf(covers(3, 0), covers(2, 3, 1)))
        assertEquals(listOf(false, false, false, false), listOf(covers(1), covers(3, 2, 1, 0), covers(4, 0), covers(0, 3, isSpelled = false)))
        assertThrows(IllegalArgumentException::class.java) { covers(1, 0, 1) }
    }

    @Test
    fun aPlayOfOnlySomeOfTheCardsOfferedIsTimedFromWhatPromptedItByTheHostAndTheGuestAlike() {
        val offered = Move.Play(PileId("hand"), listOf(0, 1), PileId("pile"), most = 2)
        val race = object : Game<Countdown.State> by Scramble {
            override fun choices(state: Countdown.State, seat: Seat) = listOf(offered.then(prompt = "start") { made -> state.copy(left = made.positions.size) })

            override fun clocked(state: Countdown.State, seat: Seat, took: Duration) = state.copy(left = 0)
        }
        val match = Match.start(race, players = 2, Rules.DEFAULT, seed = 0).play(Seat(0), offered, seen = 0)!!
        val some = offered.copy(positions = listOf(1))

        assertEquals(listOf(0, 0), listOf(offered, some).map { match.timedFrom(Seat(0), it) })
        assertEquals(listOf(0, 0), listOf(offered, some).map { match.snapshot(Seat(0)).timedFrom(it) })
        assertEquals("it is in the race too", listOf(0, 0), listOf(offered, some).map { match.play(Seat(0), it, seen = 1, took = 1.seconds)?.state?.left })
    }

    @Test
    fun nobodyIsAskedWhatToDoOnceTheGameIsOverOrWhileSomethingIsToHappenByItself() {
        val asked = mutableListOf<Int>()
        val falling = object : Game<Countdown.State> by Countdown {
            override fun choices(state: Countdown.State, seat: Seat) = Countdown.choices(state, seat).also { asked += state.left }

            override fun onward(state: Countdown.State) = if (state.left == 4) state.copy(left = 1) else null
        }
        val four = Match.start(falling, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).afterPlaying(seat = 0, take = 1)
        val over = checkNotNull(four.onward).afterPlaying(seat = 1, take = 1)

        assertEquals(listOf(emptySet<Seat>(), emptySet()), listOf(four.able, over.able))
        assertEquals(setOf(5, 1), asked.toSet())
    }

    /** As [Scramble], where a first take is all there is until everyone has seen it. */
    private val round = object : Game<Countdown.State> by Scramble {
        override fun choices(state: Countdown.State, seat: Seat) =
            if (state.left == 10) Scramble.choices(state, seat) else listOf(nextRound.together { state.copy(left = 10) })
    }

    private val dealt = Match.start(round, players = 3, Rules.DEFAULT, seed = 0)

    private fun roundOver(match: Match<Countdown.State> = dealt) = checkNotNull(match.play(Seat(0), taking(1), seen = 0))

    private fun <S> Match<S>.saying(seat: Int) = checkNotNull(play(Seat(seat), nextRound, version))

    @Test
    fun aResultStaysUntilEveryoneHasPutItAway() {
        val one = roundOver().saying(seat = 1)
        assertEquals(9, one.state.left)
        assertEquals(setOf(Seat(0), Seat(2)), one.toAct)
        assertEquals(emptyList<Move>(), one.snapshot(Seat(1)).moves)

        val two = one.saying(seat = 0)
        assertEquals(9, two.state.left)
        assertEquals("as long as it was", one.timerSince, two.timerSince)

        val all = two.saying(seat = 2)
        assertEquals(10, all.state.left)
        assertEquals(seats(3).toSet(), all.toAct)
        assertNull(all.timer)
    }

    @Test
    fun aTimerAsLongAsTheOneBeforeStartsAgainOnlyWhereWhatItIsCountedFromChanges() {
        val eachTake = object : Game<Countdown.State> by Countdown {
            override fun timer(state: Countdown.State) = 1.minutes

            override fun timerFrom(state: Countdown.State) = state.left.takeIf { it < 9 }
        }
        val dealt = Match.start(eachTake, players = 2, Rules.DEFAULT, seed = 0)
        val once = dealt.afterPlaying(seat = 0, take = 1)

        assertEquals(listOf(0, 0, 2), listOf(dealt, once, once.afterPlaying(seat = 1, take = 2)).map { it.timerSince })
    }

    @Test
    fun aResultIsPutAwayForWhoeverTakesTooLong() {
        val over = roundOver()
        assertNull("until anyone has put it away", over.timer)

        val one = over.saying(seat = 1)
        assertEquals(Match.PATIENCE, one.timer)

        assertEquals(10, one.timeUp().state.left)
    }

    @Test
    fun oneTapPutsAResultAwayOnAPhoneThatSeveralShare() {
        assertEquals(10, roundOver(dealt.onOnePhone()).saying(seat = 1).state.left)
    }

    @Test
    fun theOutcomeAppearsWhenTheGameEndsAndNobodyMayMoveAfter() {
        val rules = Rules.DEFAULT.with(Countdown.startOption, 5)
        val oneLeft = Match.start(Countdown, players = 2, rules, seed = 0).afterPlaying(0, 2).afterPlaying(1, 2)
        assertNull(oneLeft.outcome)

        val over = oneLeft.afterPlaying(seat = 0, take = 1)

        assertEquals(Outcome(listOf(setOf(Seat(0)), setOf(Seat(1)))), over.outcome)
        assertEquals(emptySet<Seat>(), over.toAct)
    }

    @Test
    fun aGameCannotStartWithMoreOrFewerPlayersThanItTakes() {
        assertThrows(IllegalArgumentException::class.java) { Match.start(Countdown, players = 4, Rules.DEFAULT, seed = 0) }
    }

    @Test
    fun seatsInTurnAfterOneGoAroundTheTableBackToItPassingOverThoseNotAmongThem() {
        assertEquals(listOf(2, 3, 0, 1).map(::Seat), seats(4).inTurnAfter(Seat(1)))
        assertEquals(listOf(3, 0).map(::Seat), setOf(Seat(3), Seat(0)).inTurnAfter(Seat(1)))
    }

    /** As [Countdown], where a seat may resign while there is an even number left, and the last not to takes them all. */
    private class Losing(private val isTogether: Boolean = false, private val stillIn: ((Countdown.State) -> List<Seat>)? = null, private val teams: List<Set<Seat>> = emptyList()) : Game<Countdown.State> by Countdown {
        override val players = 2..4
        override val usualMost = 4
        override val resigning = Resigning<Countdown.State>(room = { it.left % 2 == 0 }, stillIn, isTogether) { state, by -> state.copy(left = 0, winner = by) }

        override fun view(state: Countdown.State, seat: Seat) = Countdown.view(state, seat).copy(partners = teams.firstOrNull { seat in it }.orEmpty() - seat)
    }

    private fun losing(players: Int, game: Losing = Losing()) = Match.start(game, players, Rules.DEFAULT, seed = 0)

    private fun Match<Countdown.State>.says(seat: Int, word: Move.Say) = checkNotNull(play(Seat(seat), word, version))

    private fun Match<Countdown.State>.told() = seats.map { snapshot(it).view.notice }

    @Test
    fun ofTwoTheOtherWinsOnceASeatHasSaidItIsSureThatItResigns() {
        val start = losing(players = 2)
        assertEquals(listOf(Seat(0)), start.mayResign)
        assertEquals("with no room", emptyList<Seat>(), start.afterPlaying(seat = 0, take = 1).mayResign)

        val asked = start.says(0, EarlyEnd.RESIGNING.ask)
        assertEquals(listOf(listOf(EarlyEnd.RESIGNING.yes, EarlyEnd.RESIGNING.no), emptyList()), seats(2).map { asked.snapshot(it).moves })
        assertEquals(listOf("Resign the game?", "10"), asked.told().map { it?.text })
        assertEquals(setOf(Seat(0)), asked.toAct)
        assertEquals(start.snapshot(Seat(0)).moves, asked.says(0, EarlyEnd.RESIGNING.no).snapshot(Seat(0)).moves)

        val over = asked.says(0, EarlyEnd.RESIGNING.yes)
        assertEquals(wonBy(setOf(Seat(1))), over.outcome)
        assertEquals(List(2) { Notice("resigns", Seat(0)) }, over.told())
        assertEquals(emptyList<Seat>(), over.mayResign)
    }

    @Test
    fun ofMoreTheGameGoesOnUntilAllButOneHaveResignedAsTheyThenMayAtAnyTime() {
        val one = losing(players = 3).resigning(listOf(Seat(0)))
        assertNull(one.outcome)
        assertEquals("on whose turn it was", setOf(Seat(0)), one.toAct)
        assertEquals(List(3) { Notice("resigns", Seat(0)) }, one.told())
        assertEquals(listOf(Seat(1), Seat(2)), one.mayResign)
        assertEquals("who may not move", setOf(Seat(0)), one.able)

        val next = one.afterPlaying(seat = 0, take = 1)
        assertEquals(List(3) { Notice("9") }, next.told())
        assertEquals(List(3) { Fact("Resigned", seats = setOf(Seat(0))) }, seats(3).map { next.snapshot(it).view.facts.last() })
        assertEquals("with no room for others", listOf(Seat(1), Seat(2)), next.mayResign)

        val asked = one.says(1, EarlyEnd.RESIGNING.ask)
        assertEquals("while another is asked", listOf("resigns", "Resign the game?", "resigns"), asked.told().map { it?.text })

        assertEquals(wonBy(setOf(Seat(1)), players = 3), next.resigning(listOf(Seat(2))).outcome)
    }

    @Test
    fun aTeamHasLostOnceBothPartnersHaveResigned() {
        val start = losing(players = 4, Losing(teams = partners))

        assertNull("one of each", start.resigning(listOf(Seat(0), Seat(1))).outcome)
        assertEquals(wonBy(setOf(Seat(1)), players = 4), start.resigning(listOf(Seat(0), Seat(2))).outcome)


        fun asked(match: Match<Countdown.State>, seat: Int) = match.says(seat, EarlyEnd.RESIGNING.ask).told()[seat]?.text
        assertEquals("Resign? The game ends once your partner has too", asked(start, seat = 0))
        assertEquals("the last of its team", "Resign the game?", asked(start.resigning(listOf(Seat(0))), seat = 2))
    }

    @Test
    fun theLastSeatNotToResignWinsAsSoonAsTheOthersAreOut() {
        val game = Losing(stillIn = { state -> seats(3).filter { it != Seat(1) || state.left > 9 } })

        assertEquals(wonBy(setOf(Seat(2)), players = 3), losing(players = 3, game).resigning(listOf(Seat(0))).afterPlaying(seat = 0, take = 1).outcome)
    }

    @Test
    fun onceOnlyThoseWhoResignedAreLeftTheyPlayOnAndMayResignAnew() {
        val game = Losing(stillIn = { state -> if (state.left > 9) seats(4) else seats(2) })
        val left = losing(players = 4, game).resigning(listOf(Seat(0), Seat(1))).afterPlaying(seat = 0, take = 2)

        assertNull(left.outcome)
        assertEquals(listOf(Seat(1)), left.mayResign)
        assertEquals(wonBy(setOf(Seat(0)), players = 4), left.resigning(listOf(Seat(1))).outcome)
    }

    @Test
    fun whereSeatsActTogetherEachMayResignAtAnyTimeButNotOnAPhoneTheyShare() {
        val dealt = losing(players = 2, Losing(isTogether = true))

        assertEquals(seats(2), dealt.mayResign)
        assertEquals(seats(2), dealt.afterPlaying(seat = 0, take = 1).mayResign)
        assertEquals(emptyList<Seat>(), dealt.onOnePhone().mayResign)
    }

    @Test
    fun atOnePhoneOnlyWhoeverItIsPassedToMayResign() {
        val asked = losing(players = 3).onOnePhone().says(0, EarlyEnd.RESIGNING.ask)
        assertEquals("as they all look on", List(3) { "Resign? The game ends once all but one have" }, asked.told().map { it?.text })

        val one = asked.says(0, EarlyEnd.RESIGNING.yes)

        assertEquals(emptyList<Seat>(), one.mayResign)
        assertEquals("with no room", emptyList<Seat>(), one.afterPlaying(seat = 0, take = 1).mayResign)
        assertEquals(listOf(Seat(1)), one.afterPlaying(seat = 0, take = 2).mayResign)
    }
}
