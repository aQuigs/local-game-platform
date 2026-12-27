package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.games.kickback.Goal.FLUSH
import com.sqftware.gamenight.games.kickback.Goal.FULL_HOUSE
import com.sqftware.gamenight.games.kickback.Goal.STRAIGHT
import com.sqftware.gamenight.games.kickback.Goal.THREE_OF_A_KIND
import com.sqftware.gamenight.games.kickback.Goal.TWO_PAIR
import com.sqftware.gamenight.games.kickback.Kickback.deck
import com.sqftware.gamenight.games.kickback.Kickback.discard
import com.sqftware.gamenight.games.kickback.Kickback.goals
import com.sqftware.gamenight.games.kickback.Kickback.hand
import com.sqftware.gamenight.games.kickback.Kickback.ready
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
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

    private fun aHandIsBackToItsSizeBetweenTurns(match: Match<KickbackState>, told: String) {
        val state = match.state
        val size = if (match.seats.size > 3) 8 else 9

        for (seat in match.seats.filter { it != state.turn }) assertEquals(told, size, state.table[hand(seat)].size)
    }
}

class GoalTest {
    private fun of(text: String, long: Int = LONG) = Goal.of(cards(text), long)

    private fun Goal.sets(text: String, long: Int = LONG): Set<String> {
        val held = cards(text)

        return among(held, long).map { set -> set.joinToString(" ") { "${held[it]}" } }.also { assertEquals(it.distinct(), it) }.toSet()
    }

    @Test
    fun aGoalIsMadeOfItsCardsAndNoOthers() {
        assertEquals(setOf(TWO_PAIR), of("8S KH 8D KC"))
        assertEquals(setOf(THREE_OF_A_KIND), of("7C 7H 7S"))
        assertEquals(setOf(STRAIGHT), of("9H 5H 7D 6C 8S"))
        assertEquals(setOf(FLUSH), of("2H 6H 9H JH AH"))

        val nothing = listOf("8S 8D", "8S 8D 8H 8C", "8S 8D KH", "8S 8D KH KC 2C", "7C 7H 7S 7D", "5H 6C 7D 8S", "5H 6C 7D 8S 10H", "2H 6H 9H JH", "2H 6H 9H JH AC", "QH QS QD QC 4C", "2H 6H 9H JH AH KH")
        nothing.forEach { assertEquals(it, emptySet<Goal>(), of(it)) }
    }

    @Test
    fun anAceIsLowOrHighInAStraightButNeverBetween() {
        assertEquals(listOf(setOf(STRAIGHT), setOf(STRAIGHT)), listOf("AS 2D 3C 4H 5S", "10S JD QC KH AS").map(::of))
        assertEquals(listOf(emptySet<Goal>(), emptySet()), listOf("KS AD 2C 3H 4S", "JD QC KH AS 2D").map(::of))
    }

    @Test
    fun aSetIsEveryGoalThatIsInIt() {
        assertEquals(setOf(STRAIGHT, FLUSH), of("5H 6H 7H 8H 9H"))
        assertEquals(setOf(TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE), of("QH 4C QS 4D QD"))
        assertEquals("with two decks", setOf(TWO_PAIR, FLUSH), of("7H 7H 9H 9H KH"))
        assertEquals("with cards of no set", emptySet<Goal>(), of("QH 4C QS 4D QD 5D"))
    }

    @Test
    fun aHouseRuleHasStraightsAndFlushesOfFourAndNoLongerOnes() {
        assertEquals(listOf(setOf(STRAIGHT), setOf(FLUSH)), listOf("5H 6C 7D 8S", "2H 6H 9H JH").map { of(it, SHORT) })
        assertEquals(listOf(emptySet<Goal>(), emptySet()), listOf("5H 6C 7D 8S 9H", "2H 6H 9H JH AH").map { of(it, SHORT) })
    }

