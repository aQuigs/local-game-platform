package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.games.risk.Territory.ALASKA
import com.sqftware.gamenight.games.risk.Territory.ALBERTA
import com.sqftware.gamenight.games.risk.Territory.ARGENTINA
import com.sqftware.gamenight.games.risk.Territory.BRAZIL
import com.sqftware.gamenight.games.risk.Territory.CHINA
import com.sqftware.gamenight.games.risk.Territory.EAST_AFRICA
import com.sqftware.gamenight.games.risk.Territory.EGYPT
import com.sqftware.gamenight.games.risk.Territory.GREENLAND
import com.sqftware.gamenight.games.risk.Territory.ICELAND
import com.sqftware.gamenight.games.risk.Territory.INDIA
import com.sqftware.gamenight.games.risk.Territory.JAPAN
import com.sqftware.gamenight.games.risk.Territory.KAMCHATKA
import com.sqftware.gamenight.games.risk.Territory.MIDDLE_EAST
import com.sqftware.gamenight.games.risk.Territory.ONTARIO
import com.sqftware.gamenight.games.risk.Territory.PERU
import com.sqftware.gamenight.games.risk.Territory.SIAM
import com.sqftware.gamenight.games.risk.Territory.URAL
import com.sqftware.gamenight.games.risk.Territory.VENEZUELA
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.resigning
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskRulesTest {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)

    private val infantry = cards(ALASKA, PERU, ICELAND)
    private val cavalry = cards(ALBERTA, INDIA, URAL)
    private val artillery = cards(BRAZIL, JAPAN, Territory.INDONESIA)
    private val mixed = listOf(infantry[0], cavalry[0], artillery[0])
    private val wild = RiskCard()

    /** Ann's turn to attack. Cy has Iceland, and Bea has the rest, with an army on each. */
    private val start = RiskState(
        Rules.DEFAULT,
        Territory.entries.associateWith { Army(bea) } + (ICELAND to Army(cy)),
        List(3) { Reserve() },
        Territory.entries.map(::RiskCard),
        turn = ann,
        seed = 1,
        phase = Phase.Attacking(),
    )

    private fun cards(vararg territories: Territory) = territories.map(::RiskCard)

    private fun dealt(players: Int, seed: Long = 1) = Risk.settled(Risk.start(players, Rules.DEFAULT, seed))

    private fun RiskState.with(vararg armies: Pair<Territory, Int>, owner: Seat? = ann) = copy(armies = this.armies + armies.map { (territory, count) -> territory to Army(owner, count) })

    /** Ann has so many in Alaska, and Bea in Alberta. */
    private fun fight(ours: Int, theirs: Int = 1, phase: Phase = Phase.Attacking(Route(ALASKA, ALBERTA))) = start.with(ALASKA to ours).with(ALBERTA to theirs, owner = bea).copy(phase = phase)

    private fun RiskState.counts(vararg of: Territory) = of.map(::count)

    private fun RiskState.with(option: RuleOption.Switch, choice: Boolean) = copy(rules = rules.with(option, choice))

    private fun RiskState.holding(vararg hands: List<RiskCard>) = copy(hands = List(3) { hands.getOrElse(it) { emptyList() } })

    private fun RiskState.placing(armies: Int = 3, isStart: Boolean = true) = copy(phase = Phase.Placing(isStart), reserves = listOf(Reserve(armies)) + reserves.drop(1))

    private fun RiskState.moves(seat: Seat = turn) = Risk.legalMoves(this, seat)

    private fun RiskState.after(vararg moves: Move) = moves.fold(this) { state, move -> Risk.making(state, state.turn, move) }

    private fun touching(territory: Territory, word: String? = null) = Move.Flip(territory.pile, territory.pile, word)

    private fun placing(territory: Territory) = touching(territory, "Place")

    private fun going(from: Territory, to: Territory) = Move.Play(from.pile, listOf(0), to.pile)

    private fun RiskState.trades() = moves().filterIsInstance<Move.Play>().filter { it.to == Piles.set }

    /** Once this attack is over and its dice were such that it [isWon], at no loss. */
    private fun RiskState.attacking(from: Territory, to: Territory, isWon: Boolean = true) = (1L..1000).firstNotNullOf { seed ->
        copy(seed = seed).after(going(from, to)).takeIf { if (isWon) it.owner(to) == turn else it.count(to) == count(to) && it.count(from) < count(from) }
    }

    // Setup

    @Test
    fun theTerritoriesAreDealtOutAndTheRestOfTheArmiesAreToBePlaced() {
        for ((players, each) in listOf(3 to 35, 4 to 30, 5 to 25, 6 to 20)) {
            val dealt = dealt(players)

            assertEquals(42, dealt.armies.size)
            for (seat in dealt.contenders.seats) {
                assertTrue(dealt.ownedBy(seat).size in 42 / players..42 / players + 1)
                assertEquals(each, dealt.ownedBy(seat).size + dealt.reserve(seat).left)
            }
        }
    }

    @Test
    fun theArmiesAreDealtOneAtATimeAndTheLastFewStayLit() {
        val deal = generateSequence(Risk.start(3, Rules.DEFAULT, seed = 1), Risk::onward).toList()
        val lit = deal.map { state -> Risk.view(state, ann).piles.count { it.glow[0] == Glow.MOVED } }

        assertEquals((0..42).toList() + 42, deal.map { it.armies.size })
        assertEquals(listOf(0, 1, 2) + List(40) { 3 } + 0, lit)
    }

    @Test
    fun anyTerritoriesLeftOverGoToThoseWhoGoLast() {
        for (players in 4..5) {
            for (seed in 1L..10) {
                val dealt = dealt(players, seed)
                val held = List(players) { dealt.ownedBy(Seat((dealt.turn.index + it) % players)).size }

                assertEquals(held.sorted(), held)
            }
        }
    }

    @Test
    fun withTwoPlayersAThirdOfTheWorldIsNobodys() {
        val dealt = dealt(2)

        assertEquals(listOf(14 to 26, 14 to 26), dealt.contenders.seats.map { dealt.ownedBy(it).size to dealt.reserve(it).left })
        assertEquals(14 to 40, dealt.armies.values.filter { it.owner == null }.let { all -> all.size to all.sumOf { it.count } })
    }

    @Test
    fun everyonePlacesAtOnceAndThenTheFirstTurnStarts() {
        val dealt = dealt(3)
        val placed = dealt.contenders.seats.fold(dealt) { state, seat ->
            assertFalse(state.phase is Phase.Placing)
            val once = Risk.play(state, seat, placing(state.ownedBy(seat).first()))
            assertEquals(20, once.reserve(seat).left)

            Risk.play(once, seat, Say.restHere)
        }

        assertEquals(Phase.Placing(isStart = true), placed.phase)
        assertEquals(dealt.turn, placed.turn)
        assertTrue(placed.contenders.seats.all { seat -> placed.ownedBy(seat).sumOf { placed.count(it) } == 35 })
    }

    @Test
    fun whileEveryonePlacesEachTakesBackOrRestsOnlyTheirOwn() {
        val dealt = dealt(3)
        val (anns, beas) = listOf(ann, bea).map { dealt.ownedBy(it).first() }
        val both = Risk.play(Risk.play(dealt, ann, placing(anns)), bea, placing(beas))
        assertEquals(Risk.play(dealt, bea, placing(beas)), Risk.play(both, ann, Say.undo))

        val rested = Risk.play(both, bea, Say.restHere)
        assertEquals(listOf(2, 22), rested.counts(anns, beas))
        assertEquals(both.moves(ann), rested.moves(ann))
        assertEquals(emptyList<Move>(), rested.moves(bea))
    }

    @Test
    fun territoriesCanBeClaimedInTurn() {
        for (players in 2..6) {
            val none = Risk.start(players, Rules.DEFAULT.with(Risk.claim, true), seed = 1)
            val claimed = generateSequence(none) { state -> state.unclaimed.firstOrNull()?.let { state.after(touching(it, "Claim")) } }.last()

            assertEquals(42, none.moves().size)
            assertEquals(players.coerceAtLeast(3), claimed.armies.values.distinctBy { it.owner }.size)
            assertEquals(if (players == 2) 26 else 50 - 5 * players - claimed.ownedBy(ann).size, claimed.reserve(ann).left)
            assertEquals(if (players == 2) 40 else 0, claimed.armies.values.filter { it.owner == null }.sumOf { it.count })
            assertEquals(Phase.Setup(none.turn), claimed.phase)
            assertTrue(claimed.contenders.seats.all { claimed.moves(it).isNotEmpty() })
        }
    }

    // Placing

    @Test
    fun aTurnStartsWithAThirdAsManyArmiesAsTerritoriesAndMoreForContinents() {
        fun income(held: List<Territory>) = start.copy(armies = start.armies + held.associateWith { Army(ann) }).income(ann)
        val asia = Continent.ASIA.territories
        val australia = Continent.AUSTRALIA.territories

        assertEquals(3, income(listOf(ALASKA)))
        assertEquals(3, income(asia.drop(1)))
        assertEquals(4 + 7, income(asia))
        assertEquals(5 + 7 + 2, income(asia + australia))
        assertEquals(14 + 24, income(Territory.entries))
        assertEquals(listOf(bea, 13 + 19), start.after(endTurn).run { listOf(turn, reserve(bea).left) })
    }

    @Test
    fun armiesArePlacedOneAtATimeOrAllTheRestAndTheLastCanBeTakenBack() {
        val placing = start.with(ALASKA to 1, ALBERTA to 1).placing(3)
        assertEquals(listOf(placing(ALASKA), placing(ALBERTA)), placing.moves())

        val two = placing.after(placing(ALASKA), placing(ALBERTA))
        assertEquals(Reserve(1, listOf(ALASKA, ALBERTA)), two.reserve(ann))
        assertEquals(placing, two.after(Say.undo, Say.undo))

        val all = placing.after(placing(ALBERTA), Say.restHere)
        assertEquals(4, all.count(ALBERTA))
        assertEquals(Phase.Attacking(), all.phase)
    }

    // Cards

    @Test
    fun aSetIsThreeAlikeOrOneOfEachOrAnyTwoWithAWildOne() {
        for (set in listOf(infantry, mixed, infantry.take(2) + wild, mixed.take(2) + wild, infantry.take(1) + wild + wild)) assertTrue("$set", set.isSet)
        assertFalse((infantry.take(2) + cavalry[0]).isSet)
    }

    @Test
    fun eachSetIsWorthMoreThanTheLast() =
        assertEquals(listOf(4, 6, 8, 10, 12, 15, 20, 25), (0..7).map { start.copy(sets = it).worth(infantry) })

    @Test
    fun orItIsWorthWhatItShows() {
        val fixed = start.with(Risk.rising, false).copy(sets = 5)

        assertEquals(listOf(4, 6, 8), listOf(infantry, cavalry, artillery).map(fixed::worth))
        assertEquals(listOf(10, 10, 6, 10), listOf(mixed, mixed.take(2) + wild, cavalry.take(2) + wild, listOf(cavalry[0], wild, wild)).map(fixed::worth))
    }

    @Test
    fun aSetCanBeTradedOnlyAtTheStartOfATurnAndMustBeWithFiveCards() {
        val three = start.with(ALBERTA to 2).placing().holding(infantry)
        val five = three.holding(infantry + cavalry.take(2))

        assertEquals(listOf("Trade for 4"), three.trades().map { it.word })
        assertTrue(placing(ALBERTA) in three.moves())
        assertEquals(emptyList<Move>(), three.copy(phase = Phase.Attacking()).trades())
        assertEquals(five.trades(), five.moves())

        val traded = five.after(five.trades().first())
        assertEquals(3 + 4, traded.reserve(ann).left)
        assertEquals(cavalry.take(2) to infantry, traded.hand(ann) to traded.traded)
        assertEquals(6, traded.nextSet)
        assertTrue(placing(ALBERTA) in traded.moves())
    }

    @Test
    fun twoMoreArmiesGoToTheFirstTerritoryTradedThatItsPlayerHolds() {
        val traded = start.with(PERU to 1, ALBERTA to 1).placing().holding(infantry).run { after(trades().single()) }

        assertEquals(listOf(3, 1), traded.counts(PERU, ALBERTA))
        assertEquals(1, start.with(ALBERTA to 1).placing().holding(infantry).run { after(trades().single()) }.count(PERU))
    }

    @Test
    fun aTurnThatTookAnythingEndsWithOneCard() {
        val none = start.with(ALASKA to 9).attacking(ALASKA, ALBERTA, isWon = false)
        val two = start.with(ALASKA to 9).attacking(ALASKA, ALBERTA).after(Say.moveAll).attacking(ALBERTA, ONTARIO).after(Say.moveAll)

        assertEquals(0, none.after(endTurn).hand(ann).size)
        assertEquals(1, two.after(endTurn).hand(ann).size)
        assertFalse(two.after(endTurn).hasTaken)
    }

    @Test
    fun theCardsTradedAreShuffledOnceTheDeckIsOut() {
        val drawn = start.with(ALASKA to 2).copy(hasTaken = true, deck = emptyList(), traded = infantry + cavalry).after(endTurn)

        assertEquals(listOf(1, 5, 0), listOf(drawn.hand(ann), drawn.deck, drawn.traded).map { it.size })
    }

    @Test
    fun nobodySeesWhichCardsAnotherHolds() {
        val route = Route(ALASKA, ALBERTA)

        for (phase in listOf(Phase.Placing(isStart = true), Phase.Attacking(route), Phase.Moving(route, least = 1), Phase.Fortifying())) {
            val held = start.with(ALASKA to 2).placing().copy(phase = phase).holding(infantry)
            val other = held.holding(cavalry)

            for (seat in listOf(bea, cy)) {
                assertEquals(Risk.view(held, seat), Risk.view(other, seat))
                assertEquals(held.moves(seat), other.moves(seat))
            }
        }
    }

    // Attacking

    @Test
    fun onlyTwoOrMoreArmiesAttackAndOnlyAcrossABorder() {
        val plays = start.with(ALASKA to 2, KAMCHATKA to 1).moves().filterIsInstance<Move.Play>()

        assertEquals((ALASKA.neighbors - KAMCHATKA).map { going(ALASKA, it) }.toSet(), plays.toSet())
    }

    @Test
    fun theFortiethAnniversaryMapHasNoBorderBetweenEastAfricaAndTheMiddleEast() {
        val both = start.with(EAST_AFRICA to 3, MIDDLE_EAST to 1)
        val across = start.with(EAST_AFRICA to 3)

        assertEquals(setOf(MIDDLE_EAST), both.reach(EAST_AFRICA))
        assertTrue(going(EAST_AFRICA, MIDDLE_EAST) in across.moves())
        assertEquals(emptySet<Territory>(), both.with(Risk.fortieth, true).reach(EAST_AFRICA))
        assertFalse(going(EAST_AFRICA, MIDDLE_EAST) in across.with(Risk.fortieth, true).moves())
    }

    @Test
    fun bothSidesRollAllTheDiceTheyCan() {
        fun dice(ours: Int, theirs: Int) = Risk.play(fight(ours, theirs), ann, going(ALASKA, ALBERTA)).run { attack.size to defense.size }

        assertEquals(listOf(1 to 1, 2 to 2, 3 to 2, 3 to 2), listOf(dice(2, 1), dice(3, 2), dice(4, 3), dice(9, 9)))
    }

    private val changing = Move.Flip(Piles.attack, Piles.attack, word = "Change dice")

    @Test
    fun theAttackerCanRollFewerDiceUntilTheTurnIsOver() {
        val ready = start.with(ALASKA to 2, ONTARIO to 9).placing(1).after(placing(ALASKA))
        assertEquals(listOf(3, 2, 1, 3), generateSequence(ready) { it.after(changing) }.take(4).map { it.lying().pieces.size }.toList())
        assertEquals(listOf("Attack or stop", "Attack with 2 dice", "Attack with 1 die"), generateSequence(ready) { it.after(changing) }.take(3).map { Risk.view(it, ann).ask }.toList())

        val one = ready.after(changing, changing)
        assertEquals(1, one.after(going(ONTARIO, ALBERTA)).attack.size)
        assertEquals(listOf(8, 1), one.attacking(ONTARIO, ALBERTA).counts(ONTARIO, ALBERTA))

        val again = one.attacking(ONTARIO, ALBERTA, isWon = false)
        assertEquals(1, again.after(Say.roll).attack.size)
        assertEquals("with armies for cards won", 1, again.placing(1, isStart = false).after(placing(ALASKA)).dice)
        assertEquals("in the next turn", 3, again.after(endTurn).dice)
    }

    private fun RiskState.lying() = Risk.view(this, ann).piles.single { it.id == Piles.attack }

    @Test
    fun diceLieReadyBlankUnfadedAndNotAsRolled() {
        val fought = fight(9, 9).attacking(ALASKA, ALBERTA, isWon = false)
        assertEquals(List(3) { fought.rolls }, fought.lying().rolls)

        val next = fought.after(endTurn)
        val attacking = next.after(placing(ALBERTA), Say.restHere)

        for ((state, count) in listOf(fought.after(changing) to 2, fought.after(changing, changing, changing) to 3, attacking to 3)) {
            assertEquals(List(count) { OddDie(DieShape.LARGE, Dye.RED) }, state.lying().pieces)
            assertEquals(emptySet<Int>() to emptyList<Int>(), state.lying().run { faded to rolls })
            assertEquals(emptyList<Int>(), state.defense)
        }

        assertEquals("not before anyone can attack", listOf(0, 0), listOf(Risk.start(3, Rules.DEFAULT, seed = 1), next).map { it.lying().pieces.size })
    }

    /** As they are known to be, of all the ways the dice can fall. */
    @Test
    fun theOddsAreThoseOfTheRealDice() {
        assertEquals(mapOf(0 to 2890, 1 to 2611, 2 to 2275), losses(3, 2))
        assertEquals(mapOf(0 to 855, 1 to 441), losses(3, 1))
        assertEquals(mapOf(0 to 295, 1 to 420, 2 to 581), losses(2, 2))
        assertEquals(mapOf(0 to 125, 1 to 91), losses(2, 1))
        assertEquals(mapOf(0 to 55, 1 to 161), losses(1, 2))
        assertEquals(mapOf(0 to 15, 1 to 21), losses(1, 1))
    }

    /** How often the attacker loses how many. */
    private fun losses(ours: Int, theirs: Int): Map<Int, Int> {
        val fight = fight(9, 9, Phase.Rolled(Route(ALASKA, ALBERTA)))
        val throws = (1..ours + theirs).fold(listOf(emptyList<Int>())) { all, _ -> all.flatMap { dice -> Die.faces.map { dice + it } } }

        return throws.groupingBy { dice ->
            val after = checkNotNull(Risk.onward(fight.copy(attack = dice.take(ours).sortedDescending(), defense = dice.drop(ours).sortedDescending())))
            assertEquals(minOf(ours, theirs), 18 - after.count(ALASKA) - after.count(ALBERTA))

            9 - after.count(ALASKA)
        }.eachCount()
    }

    @Test
    fun everyRollIsAnother() {
        val rolls = generateSequence(fight(50, 50).after(Say.roll)) { it.after(Say.roll) }.take(5).map { it.attack to it.defense }.toList()

        assertTrue("$rolls", rolls.distinct().size > 2)
    }

    @Test
    fun anAttackCanGoOnWhileTwoArmiesAreLeft() {
        val on = fight(4).attacking(ALASKA, ALBERTA, isWon = false)
        assertEquals(Phase.Attacking(Route(ALASKA, ALBERTA)), on.phase)
        assertEquals(listOf(Say.roll, endTurn), on.moves().filterIsInstance<Move.Say>())
        assertEquals(listOf(Say.roll, Say.blitz, Say.fortify, endTurn), on.with(ALASKA to 4, KAMCHATKA to 1).moves().filterIsInstance<Move.Say>())

        assertEquals("Attack from Alaska again?", Risk.view(on, ann).ask)

        val view = Risk.view(on, bea).piles.associateBy { it.id }
        assertEquals(listOf(Glow.MOVED, Glow.THREATENED), listOf(ALASKA, ALBERTA).map { view.getValue(it.pile).glow[0] })
        assertEquals(listOf(setOf(0, 1, 2), emptySet()), listOf(Piles.attack, Piles.defense).map { view.getValue(it).faded })

        val over = start.with(ALASKA to 2, ONTARIO to 9).attacking(ALASKA, ALBERTA, isWon = false)
        assertFalse(Say.roll in over.moves())
    }

    @Test
    fun asManyArmiesMoveInAsDiceWereRolledAndAllButOneCan() {
        val taken = start.with(ALASKA to 9).attacking(ALASKA, ALBERTA)
        assertEquals(listOf(6, 3), taken.counts(ALASKA, ALBERTA))
        assertEquals(listOf(touching(ALBERTA), Say.moveHalf, Say.moveAll, Say.done), taken.moves())
        assertEquals("Move more to Alberta?", Risk.view(taken, ann).ask)

        assertEquals(taken, taken.after(touching(ALBERTA), touching(ALASKA)))
        assertEquals(listOf(1, 8), taken.after(Say.moveAll).counts(ALASKA, ALBERTA))
        assertEquals(listOf(3, 6), taken.after(Say.moveHalf).counts(ALASKA, ALBERTA))
        assertFalse(Say.moveHalf in taken.after(*Array(3) { touching(ALBERTA) }).moves())
        assertEquals(Phase.Attacking(), taken.after(Say.done).phase)
        assertEquals(Phase.Attacking(), start.with(ALASKA to 2).attacking(ALASKA, ALBERTA).phase)
    }

    @Test
    fun aBlitzRollsUntilItWinsOrHasThreeArmiesLeftAndIsSoonOver() {
        val ends = (1L..50).map { seed ->
            val on = fight(100, 110).copy(seed = seed)
            val steps = generateSequence(Risk.play(on, ann, Say.blitz), Risk::onward).toList()
            assertTrue("${steps.size}", steps.size in 5..12)

            assertEquals(setOf("attacks Alberta from Alaska"), steps.dropLast(1).map { it.notice?.text }.toSet())

            steps.last().also {
                assertTrue(it.owner(ALBERTA) == ann || it.count(ALASKA) <= 3)
                assertEquals(if (it.owner(ALBERTA) == ann) "takes Alberta from {1}" else "kills ${110 - it.count(ALBERTA)}, loses ${100 - it.count(ALASKA)}", it.notice?.text)
            }
        }

        assertEquals(setOf(ann, bea), ends.map { it.owner(ALBERTA) }.toSet())
    }

    private fun picking(ours: Int, theirs: Int) = fight(ours, theirs).with(Risk.defense, true)

    @Test
    fun theDefenderPicksTheirDiceOnceTheySeeTheAttackWhereTheyDo() {
        val asked = Risk.play(picking(4, 3), ann, Say.roll)
        fun RiskState.dice() = Risk.view(this, ann).piles.filter { it.id in listOf(Piles.attack, Piles.defense) }

        assertEquals(listOf(emptyList(), listOf(Say.dice(1), Say.dice(2)), emptyList()), asked.contenders.seats.map { asked.moves(it) })
        assertEquals(listOf("", "Defend Alberta with how many?", ""), asked.contenders.seats.map { Risk.view(asked, it).ask })
        assertEquals(setOf(bea), Risk.waitingOn(asked, setOf(bea)))
        assertEquals(null, Risk.onward(asked))
        assertEquals(listOf(3, 0), asked.dice().map { it.pieces.size })
        assertTrue(asked.dice().all { it.faded.isEmpty() })

        for (dice in 1..2) {
            val rolled = Risk.play(asked, bea, Say.dice(dice))
            assertEquals(asked.dice().first(), rolled.dice().first())
            assertEquals(dice, rolled.defense.size)

            val fought = checkNotNull(Risk.onward(rolled))
            assertEquals(7 - dice, fought.counts(ALASKA, ALBERTA).sum())
            assertEquals(Phase.Attacking(Route(ALASKA, ALBERTA)), fought.phase)
        }
    }

    @Test
    fun theDefenderIsNotAskedWhereItMakesNoDifference() {
        fun RiskState.defense() = Risk.play(this, ann, Say.roll).defense.size

        assertEquals(0, picking(3, 2).defense())
        assertEquals(listOf(2, 1), listOf(picking(2, 2), picking(9, 1)).map { it.defense() })
        assertEquals(listOf(2, 2), listOf(picking(9, 9).with(ALBERTA to 9, owner = null), fight(9, 9)).map { it.defense() })
    }

    @Test
    fun aBlitzAsksTheDefenderEachTimeAndGoesOnByItself() {
        val ends = (1L..50).map { seed ->
            val on = picking(20, 20).copy(seed = seed)
            val steps = generateSequence(Risk.play(on, ann, Say.blitz)) { Risk.onward(it) ?: it.moves(bea).lastOrNull()?.let { dice -> Risk.play(it, bea, dice) } }.toList()
            val (asked, others) = steps.dropLast(1).partition { it.mover == bea }

            assertTrue("${asked.size}", asked.size > 8)
            assertTrue(others.all { it.mover == null })
            steps.last().also { assertTrue(it.owner(ALBERTA) == ann || it.count(ALASKA) <= 3) }
        }

        assertEquals(setOf(ann, bea), ends.map { it.owner(ALBERTA) }.toSet())
    }

    // Being out

    @Test
    fun whoeverLosesTheirLastTerritoryIsOutAndLosesTheirCardsToo() {
        val before = start.with(GREENLAND to 9).holding(infantry.take(1), emptyList(), cavalry)
        val out = before.attacking(GREENLAND, ICELAND)

        assertEquals(setOf(ann, bea), out.contenders.stillIn)
        assertEquals(infantry.take(1) + cavalry to emptyList<RiskCard>(), out.hand(ann) to out.hand(cy))
        assertEquals(listOf(setOf(cy)), out.outs())
        assertEquals(Phase.Attacking(), out.after(Say.done).phase)
        assertEquals(bea, out.after(Say.done, endTurn).turn)
        assertEquals(ann, out.after(Say.done, endTurn).copy(phase = Phase.Attacking()).after(endTurn).turn)
    }

    private fun RiskState.outs() = Risk.view(this, ann).facts.filter { it.label == "out" }.map { it.seats }

    @Test
    fun withMoreThanFiveCardsTheyAreTradedAtOnceUntilFewAreLeft() {
        val won = start.with(GREENLAND to 9).holding(infantry + cavalry.take(1), emptyList(), cavalry.drop(1) + artillery + wild).attacking(GREENLAND, ICELAND).after(Say.done)
        assertEquals(Phase.Placing(isStart = false), won.phase)
        assertEquals(10, won.hand(ann).size)

        val traded = generateSequence(won) { state -> state.trades().firstOrNull()?.let { state.after(it) } }.last()
        assertEquals(4, traded.hand(ann).size)

        val on = traded.after(placing(GREENLAND), Say.restHere)
        assertEquals(Phase.Attacking(), on.phase)
        assertEquals(5, on.after(endTurn).hand(ann).size)

        val five = start.with(GREENLAND to 9).holding(infantry, emptyList(), cavalry.take(2)).attacking(GREENLAND, ICELAND).after(Say.done)
        assertEquals(Phase.Attacking(), five.phase)
    }

    @Test
    fun theLastOneLeftWins() {
        val won = start.copy(armies = start.armies.mapValues { Army(ann, 9) } + (ICELAND to Army(cy)), contenders = start.contenders.without(setOf(bea))).attacking(GREENLAND, ICELAND)

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(cy), setOf(bea))), Risk.outcome(won))
        assertEquals(emptyList<Move>(), won.moves())
    }

    @Test
    fun nobodysArmyNeedNotBeBeaten() {
        val two = start.copy(armies = Territory.entries.associateWith { Army(null, 3) } + (ICELAND to Army(bea)) + (GREENLAND to Army(ann, 9)), reserves = List(2) { Reserve() }, hands = List(2) { emptyList() }, contenders = Contenders(2))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea))), Risk.outcome(two.attacking(GREENLAND, ICELAND)))
        assertEquals(null, Risk.outcome(two.with(Territory.GREAT_BRITAIN to 1, owner = bea).attacking(GREENLAND, ICELAND)))
    }

    @Test
    fun thirtyTerritoriesWinWhereTheyDo() {
        val most = (Territory.entries - ICELAND - ALBERTA).take(29).associateWith { Army(ann, 9) }
        val state = start.copy(armies = start.armies + most)

        assertEquals(null, Risk.outcome(state.attacking(ALASKA, ALBERTA)))

        val won = state.with(Risk.thirty, true).attacking(ALASKA, ALBERTA)
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea), setOf(cy))), Risk.outcome(won))
        assertEquals(emptyList<Set<Seat>>(), won.outs())
    }

    // Fortifying

    @Test
    fun armiesMoveOnceThroughTheirOwnTerritoriesOrOnlyToTheNext() {
        val held = start.with(VENEZUELA to 5, PERU to 1, ARGENTINA to 1, CHINA to 1, SIAM to 1, EGYPT to 3)
        fun RiskState.targets() = after(Say.fortify).moves().filterIsInstance<Move.Play>()

        assertEquals(setOf(going(VENEZUELA, PERU), going(VENEZUELA, ARGENTINA)), held.targets().toSet())
        assertEquals(listOf(going(VENEZUELA, PERU)), held.with(Risk.anywhere, false).targets())
        assertFalse(Say.fortify in start.with(EGYPT to 3, CHINA to 1, SIAM to 1).moves())

        val moving = held.after(Say.fortify, going(VENEZUELA, ARGENTINA))
        assertEquals(listOf(4, 2), moving.counts(VENEZUELA, ARGENTINA))

        val moved = moving.after(touching(ARGENTINA), Say.done)
        assertEquals(listOf(3, 3), moved.counts(VENEZUELA, ARGENTINA))
        assertEquals(bea, moved.turn)
    }

    @Test
    fun allOfItCanBeTakenBackEvenToAnAttack() {
        for (armies in listOf(2, 5)) {
            val attacking = start.with(VENEZUELA to armies, PERU to 1).copy(phase = Phase.Attacking(Route(VENEZUELA, BRAZIL)))
            val moving = attacking.after(Say.fortify, going(VENEZUELA, PERU))

            assertTrue(Say.done in moving.moves())
            assertEquals(attacking, moving.after(touching(VENEZUELA), Say.back))
        }
    }

    // Its numbers

    @Test
    fun theArmiesThatOneSideLosesTheOtherKills() {
        val last = start.with(*Territory.entries.map { it to 1 }.toTypedArray()).with(ALASKA to 30).with(ALBERTA to 8, owner = bea)
            .copy(phase = Phase.Attacking(Route(ALASKA, ALBERTA)), contenders = Contenders(3).without(setOf(cy)))
        val lost = 30 - last.after(Say.blitz).counts(ALASKA, ALBERTA).sum()
        val results = Risk.results(last, players = 3, ann to Say.blitz)

        assertTrue(lost > 0)
        assertEquals(listOf(8, lost, 0), results.line("Armies killed"))
        assertEquals(listOf(lost, 8, 0), results.line("Armies lost"))
        assertEquals(listOf(1, 0, 0), results.line("Territories taken"))
    }

    @Test
    fun aSeatResignsBeforeItPlacesAnythingAndTheOthersPlaceByTheirTerritories() {
        val placing = start.with(ALASKA to 1, PERU to 1).placing()

        assertEquals(listOf(ann), Risk.matchFrom(placing, players = 3).mayResign)
        assertEquals(emptyList<Seat>(), Risk.matchFrom(placing.after(placing(PERU)), players = 3).mayResign)
        assertEquals(listOf(setOf(bea), setOf(ann), setOf(cy)), Risk.matchFrom(placing, players = 3).resigning(listOf(ann, cy)).outcome?.places)
    }
}
