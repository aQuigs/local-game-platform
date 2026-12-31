package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.games.kickback.Goal.EIGHT_OF_ONE_COLOR
import com.sqftware.gamenight.games.kickback.Goal.FLUSH
import com.sqftware.gamenight.games.kickback.Goal.FOUR_FACE_CARDS
import com.sqftware.gamenight.games.kickback.Goal.FULL_HOUSE
import com.sqftware.gamenight.games.kickback.Goal.JUMP_AHEAD
import com.sqftware.gamenight.games.kickback.Goal.KICKER
import com.sqftware.gamenight.games.kickback.Goal.SIX_EVENS
import com.sqftware.gamenight.games.kickback.Goal.STRAIGHT
import com.sqftware.gamenight.games.kickback.Goal.SUITED_21
import com.sqftware.gamenight.games.kickback.Goal.THREE_OF_A_KIND
import com.sqftware.gamenight.games.kickback.Goal.THREE_PAIR
import com.sqftware.gamenight.games.kickback.Goal.TWO_PAIR
import com.sqftware.gamenight.games.kickback.Kickback.changePicks
import com.sqftware.gamenight.games.kickback.Kickback.deck
import com.sqftware.gamenight.games.kickback.Kickback.discard
import com.sqftware.gamenight.games.kickback.Kickback.goals
import com.sqftware.gamenight.games.kickback.Kickback.hand
import com.sqftware.gamenight.games.kickback.Kickback.keepPicks
import com.sqftware.gamenight.games.kickback.Kickback.lastSet
import com.sqftware.gamenight.games.kickback.Kickback.offer
import com.sqftware.gamenight.games.kickback.Kickback.ready
import com.sqftware.gamenight.games.kickback.Kickback.spent
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KickbackContractTest : CardGameContract<KickbackState>(Kickback) {
    override fun pack(players: Int, rules: Rules): List<Card> = pack(rules[Kickback.decksOption])

    /** One set is seldom both goals of a seat that are next to each other. */
    override val beyondRandomPlay = setOf("kickback.double=true")

    /** Mostly a set where there is one, as games drag on without. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val sets = snapshot.moves.filter { it is Move.Play && it.word == "Play set" }

        return if (sets.isNotEmpty() && random.nextInt(4) > 0) sets.random(random) else checkNotNull(snapshot.sensibleMove(random))
    }

    override fun checks(playthrough: Playthrough<KickbackState>) = super.checks(playthrough) + ::aHandIsBackToItsSizeBetweenTurns

    /** While the goals are chosen, they have the room of all that is put out for play. */
    override fun isOutOfSight(state: KickbackState, pile: PileId) = pile.seat == null && state.ready.size < state.progress.size

    private fun aHandIsBackToItsSizeBetweenTurns(match: Match<KickbackState>, told: String) {
        val state = match.state
        val size = if (match.seats.size > 3) 8 else 9

        for (seat in match.seats.filter { it != state.turn }) assertEquals(told, size, state.table[hand(seat)].size)
    }
}

class GoalTest {
    private fun of(text: String, long: Int = LONG, goals: Collection<Goal> = Goal.entries) = goals.madeOf(cards(text), long)

    private fun Goal.sets(text: String, long: Int = LONG): Set<String> {
        val held = cards(text)

        return among(held, long).map { set -> set.joinToString(" ") { "${held[it]}" } }.also { assertEquals(it.distinct(), it) }.toSet()
    }

    /** A set of each goal that may have no other in it. */
    private val alone = mapOf(TWO_PAIR to "8S KH 8D KC", THREE_OF_A_KIND to "7C 7H 7S", STRAIGHT to "9H 5H 7D 6C 8S", FLUSH to "2H 3H 6H JH KH", SUITED_21 to "4S 7S KS", EIGHT_OF_ONE_COLOR to "2H 3H 5H KH 7D 8D 9D JD", FOUR_FACE_CARDS to "JS QH QC KD", SIX_EVENS to "2S 4H 4C 6D 8S 10H")

    @Test
    fun aGoalIsMadeOfItsCardsAndNoOthers() {
        alone.forEach { (goal, text) -> assertEquals(setOf(goal), of(text)) }

        val nothing = listOf("8S 8D", "8S 8D 8H 8C 2C", "8S 8D KH", "8S 8D KH KC 2C", "5H 6C 7D 8S", "5H 6C 7D 8S 10H", "2H 6H 9H JH", "2H 6H 9H JH AC", "QH QS QD QC 4C", "2H 6H 9H JH AH KH",
            "JS QH QC KD KS", "2S 4H 4C 6D 8S", "2S 4H 4C 6D 8S 7H", "2H 3H 5H KH 7D 8D 9D JC", "2H 3H 5H KH 7D 8D 9D")
        nothing.forEach { assertEquals(it, emptySet<Goal>(), of(it)) }
    }

    @Test
    fun anAceIsLowOrHighInAStraightButNeverBetween() {
        assertEquals(listOf(setOf(STRAIGHT), setOf(STRAIGHT)), listOf("AS 2D 3C 4H 5S", "10S JD QC KH AS").map(::of))
        assertEquals(listOf(emptySet<Goal>(), emptySet()), listOf("KS AD 2C 3H 4S", "JD QC KH AS 2D").map(::of))
    }

    @Test
    fun threeOfOneSuitThatAddUpTo21CountAnAceAsOneOrEleven() {
        val made = listOf("4S 7S KS", "AS QS KS", "AS 2S 8S", "AS 9S AS", "7S 7S 7S")
        assertTrue(made.all { SUITED_21 in of(it) })

        val nothing = listOf("4S 7S KH", "4S 7S 9S", "AS 2S 7S", "2S 3S 6S KS", "10S KS")
        nothing.forEach { assertEquals(it, emptySet<Goal>(), of(it)) }
    }

    @Test
    fun aSetIsEveryGoalOfItsGameThatIsInIt() {
        assertEquals(setOf(STRAIGHT, FLUSH), of("5H 6H 7H 8H 9H", goals = Goal.entries - SUITED_21))
        assertEquals(setOf(FLUSH, SUITED_21), of("4H 7H 10H QH KH"))
        assertEquals(setOf(TWO_PAIR, THREE_PAIR), of("5S 5D 9H 9C KS KH"))
        assertEquals("in no game with neither", emptySet<Goal>(), of("5S 5D 9H 9C KS KH", goals = listOf(TWO_PAIR, FLUSH)))
        assertEquals(setOf(TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE), of("QH 4C QS 4D QD"))
        assertEquals("with two decks", setOf(TWO_PAIR, FLUSH), of("7H 7H 9H 9H KH"))
        assertEquals("with cards of no set", emptySet<Goal>(), of("QH 4C QS 4D QD 5D"))
    }

    @Test
    fun aHouseRuleHasStraightsAndFlushesOfFourAndNoLongerOnes() {
        assertEquals(listOf(setOf(STRAIGHT), setOf(FLUSH)), listOf("5H 6C 7D 8S", "2H 3H 6H JH").map { of(it, SHORT) })
        assertEquals(listOf(emptySet<Goal>(), emptySet()), listOf("5H 6C 7D 8S 9H", "2H 6H 9H JH AH").map { of(it, SHORT) })
    }

    @Test
    fun everySetInAHandIsFoundOnce() {
        assertEquals(setOf("8♠ 8♦ K♥ K♣", "8♠ 8♦ 2♥ 2♣", "K♥ K♣ 2♥ 2♣"), TWO_PAIR.sets("8S 8D KH KC 2H 2C 5S"))
        assertEquals(setOf("7♣ 7♥ 7♠", "7♣ 7♥ 7♦", "7♣ 7♠ 7♦", "7♥ 7♠ 7♦"), THREE_OF_A_KIND.sets("7C 7H 7S 7D"))
        assertEquals(setOf("4♣ 5♥ 6♣ 7♦ 8♠", "4♣ 5♠ 6♣ 7♦ 8♠", "5♥ 6♣ 7♦ 8♠ 9♥", "5♠ 6♣ 7♦ 8♠ 9♥"), STRAIGHT.sets("4C 5H 5S 6C 7D 8S 9H"))
        assertEquals(6, FLUSH.sets("2H 3H 4H 8H 9H JH KS").size)
        assertEquals(setOf("7♣ 7♥ 7♠ 2♣ 2♦", "7♣ 7♥ 7♠ K♣ K♦"), FULL_HOUSE.sets("7C 7H 7S 2C 2D KC KD"))
        assertEquals(setOf("8♠ 8♦ K♥ K♣ 2♥ 2♣", "8♠ 8♦ K♥ K♣ 2♥ 2♠", "8♠ 8♦ K♥ K♣ 2♣ 2♠"), THREE_PAIR.sets("8S 8D KH KC 2H 2C 2S"))
        assertEquals(setOf("A♠ K♠ Q♠", "A♠ 2♠ 8♠"), SUITED_21.sets("AS KS QS 2S 8S 8H"))
        assertEquals(9, EIGHT_OF_ONE_COLOR.sets("2H 3H 5H KH 7D 8D 9D JD AD 4C").size)
        assertEquals(5, FOUR_FACE_CARDS.sets("JS QH QC KD KS 10H AH").size)
        assertEquals(7, SIX_EVENS.sets("2S 4H 4C 6D 8S 10H 10C 3C").size)
        assertEquals(emptySet<String>(), KICKER.sets("7C 7H 7S 2C 2D KC KD") + JUMP_AHEAD.sets("7C 7H 7S 2C 2D KC KD"))
    }