    @Test
    fun everySetInAHandIsFoundOnce() {
        assertEquals(setOf("8♠ 8♦ K♥ K♣", "8♠ 8♦ 2♥ 2♣", "K♥ K♣ 2♥ 2♣"), TWO_PAIR.sets("8S 8D KH KC 2H 2C 5S"))
        assertEquals(setOf("7♣ 7♥ 7♠", "7♣ 7♥ 7♦", "7♣ 7♠ 7♦", "7♥ 7♠ 7♦"), THREE_OF_A_KIND.sets("7C 7H 7S 7D"))
        assertEquals(setOf("4♣ 5♥ 6♣ 7♦ 8♠", "4♣ 5♠ 6♣ 7♦ 8♠", "5♥ 6♣ 7♦ 8♠ 9♥", "5♠ 6♣ 7♦ 8♠ 9♥"), STRAIGHT.sets("4C 5H 5S 6C 7D 8S 9H"))
        assertEquals(6, FLUSH.sets("2H 3H 4H 8H 9H JH KS").size)
        assertEquals(setOf("7♣ 7♥ 7♠ 2♣ 2♦", "7♣ 7♥ 7♠ K♣ K♦"), FULL_HOUSE.sets("7C 7H 7S 2C 2D KC KD"))
    }
}

/** Seat a is to play, with its cards drawn. */
class KickbackTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun on(goal: Goal, finished: Int = 0, lost: Set<Goal> = emptySet()): Progress {
        val others = Goal.entries - goal

        return Progress(others.take(finished) + goal + others.drop(finished), finished, lost)
    }

    private fun game(vararg hands: String, progress: List<Progress> = hands.map { on(TWO_PAIR) }, stock: String = "2S 3S 4S 5C 6D 10C JS QC", pile: String = "9C", rules: Rules = Rules.DEFAULT) =
        Kickback.deal(hands.map(::cards), progress, cards(stock), cards(pile), rules).copy(draws = 0)

    private fun KickbackState.moves(seat: Seat = turn) = Kickback.legalMoves(this, seat)

    private fun KickbackState.making(move: Move) = Kickback.making(this, turn, move)

    private fun KickbackState.play(text: String, word: String = "Play set") = Move.Play(hand(turn), table[hand(turn)].positionsOf(cards(text)), discard, word = word)

    private fun KickbackState.playing(text: String) = making(play(text))

    private fun KickbackState.discarding(text: String) = text.split(" ").fold(this) { state, card -> state.making(state.play(card, "Discard")) }

    private fun KickbackState.drawing(from: PileId = deck) = making(Move.Flip(from, hand(turn)))

    /** Each set that the seat in turn may play. */
    private fun KickbackState.sets(): List<String> = moves().filterIsInstance<Move.Play>().filter { it.word == "Play set" }.map { play -> play.positions.joinToString(" ") { "${table[hand(turn)][it]}" } }

    private fun KickbackState.refusal(text: String) = Kickback.tries(this, turn).first().refusal(play(text))

    private fun KickbackState.assertTold(text: String, seat: Seat, sound: Sound? = null) = assertEquals(Notice(text, seat, sound), Kickback.notice(this, a))

    private fun KickbackState.facts(of: Seat) = Kickback.facts(this, a).filter { of in it.seats }.map { it.words }

    private fun KickbackState.goalsSeen(of: Seat, by: Seat) = Kickback.view(this, by).piles.single { it.id == goals(of) }

    @Test
    fun twoOrThreeGetNineCardsFromOneDeckAndMoreGetEightFromTwo() {
        fun dealt(rules: Rules) = Kickback.players.associateWith { Kickback.start(it, rules.fitted(Kickback.options, it), seed = 1) }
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

    @Test
    fun everyonePutsTheirGoalsInOrderUnseenUntilAllAreReady() {
        val start = Kickback.start(3, Rules.DEFAULT, seed = 1)
        val swapped = Kickback.making(start, b, Move.Swap(goals(b), 0, goals(b), 4))
        assertEquals(listOf(FULL_HOUSE, THREE_OF_A_KIND, STRAIGHT, FLUSH, TWO_PAIR), swapped.progress[1].order)
        assertEquals(List(5) { null } to swapped.progress[1].order.map { PrintedCard(it.card(LONG)) }, swapped.goalsSeen(b, by = a).pieces to swapped.goalsSeen(b, by = b).pieces)

        val two = listOf(b, a).fold(swapped) { state, seat -> Kickback.making(state, seat, ready) }
        assertEquals(listOf("Ready"), two.facts(of = b))
        assertTrue(two.moves(b).isEmpty())
        assertTrue(two.goalsSeen(b, by = c).pieces.all { it == null })

        val all = Kickback.making(two, c, ready)
        assertTrue(all.goalsSeen(b, by = c).pieces.none { it == null })
        all.assertTold("starts", all.turn)
        assertEquals(listOf(all.turn), seats(3).filter { all.moves(it).isNotEmpty() })
    }

    @Test
    fun aTurnStartsWithTwoCardsEachFromTheDeckOrTheDiscards() {
        val start = game("5H", "6H", pile = "9C 10D").copy(draws = 2)
        assertEquals(listOf(Move.Flip(deck, hand(a)), Move.Flip(discard, hand(a))), start.moves())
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

        val short = game("5H 6H 7H 8S 10D 10C 10S KD AS 2C", "6H", progress = listOf(on(THREE_OF_A_KIND), on(TWO_PAIR))).playing("10D 10C 10S")
        assertEquals("back up to a whole hand", listOf(true, false), listOf(short, short.drawing()).map { it.holds() })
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
    fun aHandGoesBackToItsSizeByDiscards() {
        val full = game("5H 6H 7H 8S 10D JD QD KD AS 2C 3D", "6H")
        assertEquals("one card at a time, as several may be a set", List(11) { 1 }, full.moves().map { (it as Move.Play).positions.size })

        val one = full.discarding("5H")
        one.assertTold("discards the 5♥", a)
        assertEquals(a to "Discard 1 more", one.turn to Kickback.view(one, a).ask)

        val both = one.discarding("6H")
        assertEquals(b to cards("9C 5H 6H"), both.turn to both.table[discard])
    }

    @Test
    fun severalCardsMayBeDiscardedAtOnceAfterTheFirst() {
        val start = game("5H 6H 7H 8S 10D JD QD KD AS 4C 4D 2C 3D", "6H").discarding("5H")
        assertEquals(3, (start.moves().single() as Move.Play).most)

        val both = start.making(start.play("6H 7H", "Discard"))
        both.assertTold("discards 2 cards", a)
        assertEquals(a to "Discard 1 more", both.turn to Kickback.view(both, a).ask)
        assertEquals(b, both.discarding("4C").turn)
    }

    @Test
    fun aHandGoesBackToItsSizeByCardsFromTheDeckAlone() {
        val short = game("5H 6H 7H 8S 10D 10C 10S KD KC AS 2C 3D", "6H", progress = listOf(on(THREE_OF_A_KIND), on(TWO_PAIR))).playing("10D 10C 10S")
        assertEquals("a hand of 9 is whole", listOf(endTurn), short.moves())

        val lower = game("5H 6H 7H 8S 10D 10C 10S KD AS 2C", "6H", progress = listOf(on(THREE_OF_A_KIND), on(TWO_PAIR))).playing("10D 10C 10S")
        assertEquals(listOf(Move.Flip(deck, hand(a))), lower.moves())
        assertEquals("Play another set, or draw 2", Kickback.view(lower, a).ask)
        lower.drawing().run { assertEquals(a to "Draw 1 more", turn to Kickback.view(this, a).ask) }
        assertEquals(b, lower.drawing().drawing().turn)
    }

    @Test
    fun aHandThatIsAllPlayedIsOnlyDrawnBackUp() {
        val empty = game("7C 7H 7S 2C 2D", "6H").playing("7C 7H 7S 2C 2D")

        assertEquals(listOf(Move.Flip(deck, hand(a))), empty.moves())
        assertEquals(emptyList<Move>(), Kickback.tries(empty, a).map { it.move })
    }

    @Test
    fun setsArePlayedOnlyBeforeAnyDiscardOrDraw() {
        val state = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H")
        assertEquals(listOf("8♠ 8♦ K♥ K♣"), state.sets())

        val ending = state.discarding("2C")
        assertTrue(ending.sets().isEmpty() && Kickback.tries(ending, a).isEmpty())
    }

    @Test
    fun aSetThatIsTheCurrentGoalFinishesIt() {
        val done = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H").playing("8S 8D KH KC")

        done.assertTold("finishes two pair", a, Sound.CHEER)
        assertEquals(listOf(1, 0), done.progress.map { it.finished })
        assertEquals(cards("9C 8S 8D KH KC"), done.table[discard])
        assertEquals(listOf("Goals 1"), done.facts(of = a))
    }

    @Test
    fun aFinishedGoalKnocksBackEveryoneElseWhoseCurrentGoalItIs() {
        val before = game("8S 8D KH KC 5H 6C 7S 10D JC 2C 3D", "6H", "6D", progress = listOf(on(TWO_PAIR), on(TWO_PAIR, finished = 2), on(FLUSH, finished = 2)))
        val after = before.playing("8S 8D KH KC")

        after.assertTold("finishes two pair and knocks back {1}!", a, Sound.BUST)
        assertEquals(listOf(1, 1, 2), after.progress.map { it.finished })
        assertEquals(before.progress[1].order[1], after.progress[1].current)
        assertEquals(listOf("Goals 1", "+2 cards next turn"), after.facts(of = a))

        assertEquals("the goal it lost", mapOf(0 to Glow.WON, 1 to Glow.THREATENED), after.goalsSeen(of = b, by = a).glow)
        assertEquals(mapOf(0 to Glow.WON), after.copy(turn = c, draws = 1).drawing().goalsSeen(of = b, by = a).glow)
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

        state(on(STRAIGHT), on(THREE_OF_A_KIND, finished = 1)).playing(house).assertTold("knocks back {1} with three of a kind!", a, Sound.BUST)
        assertEquals("Nobody is on two pair or three of a kind or a full house", state(on(STRAIGHT), on(FLUSH)).refusal(house))
    }

    @Test
    fun aHouseRuleHasASetThatIsTwoGoalsFinishBothIfTheyAreNextToEachOther() {
        fun after(held: String, played: String, order: List<Goal>, rules: Rules = Rules.DEFAULT.with(Kickback.doubleOption, true)) =
            game(held, "6H", progress = listOf(Progress(order), on(FULL_HOUSE, finished = 1)), rules = rules).playing(played)

        val flush = "5H 6H 7H 8H 9H"
        val held = "$flush 10D JC 2C 3D QS AS"
        val both = after(held, flush, listOf(FLUSH, STRAIGHT, TWO_PAIR, FULL_HOUSE, THREE_OF_A_KIND))
        assertEquals(2 to TWO_PAIR, both.progress[0].finished to both.progress[0].current)
        both.assertTold("finishes a flush and a straight", a, Sound.CHEER)

        assertEquals("not by default", 1, after(held, flush, listOf(FLUSH, STRAIGHT, TWO_PAIR, FULL_HOUSE, THREE_OF_A_KIND), Rules.DEFAULT).progress[0].finished)
        assertEquals("with another between them", 1, after(held, flush, listOf(FLUSH, TWO_PAIR, STRAIGHT, FULL_HOUSE, THREE_OF_A_KIND)).progress[0].finished)

        val house = "7C 7H 7S 2C 2D"
        assertEquals("but never with a full house", 1, after("$house 5H 6H 8D 10D JC QS", house, listOf(FULL_HOUSE, THREE_OF_A_KIND, TWO_PAIR, FLUSH, STRAIGHT)).progress[0].finished)
    }

    @Test
    fun aSetThatIsTheLastTwoGoalsWins() {
        val over = game("5H 6H 7H 8H 9H 10D JC", "6H", progress = listOf(Progress(listOf(TWO_PAIR, THREE_OF_A_KIND, FULL_HOUSE, STRAIGHT, FLUSH), finished = 3), on(TWO_PAIR)), rules = Rules.DEFAULT.with(Kickback.doubleOption, true)).playing("5H 6H 7H 8H 9H")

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
        assertEquals("the one before, and only by the rule", listOf(emptySet(), setOf(0)), listOf(false, true).map { state(it).goalsSeen(of = a, by = b).tags.keys })

        val third = state(true).progress[0].finishing(true)
        assertEquals("all but the last", listOf(true, true, false), List(3, third::isLocked))

        val back = third.knockedBack()
        assertEquals("the one before stays locked", 2 to true, back.finished to back.isSafe)
        assertTrue("the first can still be lost", !Progress().finishing(true).isSafe)
    }

    @Test
    fun theGoalsShowWhatIsFinishedLockedAndCurrent() {
        val state = game("5H", "6H", progress = listOf(Progress(), Progress().finishing().finishing().knockedBack().finishing()))
        val seen = state.goalsSeen(of = b, by = a)

        assertEquals(setOf(0, 1), seen.glow.keys)
        assertEquals(setOf(1), seen.tags.keys)
        assertEquals("all past the current one", setOf(3, 4), seen.faded)
    }

    @Test
    fun eachSetThatKnocksSomeoneBackBringsTwoMoreCardsNextTurnAlone() {
        val start = game("8S 8D KH KC 7H 7C 7S 10D JC 2C 3D", "5H 6H 7D 8C 9D 10H JD QS AS", progress = listOf(on(TWO_PAIR), Progress(listOf(FLUSH, THREE_OF_A_KIND, TWO_PAIR, STRAIGHT, FULL_HOUSE), finished = 2)))
        val hit = start.playing("8S 8D KH KC").playing("7H 7C 7S")
        assertEquals(listOf(4, 0), hit.extra)

        val mine = generateSequence(hit) { it.drawing() }.first { it.turn == b }.copy(draws = 0).making(endTurn)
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
    fun aGameIsToldInNumbers() {
        val state = game("8S 8D KH KC 7H 7C 7S 2C 2D 10D JC", "6H", progress = listOf(on(TWO_PAIR, finished = 3), on(TWO_PAIR, finished = 1)))
        val pair = state.play("8S 8D KH KC")
        val told = Kickback.results(state, 2, a to pair, a to state.making(pair).play("7H 7C 7S 2C 2D"))

        assertEquals(listOf(1, 0), told.line("Players knocked back"))
        assertEquals(listOf(0, 1), told.line("Times knocked back"))
        assertEquals(listOf(1, 0), told.line("Turns with two or more goals finished"))
    }

    @Test
    fun aTurnThatFinishesTwoGoalsWithOneSetIsToldOnce() {
        val last = Progress(listOf(TWO_PAIR, STRAIGHT, FLUSH, THREE_OF_A_KIND, FULL_HOUSE), finished = 1)
        val state = game("5H 6H 7H 8H 9H 10C 10D 10S QC QS QD KC KD", "6H", progress = listOf(last, on(TWO_PAIR)), rules = Rules.DEFAULT.with(Kickback.doubleOption, true))
        val sets = listOf("5H 6H 7H 8H 9H", "10C 10D 10S", "QC QS QD KC KD")
        val moves = sets.runningFold(state) { each, set -> each.playing(set) }.zip(sets) { each, set -> a to each.play(set) }

        assertEquals(listOf(1, 0), Kickback.results(state, 2, *moves.toTypedArray(), rules = state.rules).line("Turns with two or more goals finished"))
    }
}