    @Test
    fun fourOfAKindIsTwoPairs() {
        val goals = listOf(TWO_PAIR, THREE_PAIR, FULL_HOUSE)
        assertEquals(setOf(TWO_PAIR), of("8C 8D 8H 8S", goals = goals))
        assertEquals("with another pair", goals.toSet(), of("8C 8D 8H 8S KS KH", goals = goals))
        assertEquals("but three of a rank are only one", setOf(TWO_PAIR, FULL_HOUSE), of("8C 8D 8H KS KH", goals = goals))
        assertEquals("six with two decks are three", setOf(TWO_PAIR, THREE_PAIR), of("8C 8D 8H 8S 8S 8D", goals = goals))
    }
}

/** Seat a is to play, with its cards drawn. */
class KickbackTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** [goal] after so many others that it has finished, of a game with [goals] in it. */
    private fun on(goal: Goal, finished: Int = 0, lost: Set<Goal> = emptySet(), goals: List<Goal> = Goal.entries.take(TO_FINISH)): Progress {
        val others = goals - goal

        return Progress(others.take(finished) + goal + others.drop(finished).take(TO_FINISH - 1 - finished), finished, lost, left = others.drop(TO_FINISH - 1))
    }

    private fun game(vararg hands: String, progress: List<Progress> = hands.map { on(TWO_PAIR) }, stock: String = "2S 3S 4S 5C 6D 10C JS QC", pile: String = "9C", rules: Rules = Rules.DEFAULT) =
        Kickback.deal(hands.map(::cards), progress, cards(stock), cards(pile), rules).copy(draws = 0)

    private fun KickbackState.moves(seat: Seat = turn) = Kickback.legalMoves(this, seat)

    private fun KickbackState.making(move: Move) = Kickback.making(this, turn, move)

    private fun KickbackState.play(text: String, word: String = "Play set", to: PileId = lastSet) = Move.Play(hand(turn), table[hand(turn)].positionsOf(cards(text)), to, word = word)

    private fun KickbackState.playing(text: String) = making(play(text))

    private fun KickbackState.discarding(text: String) = cards(text).size.let { making(play(text, "Discard $it & end turn", to = discard)) }

    private fun KickbackState.drawing(from: PileId = deck) = making(moves().single { from in (it as Move.Say).at })

    private fun KickbackState.drawingUp(count: Int) = making(Move.Say("Draw $count & end turn"))

    /** What its player is told to do. */
    private fun KickbackState.asked() = Kickback.view(this, turn).ask

    /** Each set that the seat in turn may play. */
    private fun KickbackState.sets(): List<String> = moves().filterIsInstance<Move.Play>().filter { it.word == "Play set" }.map { play -> play.positions.joinToString(" ") { "${table[hand(turn)][it]}" } }

    private fun KickbackState.refusal(text: String) = Kickback.tries(this, turn).last().refusal(play(text))

    private fun KickbackState.assertTold(text: String, seat: Seat, sound: Sound? = null) = assertEquals(Notice(text, seat, sound), Kickback.notice(this, a))

    private fun KickbackState.facts(of: Seat) = Kickback.facts(this, a).filter { of in it.seats }.map { it.words }

    private fun KickbackState.goalsSeen(of: Seat, by: Seat) = Kickback.view(this, by).piles.single { it.id == goals(of) }

    @Test
    fun twoOrThreeGetNineCardsFromOneDeckAndMoreGetEightFromTwo() {
        fun dealt(rules: Rules) = (2..Kickback.usualMost).associateWith { start(it, rules = rules) }
        val dealt = dealt(Rules.DEFAULT)

        assertEquals(listOf(9, 9, 8, 8, 8, 8, 8), dealt.map { (players, state) -> seats(players).map { state.table[hand(it)].size }.distinct().single() })
        assertEquals(listOf(52, 52, 104, 104, 104, 104, 104), dealt.values.map { it.table.cards.size })
        assertTrue(dealt.values.all { it.table[discard].size == 1 })

        val more = dealt(Rules.DEFAULT.with(Kickback.decksOption, 3))
        assertEquals("a hand is as large from more decks", dealt.mapValues { it.value.table[hand(a)].size }, more.mapValues { it.value.table[hand(a)].size })
        assertEquals(setOf(156), more.values.map { it.table.cards.size }.toSet())
    }

    @Test
    fun anyoneMayStart() = assertEquals(seats(4).toSet(), (1L..40L).map { Kickback.start(4, Rules.DEFAULT, it).turn }.toSet())

    private fun start(players: Int, seed: Long = 1, rules: Rules = Rules.DEFAULT) = Kickback.start(players, rules.fitted(Kickback.options, players), seed)

    /** Every goal in it, those that everyone has to finish first. */
    private fun KickbackState.dealt() = progress[0].run { order + left }

    private fun KickbackState.making(seat: Seat, move: Move) = Kickback.making(this, seat, move)

    /** Picks the one [at] that place on offer, or puts it back. */
    private fun pick(seat: Seat, at: Int, row: Int = 0) = Move.PointAt(offer(seat, row), at)

    private fun KickbackState.isPicked(seat: Seat, move: Move.PointAt) = move.position in Kickback.view(this, seat).piles.single { it.id == move.pile }.tags

    /** What [seat] is told, and whether it can say that it is ready. */
    private fun KickbackState.toldToOrder(seat: Seat) = Kickback.view(this, seat).ask to (Kickback.ready in moves(seat))

    @Test
    fun sevenOfTheTwelveGoalsAreDealtAlikeForEveryoneOfWhichThreeAreShared() {
        val games = (2..Kickback.usualMost).associateWith { players -> List(60) { start(players, seed = it.toLong()) } }

        for (game in games.values.flatten()) {
            assertEquals(game.progress.first(), game.progress.distinct().single())
            assertEquals(3 to 4, game.shared.size to game.progress.first().left.size)
            assertEquals(game.shared, game.progress.first().order)
            assertEquals(7, game.dealt().distinct().size)
        }
        val seen = games.mapValues { (_, each) -> each.flatMap { it.dealt() }.toSet() }
        assertEquals("Kicker takes a third player", listOf(Goal.entries.toSet() - KICKER) + List(6) { Goal.entries.toSet() }, seen.values.toList())
    }

    /** As the lobby has them, where nobody picks more than there are to finish. */
    private val numbersOfGoals = Kickback.finishOption.choices.flatMap { finish -> Kickback.picksOption.choices.filter { it <= finish }.map { finish to it } }

    private val several = Rules.DEFAULT.with(Kickback.severalOption, true)
    private val toFinal = several.with(Kickback.toFinalOption, true)

    private fun rulesOf(finish: Int = TO_FINISH, picks: Int) = Rules.DEFAULT.with(Kickback.finishOption, finish).with(Kickback.picksOption, picks)

    @Test
    fun houseRulesSayHowManyGoalsThereAreAndHowManyOfThemEachPicks() {
        for ((finish, picks) in numbersOfGoals) for (players in 2..3) for (seed in 0L until 20L) {
            val start = start(players, seed, rulesOf(finish, picks))
            val said = "$finish to finish, $picks picked, $players players, seed $seed"
            assertEquals(said, listOf(finish - picks, picks * 2, finish + picks), listOf(start.shared.size, start.progress[0].left.size, start.dealt().distinct().size))
            assertEquals(said, finish, start.goalsSeen(b, by = a).pieces.size)
            assertEquals(said, picks * 2, start.moves(a).count { it is Move.PointAt })

            if (picks > 0) assertEquals(said, "Pick $picks more ${if (picks == 1) "goal" else "goals"}" to false, start.toldToOrder(a))
            val picked = (0 until picks).fold(start) { state, _ -> state.making(a, state.moves(a).filterIsInstance<Move.PointAt>().last { !state.isPicked(a, it) }) }
            assertEquals(said, finish, picked.goalsSeen(a, by = a).pieces.size)
            assertTrue("$said: they start out in an order that is allowed", Kickback.ready in picked.moves(a))
        }
    }

    @Test
    fun moreOnOfferThanFitInARowOfGoalsLieInTwo() {
        fun rows(finish: Int, picks: Int) = Kickback.view(start(3, rules = rulesOf(finish, picks)), a).piles.filter { it.label == "On offer" }.map { it.pieces.size }
        assertEquals(listOf(emptyList(), listOf(2), listOf(4), listOf(3, 3), listOf(4, 4)), (0..4).map { rows(finish = 5, picks = it) })
        assertEquals(listOf(listOf(3, 3), listOf(6), listOf(4, 4)), listOf(rows(finish = 3, picks = 3), rows(finish = 6, picks = 3), rows(finish = 7, picks = 4)))

        val start = start(3, rules = rulesOf(picks = 4))
        val picked = start.making(a, pick(a, 2, row = 1))
        assertTrue(start.progress[0].left[6] in picked.progress[0].order)
        assertEquals(start.shared, picked.making(a, pick(a, 2, row = 1)).progress[0].order)
    }

    @Test
    fun jumpAheadComesBeforeTheLastGoalOrTheLastTwoWhereOneSetCanGoOnToTheLast() {
        val goals = listOf(FLUSH, STRAIGHT, TWO_PAIR, FULL_HOUSE, THREE_PAIR, SIX_EVENS)
        fun allowed(finish: Int, rules: Rules) = (0 until finish).filter { at -> Progress(goals.take(at) + JUMP_AHEAD + goals.drop(at).take(finish - 1 - at)).whyNotReady(rules.with(Kickback.finishOption, finish)) == null }

        for (rules in listOf(Rules.DEFAULT, several, Rules.DEFAULT.with(Kickback.toFinalOption, true))) assertEquals(listOf(listOf(0, 1), listOf(0, 1, 2), listOf(0, 1, 2, 3, 4, 5)), listOf(3, 4, 7).map { allowed(it, rules) })
        assertEquals(listOf(listOf(0), listOf(0, 1), listOf(0, 1, 2, 3, 4)), listOf(3, 4, 7).map { allowed(it, toFinal) })
    }

    @Test
    fun aGameOfFewerGoalsEndsWithTheLastOfThem() {
        val two = Progress(listOf(FLUSH, STRAIGHT, TWO_PAIR), finished = 2)
        val state = game("7H 7S 9H 9S", "2H", progress = listOf(two, two), rules = Rules.DEFAULT.with(Kickback.finishOption, 3))

        assertEquals(null, Kickback.outcome(state))
        assertEquals(listOf(setOf(a), setOf(b)), Kickback.outcome(state.playing("7H 7S 9H 9S"))?.places)
    }

    @Test
    fun thePicturesInHowToPlayHaveAsManyGoalsAsAreToBeFinished() {
        for ((finish, picks) in numbersOfGoals) for (several in listOf(false, true)) {
            val lanes = Kickback.howToPlay(rulesOf(finish, picks).with(Kickback.severalOption, several)).mapNotNull { it.shows }.flatMap { it.scenes }.flatMap { it.table.piles }.filter { it.label == "Goals" }

            assertTrue("$finish to finish, $picks picked", lanes.isNotEmpty())
            for (lane in lanes) assertTrue("$finish to finish, $picks picked: $lane", lane.pieces.size == finish && lane.pieces.distinct() == lane.pieces && lane.glow.keys.all { it in lane.pieces.indices })
        }
    }

    @Test
    fun eachPicksTwoOfThoseOnOfferAndMayPutThemBack() {
        val start = start(3)
        val offered = start.progress[1].left
        assertEquals("Pick 2 more goals" to false, start.toldToOrder(b))
        assertEquals("nothing is put in order yet", List(4) { pick(b, it) }, start.moves(b))

        val one = start.making(b, pick(b, 1))
        assertEquals("Pick 1 more goal" to false, one.toldToOrder(b))
        assertEquals("one more, or none", List(4) { pick(b, it) }, one.moves(b))
        assertEquals(start.progress[1], one.making(b, pick(b, 1)).progress[1].run { copy(left = left.sorted()) })

        val both = one.making(b, pick(b, 0))
        assertEquals((start.shared + offered.take(2)).toSet(), both.progress[1].order.toSet())
        assertEquals(start.progress[0], both.progress[0])
    }

    @Test
    fun picksGoInAmongTheSharedGoalsInAnOrderThatIsAllowed() {
        fun picking(shared: List<Goal>, vararg picks: Goal) = picks.fold(Progress(shared, left = picks.toList())) { so, goal -> so.toggling(goal, rulesOf(shared.size + picks.size, picks.size)) }.order

        assertEquals(listOf(TWO_PAIR, FLUSH, STRAIGHT, FULL_HOUSE, THREE_PAIR), picking(listOf(FLUSH, FULL_HOUSE, THREE_PAIR), TWO_PAIR, STRAIGHT))
        assertEquals("they follow each other once there are no more shared ones", listOf(TWO_PAIR, FLUSH, STRAIGHT, SIX_EVENS), picking(listOf(FLUSH), TWO_PAIR, STRAIGHT, SIX_EVENS))
        assertEquals("Kicker can't be first", listOf(FLUSH, STRAIGHT, FULL_HOUSE, THREE_PAIR, KICKER), picking(listOf(FLUSH, FULL_HOUSE, THREE_PAIR), KICKER, STRAIGHT))
        assertEquals("nor Jump Ahead last", listOf(JUMP_AHEAD, TWO_PAIR, FLUSH, STRAIGHT, FULL_HOUSE), picking(listOf(FLUSH, FULL_HOUSE, JUMP_AHEAD), TWO_PAIR, STRAIGHT))
    }

    @Test
    fun whoeverHasPickedEnoughMayGoOverTheirPicksAgain() {
        val both = start(3).making(b, pick(b, 0)).making(b, pick(b, 2)).making(b, Move.Swap(goals(b), 0, goals(b), 4))
        val again = both.making(b, changePicks)

        assertEquals("there is no room for the others", listOf(pick(b, 0), pick(b, 2), keepPicks), again.moves(b))
        assertEquals("Put one back to pick another" to false, again.toldToOrder(b))
        assertEquals("they are in order as before", both, again.making(b, keepPicks))

        val fewer = again.making(b, pick(b, 0))
        assertEquals("Pick 1 more goal", fewer.toldToOrder(b).first)
        assertEquals("the last pick is enough", true, fewer.making(b, pick(b, 1)).toldToOrder(b).second)
        assertFalse("nobody goes over what they never picked", changePicks in start(3, rules = rulesOf(picks = 0)).moves(b))
    }

    @Test
    fun theGoalsOfSeveralOthersLieAtTheirSeatsToGoAlongWithThem() {
        for (state in listOf(start(3), game("7H", "8H", "9H"))) {
            assertEquals(listOf(PilePlace.AtSeat, PilePlace.AtSeat), listOf(b, c).map { state.goalsSeen(it, by = a).place })
        }
        assertEquals("one other's are as large as one's own", PilePlace.InMiddle, start(2).goalsSeen(b, by = a).place)
    }

    @Test
    fun goalsArePickedFirstAndOnlyThenPutInOrderAllAlike() {
        fun KickbackState.rows() = Kickback.view(this, b).piles.filter { it.id.seat == b && it.deck == Deck.GOALS && it.pieces.isNotEmpty() }
        val start = start(3)
        assertEquals(listOf(goals(b) to "Everyone does these", offer(b) to "Pick 2 of these"), start.rows().map { it.id to it.heading })
        assertTrue("there is no order yet", start.rows().none { it.isNumbered })

        val one = start.making(b, pick(b, 2))
        assertEquals("they all stay where they are", start.rows().map { it.pieces }, one.rows().map { it.pieces })
        assertEquals(mapOf(2 to "✓"), one.rows().last().tags.mapValues { it.value.text })

        val both = one.making(b, pick(b, 0))
        val row = both.rows().single()
        assertEquals(Triple(goals(b), "Drag them into your order", true), Triple(row.id, row.heading, row.isNumbered))
        assertEquals("nothing tells a required one from a pick", emptyMap<Int, Tag>(), row.tags)
        assertEquals("any may swap with any other", 10, both.moves(b).count { it is Move.Swap })
        assertEquals("nobody else is told", "" to false, both.goalsSeen(b, by = a).run { heading to isNumbered })
        assertEquals("there is no more to do", "", both.making(b, ready).rows().single().heading)

        assertEquals("with no picks there is nothing else", listOf(goals(b)), start(3, rules = rulesOf(picks = 0)).rows().map { it.id })
        assertEquals("nor with nothing shared", listOf(offer(b, 0), offer(b, 1)), start(3, rules = rulesOf(finish = 3, picks = 3)).rows().map { it.id })
        assertEquals("Everyone does this one", start(3, rules = rulesOf(finish = 3, picks = 2)).rows().first().heading)
    }

    @Test
    fun nobodyIsReadyWithKickerFirstOrJumpAheadLast() {
        val goals = listOf(KICKER, FLUSH, STRAIGHT, TWO_PAIR, JUMP_AHEAD)
        val start = start(3).run { copy(progress = progress.with(a, Progress(goals)), shared = goals) }
        fun swapping(one: Int, other: Int) = Move.Swap(goals(a), one, goals(a), other)

        assertEquals("Kicker can't be your first goal" to false, start.toldToOrder(a))
        val second = start.making(a, swapping(0, 1))
        assertEquals("Jump Ahead can't be your final goal" to false, second.toldToOrder(a))
        val fourth = second.making(a, swapping(3, 4))
        assertEquals(listOf("Drag them into your order" to true, "Jump Ahead can't be one of your last two" to false), listOf(fourth, fourth.copy(rules = toFinal)).map { it.toldToOrder(a) })
        assertEquals("either may be at the other end", "Drag them into your order" to true, start.making(a, swapping(0, 4)).toldToOrder(a))
    }

    @Test
    fun everyonePutsTheirGoalsInOrderUnseenUntilAllAreReady() {
        val start = start(3, rules = rulesOf(picks = 0)).run { copy(progress = List(3) { Progress() }, shared = Progress().order) }
        val swapped = start.making(b, Move.Swap(goals(b), 0, goals(b), 4))
        assertEquals(listOf(FULL_HOUSE, THREE_OF_A_KIND, STRAIGHT, FLUSH, TWO_PAIR), swapped.progress[1].order)
        assertEquals(List(5) { null } to swapped.progress[1].order.map { PrintedCard(it.card(LONG)) }, swapped.goalsSeen(b, by = a).pieces to swapped.goalsSeen(b, by = b).pieces)

        val two = listOf(b, a).fold(swapped) { state, seat -> state.making(seat, ready) }
        assertEquals(listOf("Ready"), two.facts(of = b))
        assertTrue(two.moves(b).isEmpty())
        assertTrue(two.goalsSeen(b, by = c).pieces.all { it == null })

        val all = two.making(c, ready)
        assertTrue(all.goalsSeen(b, by = c).pieces.none { it == null })
        all.assertTold("starts", all.turn)
        assertEquals(listOf(all.turn), seats(3).filter { all.moves(it).isNotEmpty() })
    }

    @Test
    fun theDeckAndTheDiscardsComeOutOnceEveryoneIsReady() {
        val ordering = start(2)
        val all = ordering.copy(ready = seats(2).toSet())
        fun KickbackState.shared() = Kickback.view(this, a).piles.map { it.id }.filter { it.seat == null }

        assertEquals(emptyList<PileId>() to listOf(deck, discard, lastSet, spent), ordering.shared() to all.shared())
    }

    @Test
    fun everyGoalSaysWhatItsPictureDoesNot() {
        val notes = Kickback.notes(Rules.DEFAULT)

        assertEquals(Goal.entries.map { it.card(LONG) }.toSet(), notes.keys)
        assertEquals(listOf("Any mix of J, Q and K.", "Aces don't count."), notes[FOUR_FACE_CARDS.card(LONG)])
        assertEquals("Any four cards of the same suit.", Kickback.notes(Rules.DEFAULT.with(Kickback.shortOption, true)).getValue(FLUSH.card(SHORT)).single())
        assertEquals(listOf("This can't be your final goal.", "This can't be one of your last two goals."), listOf(several, toFinal).map { Kickback.notes(it).getValue(JUMP_AHEAD.card(LONG)).last() })
    }

    @Test
    fun nobodySeesHowManyGoalsAnotherHasPickedNorWhichWereLeft() {
        val start = start(3)
        val picked = start.making(b, pick(b, 0))

        assertEquals(listOf(5, 5), listOf(start, picked).map { it.goalsSeen(b, by = a).pieces.size })
        assertTrue(Kickback.view(picked, a).piles.none { it.id == offer(b) })
        assertEquals(Kickback.view(start, a), Kickback.view(picked, a))
    }

    @Test
    fun aTurnStartsWithTwoCardsEachFromTheDeckOrTheDiscards() {
        val start = game("5H", "6H", pile = "9C 10D").copy(draws = 2)
        assertEquals(listOf(Move.Say("Take 10♦", at = listOf(discard)), Move.Say("Draw", at = listOf(deck))), start.moves())
        assertTrue(start.moves(b).isEmpty())

        val taken = start.drawing(discard)
        taken.assertTold("takes the 10♦", a)
        assertEquals(cards("5H 10D") to 1, taken.table[hand(a)] to taken.draws)
        assertEquals(cards("5H 9C 10D"), taken.drawing(discard).table[hand(a)])
        taken.drawing().run { assertEquals(cards("5H 10D QC").toSet() to 0, table[hand(a)].toSet() to draws) }
    }

    @Test
    fun aTapIsHeldBackBeforeTheFirstDrawAndNotBeforeTheNext() {
        fun KickbackState.holds() = Kickback.view(this, a).holdsTaps
        val start = game("5H 6H 7H 8S 10D JD QD KD AS", "6H").copy(draws = 2)
        assertEquals("then there is a hand to play from", listOf(true, false, true), listOf(start, start.drawing(), start.drawing().drawing()).map { it.holds() })
        assertTrue("another card is on the discards", game("5H", "6H", pile = "9C 10D").copy(draws = 2).drawing(discard).holds())

        assertTrue("while goals are put in order", Kickback.view(Kickback.start(2, Rules.DEFAULT, 1), a).holdsTaps)
    }

    @Test
    fun inTheFirstRoundTheSecondPlayerDrawsThreeAndTheRestFour() {
        fun draws(players: Int) = Kickback.start(players, Rules.DEFAULT, seed = 1).run { copy(ready = seats(players).toSet(), draws = 0) }
            .let { start -> generateSequence(start) { it.copy(draws = 0).making(endTurn) } }.drop(1).take(players + 1).map { it.draws }.toList()

        assertEquals(listOf(3, 2, 2), draws(2))
        assertEquals(listOf(3, 4, 4, 4, 4, 2, 2), draws(6))
    }

    @Test
    fun aPlayerIsToldHowManyToDrawAndWhy() {
        val start = Kickback.start(4, Rules.DEFAULT, seed = 1).run { copy(ready = seats(4).toSet(), draws = 2) }
        val round = generateSequence(start) { it.copy(draws = 0).making(endTurn) }
        assertEquals(listOf("Draw 2 cards", "Draw 3 cards", "Draw 4 cards", "Draw 4 cards", "Draw 2 cards"), round.take(5).map { it.asked() }.toList())
        assertEquals(listOf(null, "+1 for going second", "+2 for going third", "+2 for going fourth", null), round.take(5).map { it.facts(of = it.turn).getOrNull(1) }.toList())

        val hitter = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D QS 4D", "6H 5S 4S 3C 2D JD QD KS AS", progress = listOf(on(TWO_PAIR), on(TWO_PAIR, finished = 1))).playing("8S 8D KH KC")
        assertEquals(listOf("Goals 1", "Draws 4 next turn"), hitter.facts(of = a))
        val next = hitter.making(endTurn).copy(draws = 0).making(endTurn)
        assertEquals(listOf("Draw 4 cards", "Draw 3 more"), listOf(next, next.drawing()).map { it.asked() })
        assertEquals("for as long as they draw", List(4) { "+2 for knocking back" } + null, generateSequence(next) { it.drawing() }.take(5).map { it.facts(of = a).getOrNull(1) }.toList())
    }

    @Test
    fun aHandGoesBackToItsSizeByDiscardsAllAtOnce() {
        val full = game("5H 6H 7H 8S 10D JD QD KD AS 2C 3D", "6H")
        val discarding = full.moves().single() as Move.Play
        assertEquals(listOf(2, 2, "Discard 2 & end turn"), listOf(discarding.least, discarding.most, discarding.word))
        assertEquals("Play or discard 2", full.asked())

        val done = full.discarding("5H 6H")
        done.assertTold("discards 2 cards", a)
        assertEquals(b to cards("9C 5H 6H"), done.turn to done.table[discard])
        game("5H 6H 7H 8S 10D JD QD KD AS 2C", "6H").discarding("2C").assertTold("discards the 2♣", a)
    }

    @Test
    fun aHandGoesBackToItsSizeByCardsFromTheDeckAloneAllAtOnce() {
        val whole = game("5H 6H 7H 8S 10D 10C 10S KD KC AS 2C 3D", "6H", progress = listOf(on(THREE_OF_A_KIND), on(TWO_PAIR))).playing("10D 10C 10S")
        assertEquals(listOf(endTurn) to "Play or end your turn", whole.moves() to whole.asked())

        val lower = game("5H 6H 7H 8S 10D 10C 10S KD AS 2C", "6H", progress = listOf(on(THREE_OF_A_KIND), on(TWO_PAIR))).playing("10D 10C 10S")
        assertEquals(listOf(Move.Say("Draw 2 & end turn")) to "Play or draw 2", lower.moves() to lower.asked())

        val done = lower.drawingUp(2)
        done.assertTold("draws 2 cards", a)
        assertEquals(b to cards("2C 5H 6H 7H 8S JS QC KD AS"), done.turn to done.table[hand(a)])
    }

    @Test
    fun aDeckThatRunsOutOnTheWayIsMadeAnew() {
        val short = game("5H 6H 7H 8S 10D 10C 10S KD AS 2C", "6H", progress = listOf(on(THREE_OF_A_KIND), on(TWO_PAIR)), stock = "QC", pile = "2S 3S 9C").playing("10D 10C 10S")
        val done = short.drawingUp(2)

        assertEquals(listOf(9, 4, 1, 0), listOf(hand(a), deck, discard, lastSet).map { done.table[it].size })
    }

    @Test
    fun aHandThatIsAllPlayedIsOnlyDrawnBackUp() {
        val empty = game("7C 7H 7S 2C 2D", "6H", progress = listOf(on(FULL_HOUSE), on(TWO_PAIR))).playing("7C 7H 7S 2C 2D")

        assertEquals(listOf(Move.Say("Draw 9 & end turn")), empty.moves())
        assertEquals(emptyList<Move>(), Kickback.tries(empty, a).map { it.move })
    }

    @Test
    fun aPlayerSeesHowManyCardsTheyHave() {
        val hands = Kickback.view(game("5H 6H", "6H"), a).piles.filter { it.id.name == "hand" }

        assertEquals("the table counts what lies face down", listOf(true, false), hands.map { it.tellsSize })
    }

    @Test
    fun aSetThatIsTheCurrentGoalFinishesIt() {
        val done = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H").playing("8S 8D KH KC")

        done.assertTold("finishes two pair", a, Sound.CHEER)
        assertEquals(listOf(1, 0), done.progress.map { it.finished })
        assertEquals(cards("8S 8D KH KC") to cards("9C"), done.table[lastSet] to done.table[discard])
        assertEquals(listOf("Goals 1"), done.facts(of = a))
    }

    @Test
    fun aFinishedGoalKnocksBackEveryoneElseWhoseCurrentGoalItIs() {
        val before = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H", "6D", progress = listOf(on(TWO_PAIR), on(TWO_PAIR, finished = 2), on(FLUSH, finished = 2)))
        val after = before.playing("8S 8D KH KC")

        after.assertTold("finishes two pair and knocks back {1}!", a, Sound.BUST)
        assertEquals(listOf(1, 1, 2), after.progress.map { it.finished })
        assertEquals(before.progress[1].order[1], after.progress[1].current)
        assertEquals(listOf("Goals 1", "Draws 4 next turn"), after.facts(of = a))

        val next = after.copy(turn = c, draws = 1).drawing()
        assertEquals("the goal it lost, and the one just done", listOf(mapOf(1 to Glow.THREATENED), mapOf(0 to Glow.WON)), listOf(b, a).map { after.goalsSeen(of = it, by = a).glow })
        assertEquals("until the next draw", listOf(emptyMap<Int, Glow>(), emptyMap()), listOf(b, a).map { next.goalsSeen(of = it, by = a).glow })
    }

    @Test
    fun aSetThatIsNotTheCurrentGoalIsPlayedOnlyToKnockSomeoneBack() {
        fun state(theirs: Progress) = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H", progress = listOf(on(FLUSH), theirs))

        val hit = state(on(TWO_PAIR, finished = 1)).playing("8S 8D KH KC")
        hit.assertTold("knocks back {1} with two pair!", a, Sound.BUST)
        assertEquals(listOf(0, 0), hit.progress.map { it.finished })

        val whySafe = mapOf(
            on(FLUSH, finished = 1) to "Nobody is on two pair",
            on(TWO_PAIR) to "{1} is on two pair, but has no goal to lose",
            on(TWO_PAIR, finished = 1, lost = setOf(THREE_OF_A_KIND)) to "{1} is on two pair, but their last goal is locked",
        )
        for ((safe, why) in whySafe) {
            assertTrue("$safe", state(safe).sets().isEmpty())
            assertEquals(why, state(safe).refusal("8S 8D KH KC"))
        }
        assertEquals("That's not a set for any of the goals", state(on(FLUSH)).refusal("8S 8D KH"))
        assertEquals("A straight takes 5 cards", state(on(FLUSH)).refusal("5H 6C 7S 8D"))
    }

    @Test
    fun aSetThatSeveralAreOnIsRefusedWithWhatKeepsThemAllSafe() {
        val locked = on(TWO_PAIR, finished = 1, lost = setOf(THREE_OF_A_KIND))
        fun refused(vararg theirs: Progress) = game("8S 8D KH KC 5H 6C 7S 10D JC 2C", "6H", "7H", progress = listOf(on(FLUSH), *theirs)).refusal("8S 8D KH KC")

        assertEquals("{1} and {2} are on two pair, but their last goals are locked", refused(locked, locked))
        assertEquals("{1} and {2} are on two pair, but have no goals to lose", refused(on(TWO_PAIR), on(TWO_PAIR)))
        assertEquals("{1} and {2} are on two pair, but none of them can lose a goal", refused(locked, on(TWO_PAIR)))
    }

    @Test
    fun anyCardsCanBeTriedEvenWhereMovesAreShown() {
        val state = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H", progress = listOf(on(FLUSH), on(STRAIGHT)))

        assertEquals(listOf(11), Kickback.tries(state, a).filter { it.always }.map { (it.move as Move.Play).most })
    }

    @Test
    fun aHouseRuleHasStraightsAndFlushesOfFour() {
        val state = game("5H 6C 7S 8D 9H 2C 2D KS KC QS JD", "6H", progress = listOf(on(STRAIGHT), on(FLUSH)), rules = Rules.DEFAULT.with(Kickback.shortOption, true))

        assertEquals(1, state.playing("6C 7S 8D 9H").progress[0].finished)
        assertEquals("A straight takes 4 cards", state.refusal("5H 6C 7S 8D 9H"))
        assertEquals("A flush takes 4 cards", game("7H 7H 9H 9H KH", "6H", progress = listOf(on(STRAIGHT), on(STRAIGHT)), rules = state.rules).refusal("7H 7H 9H 9H KH"))
        assertEquals(PrintedCard(STRAIGHT.card(SHORT)), state.goalsSeen(of = a, by = a).pieces.first())
    }

    @Test
    fun aStraightInOneSuitKnocksBackThoseOnEither() {
        val state = game("5H 6H 7H 8H 9H 10D JC 2C 3D QS AS", "6H", "6D", progress = listOf(on(STRAIGHT), on(FLUSH, finished = 1), on(STRAIGHT, finished = 1)))

        assertEquals(listOf(1, 0, 0), state.playing("5H 6H 7H 8H 9H").progress.map { it.finished })
    }

    @Test
    fun aFullHouseIsTwoPairAndThreeOfAKindTooButFinishesOnlyOneGoal() {
        val house = "7C 7H 7S 2C 2D"
        fun state(mine: Progress, vararg theirs: Progress) = game("$house 5H 6H 8D 10D JC QS", *Array(theirs.size) { "6H" }, progress = listOf(mine, *theirs))

        for (goal in listOf(TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE)) {
            val after = state(on(goal), on(TWO_PAIR, finished = 1), on(THREE_OF_A_KIND, finished = 1), on(FULL_HOUSE, finished = 1), on(FLUSH, finished = 1)).playing(house)
            assertEquals("$goal", listOf(1, 0, 0, 0, 1), after.progress.map { it.finished })
            assertEquals("once for the set", 2, after.extra[0])
        }

        state(on(STRAIGHT), on(THREE_OF_A_KIND, finished = 1), on(FULL_HOUSE, finished = 1)).playing(house).assertTold("knocks back {1} and {2} with a full house!", a, Sound.BUST)
        assertEquals("Nobody is on a full house", state(on(STRAIGHT), on(FLUSH)).refusal(house))
    }

    @Test
    fun aSetHasToBeAllOfAGoalThatItFinishesOrKnocksSomeoneBackOn() {
        val pairs = "8S 8D KH KC 2C 2D"
        val dealt = listOf(TWO_PAIR, THREE_PAIR, THREE_OF_A_KIND, FULL_HOUSE, STRAIGHT)
        fun state(vararg progress: Progress, rules: Rules = Rules.DEFAULT) = game("$pairs 7H 7C 7S 10D JC", *Array(progress.size - 1) { "6H" }, progress = progress.toList(), rules = rules)
        fun KickbackState.isPlayed(text: String) = play(text) in moves()

        val mine = state(on(TWO_PAIR, goals = dealt), on(THREE_PAIR, goals = dealt))
        assertEquals("Play just two pair, not three pair", mine.refusal(pairs))
        assertEquals(listOf(false, true), listOf(pairs, "8S 8D KH KC").map { mine.isPlayed(it) })
        assertEquals("Play just three of a kind, not a full house", state(on(STRAIGHT, goals = dealt), on(THREE_OF_A_KIND, finished = 1, goals = dealt)).refusal("7H 7C 7S 2C 2D"))
        assertTrue("where someone can be knocked back on it", state(on(TWO_PAIR, goals = dealt), on(THREE_PAIR, finished = 1, goals = dealt)).isPlayed(pairs))

        fun going(vararg order: Goal) = state(Progress(order.toList()), Progress(order.toList()), rules = several)
        assertTrue(going(TWO_PAIR, THREE_PAIR, FLUSH, STRAIGHT, FULL_HOUSE).isPlayed(pairs))
        assertTrue("with another between them", !going(TWO_PAIR, FLUSH, THREE_PAIR, STRAIGHT, FULL_HOUSE).isPlayed(pairs))
    }

    @Test
    fun aHouseRuleHasASetFinishAsManyGoalsInARowAsItHasInIt() {
        fun after(held: String, played: String, order: List<Goal>, rules: Rules = several) =
            game(held, "6H", progress = listOf(Progress(order), on(FULL_HOUSE, finished = 1)), rules = rules).playing(played)

        val flush = "5H 6H 7H 8H 9H"
        val held = "$flush 10D JC 2C 3D QS AS"
        val both = after(held, flush, listOf(FLUSH, STRAIGHT, TWO_PAIR, FULL_HOUSE, THREE_OF_A_KIND))
        assertEquals(2 to TWO_PAIR, both.progress[0].finished to both.progress[0].current)
        both.assertTold("finishes a flush and a straight", a, Sound.CHEER)

        assertEquals("not by default", 1, after(held, flush, listOf(FLUSH, STRAIGHT, TWO_PAIR, FULL_HOUSE, THREE_OF_A_KIND), Rules.DEFAULT).progress[0].finished)
        assertEquals("with another between them", 1, after(held, flush, listOf(FLUSH, TWO_PAIR, STRAIGHT, FULL_HOUSE, THREE_OF_A_KIND)).progress[0].finished)

        val house = "7C 7H 7S 2C 2D"
        val three = after("$house 5H 6H 8D 10D JC QS", house, listOf(FULL_HOUSE, THREE_OF_A_KIND, TWO_PAIR, FLUSH, STRAIGHT))
        assertEquals(3, three.progress[0].finished)
        three.assertTold("finishes a full house, three of a kind and two pair and knocks back {1}!", a, Sound.BUST)
    }

    @Test
    fun aHouseRuleHasASetKnockSomeoneBackForAsLongAsTheGoalTheyFallBackToIsInIt() {
        val house = "7C 7H 7S 2C 2D"
        fun state(vararg theirs: Goal, finished: Int, lost: Set<Goal> = emptySet(), several: Boolean = true) =
            game("$house 5H 6H 8D 10D JC QS", "6H", progress = listOf(on(FLUSH), Progress(theirs.toList(), finished, lost)), rules = Rules.DEFAULT.with(Kickback.severalOption, several))

        val twice = state(TWO_PAIR, FULL_HOUSE, THREE_OF_A_KIND, FLUSH, STRAIGHT, finished = 2).playing(house)
        twice.assertTold("knocks back {1} twice with a full house!", a, Sound.BUST)
        assertEquals(0, twice.progress[1].finished)
        val seen = twice.goalsSeen(of = b, by = a)
        assertEquals("both that they lost, clearly", mapOf(0 to Glow.THREATENED, 1 to Glow.THREATENED) to setOf(2, 3, 4), seen.glow to seen.faded)
        assertEquals("as many extra cards as for one", listOf(2, 0), twice.extra)

        val thrice = state(FLUSH, TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE, STRAIGHT, finished = 3).playing(house)
        thrice.assertTold("knocks back {1} 3 times with a full house!", a, Sound.BUST)
        assertEquals(0, thrice.progress[1].finished)

        assertEquals("with another between them", 2, state(FLUSH, TWO_PAIR, STRAIGHT, FULL_HOUSE, THREE_OF_A_KIND, finished = 3).playing(house).progress[1].finished)
        assertEquals("a locked goal stays", 1, state(TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE, FLUSH, STRAIGHT, finished = 2, lost = setOf(TWO_PAIR)).playing(house).progress[1].finished)
        assertEquals("not by default", 1, state(TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE, FLUSH, STRAIGHT, finished = 2, several = false).playing(house).progress[1].finished)
    }

    @Test
    fun aSetTakesEffectAGoalAtATimeItsPlayersFirst() {
        val house = "7C 7H 7S 2C 2D"
        val state = game(
            "$house 5H 6H 8D 10D JC QS", "6H", "6D", rules = several,
            progress = listOf(Progress(listOf(FULL_HOUSE, THREE_OF_A_KIND, FLUSH, STRAIGHT, TWO_PAIR)), Progress(listOf(TWO_PAIR, FULL_HOUSE, THREE_OF_A_KIND, FLUSH, STRAIGHT), 2), Progress(listOf(FLUSH, TWO_PAIR, STRAIGHT, FULL_HOUSE, THREE_OF_A_KIND), 1)),
        )
        val steps = generateSequence(Kickback.play(state, a, state.play(house))) { Kickback.onward(it) }.toList()

        val finishes = "finishes a full house and three of a kind"
        val told = listOf(
            Notice("plays a full house", a), Notice("finishes a full house", a, Sound.CHEER), Notice(finishes, a, Sound.CHEER),
            Notice("$finishes and knocks back {1}!", a, Sound.BUST), Notice("$finishes and knocks back {1} twice!", a, Sound.BUST), Notice("$finishes and knocks back {1} twice and {2}!", a, Sound.BUST),
        )
        assertEquals("only the last is kept", told.dropLast(1).map { it.copy(isPassing = true) } + told.last(), steps.map { it.notice })
        assertEquals(listOf(listOf(0, 2, 1), listOf(1, 2, 1), listOf(2, 2, 1), listOf(2, 1, 1), listOf(2, 0, 1), listOf(2, 0, 0)), steps.map { step -> step.progress.map { it.finished } })
        assertEquals("once for the set", listOf(0, 0, 0, 2, 2, 2), steps.map { it.extra[0] })

        val meanwhile = steps.dropLast(1)
        assertTrue("nobody plays on until then", meanwhile.all { step -> seats(3).all { step.moves(it).isEmpty() } && step.asked().isEmpty() })
        assertTrue("it is still their turn", meanwhile.all { Kickback.waitingOn(it, emptySet()) == setOf(a) })
    }

    @Test
    fun whatEndsTheTurnOfASetLeavesItTheLastMoveToSeeAgain() {
        val house = "7C 7H 7S 2C 2D"
        val rest = listOf("3H", "4H", "5H", "6S", "8D", "9D", "10D", "JC", "QS", "KS")

        for (kept in listOf(10, 9, 5)) {
            val held = game("$house ${rest.take(kept).joinToString(" ")}", "6H", progress = listOf(on(FULL_HOUSE), on(TWO_PAIR)))
            val played = held.playing(house)
            fun KickbackState.isPassing(end: Move) = Kickback.choices(this, a).single { it.move == end }.isPassing

            assertEquals("after a set, with $kept cards left", true, played.isPassing(played.moves().first()))
            assertEquals("with no set, with ${kept + 5} cards", false, held.isPassing(held.moves().first()))
        }
    }

    @Test
    fun manyGoalsGoByQuicker() {
        fun paused(goals: Int) = List(goals) { Kickback.pause(game("5H", "6H").copy(effects = Effects(a, FLUSH, List(goals) { b }, done = it))) }

        assertEquals("a moment each", List(5) { 700.milliseconds }, paused(5))
        assertEquals("no longer for all of them", List(10) { 350.milliseconds }, paused(10))
    }

    /** A game of [dealt], where seat a is on [mine] and the others are on [theirs], all of them with one goal finished. */
    private fun gameOf(held: String, mine: Goal, vararg theirs: Goal, dealt: List<Goal>) =
        game(held, *Array(theirs.size) { "6H" }, progress = (listOf(mine) + theirs).map { on(it, finished = 1, goals = dealt) })

    private val dealt = listOf(FLUSH, KICKER, THREE_OF_A_KIND, FULL_HOUSE, JUMP_AHEAD, TWO_PAIR, STRAIGHT)
    private val twoPair = "8S 8D KH KC"
    private val straight = "5H 6C 7D 8S 9H"
    private val spare = " 2C 3D JC QS AS 4D"

    @Test
    fun kickerIsFinishedByWhatAnotherPlayerIsOnThoughTheyHaveNothingToLose() {
        val dealt = listOf(FLUSH, FULL_HOUSE, THREE_OF_A_KIND, SUITED_21, KICKER, TWO_PAIR, STRAIGHT)
        val state = gameOf(twoPair + spare, KICKER, TWO_PAIR, STRAIGHT, dealt = dealt)

        val hit = state.playing(twoPair)
        assertEquals(listOf(2, 0, 1), hit.progress.map { it.finished })
        hit.assertTold("finishes Kicker with two pair and knocks back {1}!", a, Sound.BUST)

        val safe = state.copy(progress = state.progress.with(b, on(TWO_PAIR, goals = dealt))).playing(twoPair)
        safe.assertTold("finishes Kicker with two pair", a, Sound.CHEER)

        val none = state.copy(progress = state.progress.with(b, on(FLUSH, finished = 1, goals = dealt)))
        assertTrue(none.sets().isEmpty())
        assertEquals("nobody picked it either", "Two pair isn't a goal in this game", none.refusal(twoPair))
    }

    @Test
    fun whoeverIsOnJumpAheadIsOnTheirLastGoalForKickerUnlessThatIsKicker() {
        val dealt = listOf(TWO_PAIR, FLUSH, KICKER, JUMP_AHEAD, STRAIGHT, THREE_OF_A_KIND, FULL_HOUSE)
        val jumping = Progress(listOf(FLUSH, JUMP_AHEAD, KICKER, THREE_OF_A_KIND, TWO_PAIR), 1, left = listOf(STRAIGHT, FULL_HOUSE))
        val toKicker = jumping.swapped(2, 4)
        fun sets(theirs: Progress) = gameOf(twoPair + spare, KICKER, KICKER, FLUSH, dealt = dealt).run { copy(progress = progress.with(b, theirs)) }.sets()

        assertEquals(listOf("8♠ 8♦ K♥ K♣"), sets(jumping))
        assertEquals("then only the flush will do", emptyList<String>(), sets(toKicker))
    }

    @Test
    fun anySetOfTheGameFinishesKickerWhereNobodyElseIsOnOne() {
        val dealt = listOf(TWO_PAIR, FLUSH, KICKER, JUMP_AHEAD, FOUR_FACE_CARDS, THREE_OF_A_KIND, FULL_HOUSE)
        val toKicker = Progress(listOf(FLUSH, JUMP_AHEAD, THREE_OF_A_KIND, TWO_PAIR, KICKER), 1, left = listOf(FOUR_FACE_CARDS, FULL_HOUSE))
        val state = gameOf("$twoPair JC QS 2C 3D 5D 7H 9S", KICKER, KICKER, KICKER, dealt = dealt).run { copy(progress = progress.with(c, toKicker)) }

        assertEquals(setOf("8♠ 8♦ K♥ K♣", "K♥ K♣ J♣ Q♠"), state.sets().toSet())
        assertEquals("Any goal finishes Kicker", Kickback.view(state, a).ask)
        assertEquals("they were on Kicker, and could have finished it too", listOf(2, 0, 0), state.playing(twoPair).progress.map { it.finished })
        assertEquals("not a set of this game", "A straight isn't a goal in this game", gameOf(straight + spare, KICKER, KICKER, dealt = dealt).refusal(straight))
    }

    @Test
    fun aGoalOnOfferThatNobodyPickedNeverFinishesKicker() {
        val dealt = listOf(TWO_PAIR, FLUSH, KICKER, JUMP_AHEAD, FOUR_FACE_CARDS, THREE_OF_A_KIND, FULL_HOUSE)
        val unpicked = gameOf("8S 8D 8H KH KC 2C 3D 5D 7H 9S AS", KICKER, KICKER, KICKER, dealt = dealt)
        val picked = unpicked.run { copy(progress = progress.with(c, Progress(listOf(FLUSH, THREE_OF_A_KIND, TWO_PAIR, FOUR_FACE_CARDS, KICKER), 4, left = listOf(JUMP_AHEAD, FULL_HOUSE)))) }
        val pairs = setOf("8♠ 8♦ K♥ K♣", "8♠ 8♥ K♥ K♣", "8♦ 8♥ K♥ K♣")

        assertEquals(pairs, unpicked.sets().toSet())
        assertEquals("Three of a kind isn't a goal in this game", unpicked.refusal("8S 8D 8H"))
        assertEquals("one is enough", pairs + "8♠ 8♦ 8♥", picked.sets().toSet())
    }

    @Test
    fun jumpAheadIsFinishedByTheLastGoalWhichIsStillToBeDone() {
        val dealt = listOf(FLUSH, JUMP_AHEAD, THREE_OF_A_KIND, FULL_HOUSE, TWO_PAIR)
        val state = game(twoPair + spare, "6H", progress = listOf(Progress(dealt, 1), on(TWO_PAIR, finished = 1, goals = dealt)))

        val after = state.playing(twoPair)
        assertEquals(THREE_OF_A_KIND to TWO_PAIR, after.progress[0].run { current to order.last() })
        after.assertTold("finishes Jump Ahead with two pair and knocks back {1}!", a, Sound.BUST)

        val theirs = state.copy(progress = listOf(on(TWO_PAIR, finished = 1, goals = dealt), Progress(dealt, 1))).playing(twoPair)
        assertEquals("others lose a goal by it as by any other", listOf(2, 0), theirs.progress.map { it.finished })
    }

    @Test
    fun jumpAheadIsFinishedByWhatFinishesKickerWhereThatIsLast() {
        val dealt = listOf(FLUSH, JUMP_AHEAD, THREE_OF_A_KIND, FULL_HOUSE, KICKER, TWO_PAIR, STRAIGHT)
        val mine = Progress(dealt.take(5), 1, left = dealt.drop(5))
        val state = gameOf(twoPair + spare, FLUSH, STRAIGHT, dealt = dealt).run { copy(progress = progress.with(a, mine)) }

        assertTrue(state.sets().isEmpty())
        assertEquals(2, state.copy(progress = state.progress.with(b, on(TWO_PAIR, goals = dealt))).playing(twoPair).progress[0].finished)
    }

    @Test
    fun aSetThatSomeoneElseIsOnKnocksOthersOffKickerEvenWhereThatIsItsPlayer() {
        assertEquals("their own goal", listOf(2, 0, 1), gameOf(twoPair + spare, TWO_PAIR, KICKER, FULL_HOUSE, dealt = dealt).playing(twoPair).progress.map { it.finished })

        val both = gameOf(twoPair + spare, STRAIGHT, KICKER, TWO_PAIR, dealt = dealt).playing(twoPair)
        assertEquals("another's", listOf(1, 0, 0), both.progress.map { it.finished })
        both.assertTold("knocks back {1} and {2} with two pair!", a, Sound.BUST)
    }

    @Test
    fun aSetIsJudgedByTheGoalsThatEveryoneWasOnBeforeIt() {
        val state = gameOf(straight + spare, STRAIGHT, KICKER, TWO_PAIR, dealt = dealt).run { copy(progress = progress.with(a, Progress(listOf(FLUSH, STRAIGHT, KICKER, TWO_PAIR, FULL_HOUSE), 1, left = listOf(THREE_OF_A_KIND, JUMP_AHEAD)))) }

        val after = state.playing(straight)
        assertEquals("the straight was their own before it was finished", listOf(2, 0, 1), after.progress.map { it.finished })
        assertEquals(KICKER, after.progress[0].current)
    }

    @Test
    fun byTheHouseRuleASetFinishesKickerOrJumpAheadWithTheGoalBesideIt() {
        val dealt = listOf(FLUSH, TWO_PAIR, KICKER, JUMP_AHEAD, STRAIGHT, THREE_OF_A_KIND, FULL_HOUSE)
        fun after(played: String, vararg order: Goal) = game(played + spare, "6H", progress = listOf(Progress(order.toList(), 1, left = dealt - order.toSet()), on(TWO_PAIR, goals = dealt)), rules = several).playing(played)

        after(twoPair, FLUSH, TWO_PAIR, KICKER, THREE_OF_A_KIND, STRAIGHT).run { assertEquals(3, progress[0].finished); assertTold("finishes two pair and Kicker", a, Sound.CHEER) }
        after(twoPair, FLUSH, KICKER, JUMP_AHEAD, THREE_OF_A_KIND, TWO_PAIR).assertTold("finishes Kicker and Jump Ahead with two pair", a, Sound.CHEER)
    }

    @Test
    fun byAHouseRuleASetFinishesJumpAheadAndTheLastGoalTooWhereItHasAllBetweenThem() {
        val clubs = "5C 6C 7C 8C 9C"
        fun after(rules: Rules, vararg order: Goal) = game(clubs + spare, "6H", progress = listOf(Progress(order.toList(), 2), on(TWO_PAIR)), rules = rules).playing(clubs)

        val order = arrayOf(THREE_OF_A_KIND, FOUR_FACE_CARDS, JUMP_AHEAD, FLUSH, SUITED_21)
        assertEquals("the last is still to be done", 4, after(several, *order).progress[0].finished)
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Kickback.outcome(after(toFinal, *order)))

        fun backTo(rules: Rules, vararg theirs: Goal) = game(clubs + spare, "6H", progress = listOf(on(TWO_PAIR), Progress(theirs.toList(), 4)), rules = rules).playing(clubs).progress[1].finished
        assertEquals("nor does it cost anyone both", listOf(2, 1), listOf(several, toFinal).map { backTo(it, THREE_OF_A_KIND, FOUR_FACE_CARDS, JUMP_AHEAD, SUITED_21, FLUSH) })
        assertEquals("nor right before the last", 3, backTo(several, THREE_OF_A_KIND, FOUR_FACE_CARDS, SUITED_21, JUMP_AHEAD, FLUSH))

        assertEquals("not past one that it hasn't", 3, after(toFinal, THREE_OF_A_KIND, SUITED_21, JUMP_AHEAD, FULL_HOUSE, FLUSH).progress[0].finished)
    }

    @Test
    fun aRefusalSaysWhatIsWrongWithASetThatLooksRight() {
        fun refused(played: String, vararg goals: Goal) = goals.toList().let { game("$played 3C 5S 9D", "6H", progress = listOf(on(it.first(), goals = it), on(it.first(), goals = it))).refusal(played) }
        val rest = arrayOf(TWO_PAIR, STRAIGHT, FULL_HOUSE, THREE_OF_A_KIND)

        assertEquals("Those add up to 20, not 21", refused("3S 7S KS", SUITED_21, *rest))
        assertEquals("Those add up to 9 or 19, not 21", refused("AS 2S 6S", SUITED_21, *rest))
        assertEquals("the goal that they are on comes first", "Those add up to 20, not 21", refused("3S 7S KS", SUITED_21, FLUSH, *rest))
        assertEquals("A suited 21 takes 3 cards", refused("2S 3S 6S KS", SUITED_21, FLUSH, *rest))
        assertEquals("A flush takes 5 cards", refused("2S 3S 6S KS", FLUSH, SUITED_21, *rest))
        assertEquals("Eight of one color takes 8 cards", refused("2H 3H 5H KH 7D 8D 9D", EIGHT_OF_ONE_COLOR, *rest))
        assertEquals("not nearly", "That's not a set for any of the goals", refused("8H 8D KH KD 2H", EIGHT_OF_ONE_COLOR, *rest))
        assertEquals("Four face cards takes 4 cards", refused("JS QH QC KD KS", FOUR_FACE_CARDS, *rest))
        assertEquals("Six evens takes 6 cards", refused("2S 4H 4C 6D 8S", SIX_EVENS, *rest))
        assertEquals("Three pair isn't a goal in this game", refused("5S 5D 9H 9C KS KH", FLUSH, *rest))
        assertEquals("That's not a set for any of the goals", refused("5S 5D 9H", FLUSH, *rest))
    }

    @Test
    fun aSafePlayerOnKickerIsNamedWithIt() {
        val state = gameOf(twoPair + spare, STRAIGHT, KICKER, TWO_PAIR, dealt = dealt).run { copy(progress = progress.with(b, on(KICKER, goals = dealt)).with(c, on(TWO_PAIR, goals = dealt))) }

        assertEquals("{1} is on Kicker, but has no goal to lose", state.refusal(twoPair))
    }

    @Test
    fun aSetThatIsTheLastTwoGoalsWins() {
        val over = game("5H 6H 7H 8H 9H 10D JC", "6H", progress = listOf(Progress(listOf(TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE, STRAIGHT, FLUSH), finished = 3), on(TWO_PAIR)), rules = several).playing("5H 6H 7H 8H 9H")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Kickback.outcome(over))
    }

    @Test
    fun aGoalDoneAgainIsLockedAndTheOneAfterItCanBeLost() {
        val back = Progress().finishing().finishing().knockedBack()
        assertEquals(THREE_OF_A_KIND to false, back.current to back.isLocked(1))
        assertTrue(!back.isSafe)

        val twice = back.knockedBack()
        assertEquals(TWO_PAIR to true, twice.current to twice.isSafe)
        assertTrue(twice.finishing().finishing().run { isLocked(0) && isLocked(1) })

        val again = back.finishing()
        assertEquals(listOf(false, true), listOf(0, 1).map(again::isLocked))
        assertTrue(again.isSafe)
        assertTrue(!again.finishing().isSafe)
    }

    @Test
    fun aHouseRuleHasAGoalLockTheOneBeforeItSoThatNobodyLosesTwoInARow() {
        val theirs = on(THREE_OF_A_KIND, finished = 1)
        fun state(locks: Boolean) = game("7H 7C 7S 8S 8D KH KC 5H 6C 10D JC", "6H", progress = listOf(theirs, on(FLUSH)), rules = Rules.DEFAULT.with(Kickback.lockOption, locks)).playing("7H 7C 7S")
        assertEquals("the one before, and only by the rule", listOf(listOf("✓", "✓"), listOf("🔒", "✓")), listOf(false, true).map { state(it).goalsSeen(of = a, by = b).signs().take(2) })

        val third = state(true).progress[0].finishing(true)
        assertEquals("all but the last", listOf(true, true, false), List(3, third::isLocked))

        val back = third.knockedBack()
        assertEquals("the one before stays locked", 2 to true, back.finished to back.isSafe)
        assertTrue("the first can still be lost", !Progress().finishing(true).isSafe)
    }

    @Test
    fun theGoalsShowWhatIsFinishedLockedAndCurrent() {
        val onThird = Progress().finishing().finishing().knockedBack().finishing()
        val lostTwo = onThird.finishing().finishing().knockedBack().knockedBack()
        fun seen(theirs: Progress) = game("5H", "6H", progress = listOf(Progress(), theirs)).goalsSeen(of = b, by = a)

        assertEquals(listOf("✓", "🔒", "", "", ""), seen(onThird).signs())
        assertEquals("one is on a goal that it has lost, with another ahead", listOf("✓", "🔒", "↩", "↩", ""), seen(lostTwo).signs())
        assertEquals("all but the current one", setOf(0, 1, 3, 4), seen(onThird).faded)
        assertEquals("only what has just changed is lit", emptyMap<Int, Glow>(), seen(onThird).glow)
    }

    /** What the sign on each of these goals is, or nothing. */
    private fun PileView.signs() = pieces.indices.map { tags[it]?.text.orEmpty() }

    @Test
    fun eachSetThatKnocksSomeoneBackBringsTwoMoreCardsNextTurnAlone() {
        val start = game("8S 8D KH KC 7H 7C 7S 10D JC 2C 3D", "5H 6H 7D 8C 9D 10H JD QS AS", progress = listOf(on(TWO_PAIR), Progress(listOf(FLUSH, THREE_OF_A_KIND, TWO_PAIR, STRAIGHT, FULL_HOUSE), finished = 2)))
        val hit = start.playing("8S 8D KH KC").playing("7H 7C 7S")
        assertEquals(listOf(4, 0), hit.extra)

        val mine = hit.drawingUp(5).copy(draws = 0).making(endTurn)
        assertEquals(6 to listOf(0, 0), mine.draws to mine.extra)
    }

    @Test
    fun theFifthGoalWinsOnTheSpotAndKnocksNobodyBack() {
        val last = on(TWO_PAIR, finished = 4)
        val over = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H", "6D", progress = listOf(last, on(TWO_PAIR, finished = 2), on(FLUSH, finished = 2))).playing("8S 8D KH KC")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b, c))), Kickback.outcome(over))
        assertEquals(listOf(5, 2, 2), over.progress.map { it.finished })
        over.assertTold("wins the game", a)
    }

    @Test
    fun theDiscardsAreShuffledIntoANewDeckButForTheLast() {
        val drawn = game("5H", "6H", stock = "2S", pile = "9C 10D JC").copy(draws = 2).drawing()

        assertEquals(cards("JC") to cards("9C 10D").toSet(), drawn.table[discard] to drawn.table[deck].toSet())
        assertEquals(1, drawn.draws)
    }

    @Test
    fun setsLieApartFromTheDiscardsTheLastFaceUpUntilTheDeckIsMadeAnew() {
        val first = game("10D 10C 10S 8S 8D KH KC 5H 6H", "6H", progress = listOf(on(THREE_OF_A_KIND), on(TWO_PAIR)), stock = "QC").playing("10D 10C 10S")
        val both = first.playing("8S 8D KH KC")
        fun KickbackState.lying() = listOf(lastSet, spent, discard).map { table[it] }
        assertEquals(listOf(cards("10D 10C 10S"), emptyList(), cards("9C")), first.lying())
        assertEquals(listOf(cards("8S 8D KH KC"), cards("10D 10C 10S"), cards("9C")), both.lying())

        val next = both.copy(turn = b, draws = 2)
        assertEquals("nobody draws from a set", listOf(discard, deck), next.moves().flatMap { (it as Move.Say).at })
        val anew = next.drawing()
        assertEquals(listOf(emptyList(), emptyList(), cards("9C")) to cards("8S 8D KH KC 10D 10C 10S").toSet(), anew.lying() to anew.table[deck].toSet())
    }

    @Test
    fun aGameIsToldInNumbers() {
        val state = game("8S 8D KH KC 7H 7C 7S 2C 2D 10D JC", "6H", progress = listOf(on(TWO_PAIR, finished = 3), on(TWO_PAIR, finished = 1)))
        val pair = state.play("8S 8D KH KC")
        val told = Kickback.results(state, 2, a to pair, a to state.making(pair).play("7H 7C 7S 2C 2D"))

        assertEquals(listOf(1, 0), told.line("Players knocked back"))
        assertEquals(listOf(0, 1), told.line("Goals lost"))
        assertEquals(listOf(1, 0), told.line("Turns with two or more goals finished"))
    }

    @Test
    fun aChartShowsHowManyGoalsEachHasFinishedAfterEachTurn() {
        val start = game("8S 8D KH KC 7H 7C 7S 2C 2D", "9S JH KS 3H 4D JD 5H 6H 7D", progress = listOf(on(TWO_PAIR, finished = 3), on(TWO_PAIR, finished = 1)), stock = "9H 3D 2S 3S 4S 5C 6D 10C JS QC")
        val moves = mutableListOf<Pair<Seat, Move>>()
        fun KickbackState.doing(move: Move) = making(move).also { moves += turn to move }
        fun KickbackState.drawingAll() = generateSequence(this) { if (it.draws > 0) it.doing(it.moves().last()) else null }.last()

        val theirs = start.doing(start.play("8S 8D KH KC")).doing(Move.Say("Draw 4 & end turn")).drawingAll()
        val again = theirs.doing(theirs.play("3H 4D", "Discard 2 & end turn", to = discard)).drawingAll()
        again.doing(again.play("7H 7C 7S 2C 2D"))

        val chart = checkNotNull(Kickback.results(start, 2, *moves.toTypedArray()).chart)
        assertEquals(listOf(setOf(a) to listOf(3, 4, 4, 5), setOf(b) to listOf(1, 0, 0, 0)), chart.courses.map { it.side to it.points })
    }

    @Test
    fun aTurnThatFinishesTwoGoalsWithOneSetIsToldOnce() {
        val last = Progress(listOf(TWO_PAIR, STRAIGHT, FLUSH, THREE_OF_A_KIND, FULL_HOUSE), finished = 1)
        val state = game("5H 6H 7H 8H 9H 10C 10D 10S QC QS QD KC KD", "6H", progress = listOf(last, on(TWO_PAIR)), rules = several)
        val sets = listOf("5H 6H 7H 8H 9H", "10C 10D 10S", "QC QS QD KC KD")
        val moves = sets.runningFold(state) { each, set -> each.playing(set) }.zip(sets) { each, set -> a to each.play(set) }

        assertEquals(listOf(1, 0), Kickback.results(state, 2, *moves.toTypedArray(), rules = state.rules).line("Turns with two or more goals finished"))
    }
}
