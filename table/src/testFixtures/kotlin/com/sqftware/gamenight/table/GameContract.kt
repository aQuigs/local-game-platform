package com.sqftware.gamenight.table

import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks a match, and is told what to call it should it fail. */
typealias MatchCheck<S> = (match: Match<S>, told: String) -> Unit

/**
 * What every game must hold to, whatever its rules. A game's tests extend this, and it plays the game at random at every
 * table size and under every choice of each house rule.
 */
abstract class GameContract<S>(private val game: Game<S>) {
    /** One whole game: [matches] plays it afresh each time it is walked, from the deal to the end. */
    protected class Playthrough<S>(val description: String, val players: Int, val rules: Rules, val matches: Sequence<Match<S>>)

    /** Seeds tried at every table size and rule choice; each deals another game and picks other moves. */
    protected open val seeds: LongRange = 1L..5L

    /** The rules that the choices of [option] are tried with, for one that changes nothing on its own. */
    protected open fun alongside(option: RuleOption<*>): Rules = Rules.DEFAULT

    /** The choices of house rules that no game played at random comes to, each as the contract names it. The game's own tests show what they change. */
    protected open val beyondRandomPlay: Set<String> = emptySet()

    /** A game still going after this many moves counts as one that never ends. */
    protected open val moveLimit = 100_000

    /**
     * The move a seat makes, shown [snapshot]: any it is offered, each as likely as another. The player the contract plays
     * with has to be able to end the game, and one that plays at random cannot be relied on to in a game where shedding
     * cards takes some sense. Such a game's tests give the player that sense here, from what its seat sees and no more,
     * and still let it make every kind of legal move.
     */
    protected open fun choose(snapshot: Snapshot, random: Random): Move = snapshot.moves.random(random)

    /** Made together of each match of [playthrough], since playing takes longer than checking. */
    protected open fun checks(playthrough: Playthrough<S>): List<MatchCheck<S>> = listOf(
        theSameSeedAndMovesGiveTheSameGame(playthrough),
        ::theEndPlacesEverySeatOnceAndLeavesNoMoves,
        ::aPlaceAheadOfOneThatCameToTheSameNamesItsTiebreaker,
        ::aGamePlayedForMoneyTellsWhatEachSeatIsLeftWith,
        ::theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver,
        ::everySeatSeesTheSameCardsInAGameWithoutHands,
        ::aGameWithNoChoicesNeverOffersASeatTwoMoves,
        ::nobodyPutsAResultAwayForTheOthers,
        ::seatsReachForOnePileAtOnceOnlyInAGameOfHandsOrWithoutTurns,
        ::aPileOverAnotherLiesAloneOnOneThatLiesAtTheSameSeat,
        ::noTwoPilesAreInTheSamePlaceOnABoard,
        ::aPileAroundAnotherIsARowOrAChainAloneInItsDirectionFromASquaredUpPileOfTheSameOwner,
        ::aChainAroundNothingIsItsOwnersOnlyOneBesideOneOtherPile,
        ::everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice,
        ::whereMovesAreHiddenEveryLegalOneThatMovesAPieceIsAmongThoseToTry,
    )

    @Test
    fun everyMatchHoldsToTheContract() {
        val results = playthroughs().mapNotNull { playthrough ->
            val checks = checks(playthrough)
            var last: Match<S>? = null

            playthrough.everyMatch { match, told ->
                checks.forEach { it(match, told) }
                last = match
            }
            last?.run { results(lasted = List(version) { 1.seconds }) }
        }

        everyNumberTheGameTellsComesToSomethingInSomeGame(results)
    }

    private fun theSameSeedAndMovesGiveTheSameGame(playthrough: Playthrough<S>): MatchCheck<S> {
        val again = playthrough.matches.iterator()

        return { match, told -> assertEquals(told, match.state, again.next().state) }
    }

    fun theEndPlacesEverySeatOnceAndLeavesNoMoves(match: Match<S>, told: String) {
        val places = match.outcome?.places ?: return

        assertEquals(told, match.seats, places.flatten().sortedBy { it.index })
        assertTrue("$told: a place with no seat in it", places.none { it.isEmpty() })
        assertEquals("$told: moves left after the end", emptySet<Seat>(), match.able)
    }

    /** Or the result shows two places alike, and nobody can tell why one is ahead. */
    fun aPlaceAheadOfOneThatCameToTheSameNamesItsTiebreaker(match: Match<S>, told: String) {
        val (places, tiebreaks) = match.outcome ?: return
        val scores = places.map(match.snapshot(match.seats.first()).view::scoreOf)

        for ((place, score) in scores.dropLast(1).withIndex()) {
            assertTrue("$told: $score in both place $place and the next, with no Tiebreaker", score == null || score != scores[place + 1] || place in tiebreaks)
        }
    }

    fun aGamePlayedForMoneyTellsWhatEachSeatIsLeftWith(match: Match<S>, told: String) {
        val places = match.outcome?.places ?: return
        val takings = match.takings

        assertEquals("$told: has takings", game.category in setOf(GameCategory.SHOWS, GameCategory.GAMBLING), takings != null)
        if (takings == null) return

        assertTrue("$told: $takings", takings.each.size == match.seats.size && takings.each.all { it >= 0 })
        places.zipWithNext().forEach { (ahead, behind) -> assertTrue("$told: $takings for $places", ahead.minOf { takings.each[it.index] } >= behind.maxOf { takings.each[it.index] }) }
    }

    /** Checks that nobody who does not peek could tell the state of [match] from [other]. */
    protected fun assertAlikeWithoutAPeek(match: Match<S>, other: S, told: String) = match.seats.forEach { seat ->
        val (shown, instead) = listOf(match.state, other).map { state ->
            val view = game.view(state, seat)

            view.copy(piles = view.piles.map { it.copy(secret = emptyList()) }, facts = view.facts.filterNot { it.isSecret }) to game.legalMoves(state, seat).filterNot(view::isSecret)
        }

        assertEquals("$told, $seat", shown, instead)
    }

    fun theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver(match: Match<S>, told: String) {
        if (match.onward == null) {
            assertEquals("$told: waits on seats that cannot move", emptySet<Seat>(), match.toAct - match.able)
            assertTrue("$told: waits on ${match.toAct}", match.timer != null || (match.outcome == null) == match.toAct.isNotEmpty())
        }
    }

    @Test
    fun everyHouseRuleHasAKeyOfItsOwn() {
        val keys = game.options.map { it.key }

        assertEquals(keys.distinct(), keys)
    }

    @Test
    fun theGameSaysHowItIsPlayedUnderEachHouseRule() {
        // Showing moves changes nothing about how it is played
        val said = ruleChoices().filterNot { (_, rules) -> rules[showMoves] }.map { (ruleName, rules) -> ruleName to game.howToPlay(rules) }

        for ((ruleName, text) in said) {
            assertTrue("${game.name}, $ruleName: $text", text.isNotEmpty() && text.none { it.isBlank() })
            assertEquals("${game.name}: played alike", listOf(ruleName), said.filter { it.second == text }.map { it.first })
        }
    }

    @Test
    fun everyChoiceOfAHouseRuleChangesWhatSeatsSeeOrMayDo() {
        val idle = game.options.flatMap { option -> option.otherChoices().filter { (ruleName, rules) -> ruleName !in beyondRandomPlay && playAlike(rules, alongside(option)) } }

        assertEquals("${game.name}: plays as it does without", emptyList<String>(), idle.map { it.first })
    }

    private fun playAlike(some: Rules, others: Rules) = game.players.all { players ->
        seeds.all { seed ->
            // Null for the end, since one game may be as the other for as long as it lasts
            fun shown(rules: Rules) = playAtRandom(game.name, players, rules, seed).map { match -> match.seats.map(match::snapshot) } + null

            shown(some).zip(shown(others)).all { (one, other) -> one == other }
        }
    }

    @Test
    fun seatsSeeDifferentCardsInAGameThatHasHands() {
        if (game.hasHands) assertTrue(game.name, playthroughs().any { it.matches.any(::seatsSeeDifferentCards) })
    }

    fun everySeatSeesTheSameCardsInAGameWithoutHands(match: Match<S>, told: String) {
        if (!game.hasHands) assertFalse(told, seatsSeeDifferentCards(match))
    }

    private fun seatsSeeDifferentCards(match: Match<S>): Boolean {
        val views = match.seats.map { match.snapshot(it).view }
        val seen = views.flatMap { it.peeked.piles }.groupBy({ it.id }, { it.pieces })

        // A pile that only some see is laid out for them to choose from, unless it has secrets or is a seat's own
        return views.any { it.hasSecrets } || seen.any { (id, each) -> each.distinct().size > 1 || id.seat != null && each.size < views.size && each.any { it.isNotEmpty() } }
    }

    fun aGameWithNoChoicesNeverOffersASeatTwoMoves(match: Match<S>, told: String) {
        if (game.hasChoices) return

        match.seats.forEach { assertTrue("$told, $it", match.snapshot(it).moves.size <= 1) }
    }

    fun nobodyPutsAResultAwayForTheOthers(match: Match<S>, told: String) = listOf(nextHand, nextRound).forEach { next ->
        val seeing = match.seats.filter { next in match.snapshot(it).moves }

        if (seeing.size > 1) {
            val one = checkNotNull(match.play(seeing.first(), next, match.version))

            assertTrue(told, seeing.drop(1).all { next in one.snapshot(it).moves })
        }
    }

    fun seatsReachForOnePileAtOnceOnlyInAGameOfHandsOrWithoutTurns(match: Match<S>, told: String) {
        if (game.hasHands || !game.takesTurns) return

        val reached = match.seats.flatMap { seat -> match.snapshot(seat).moves.filterIsInstance<Move.Take>().map { it.from }.distinct() }
        assertEquals(told, reached.distinct(), reached)
    }

    /** The app draws only one of them. */
    fun noTwoPilesAreInTheSamePlaceOnABoard(match: Match<S>, told: String) {
        val places = match.snapshot(match.seats.first()).view.piles.map { it.place }.filterIsInstance<PilePlace.Cell>()

        assertEquals(told, places.distinct(), places)
    }

    /** A table screen draws such a pile with the one it lies on, so over any other, as a hand that its own player sees, it would not be drawn at all. */
    fun aPileOverAnotherLiesAloneOnOneThatLiesAtTheSameSeat(match: Match<S>, told: String) {
        val piles = match.snapshot(match.seats.first()).view.piles
        val over = piles.mapNotNull { pile -> (pile.place as? PilePlace.Over)?.let { pile to it.pile } }

        for ((pile, under) in over) {
            val lies = piles.any {
                val isUnseenHand = it.layout == PileLayout.SPREAD && it.pieces.all { piece -> piece == null } && it.id.seat != match.seats.first()

                it.id == under && it.id.seat == pile.id.seat && it.place == PilePlace.AtSeat && (it.layout in setOf(PileLayout.STACK, PileLayout.ROW) || isUnseenHand)
            }
            assertTrue("$told: ${pile.id} over $under", lies)
        }
        assertEquals(told, over.size, over.distinctBy { (_, under) -> under }.size)
    }

    /** As for a pile over another. */
    fun aPileAroundAnotherIsARowOrAChainAloneInItsDirectionFromASquaredUpPileOfTheSameOwner(match: Match<S>, told: String) {
        val piles = match.snapshot(match.seats.first()).view.piles
        val around = piles.mapNotNull { pile -> (pile.place as? PilePlace.Around)?.let { pile to it } }

        for ((pile, place) in around) {
            val lies = piles.any { it.id == place.pile && it.id.seat == pile.id.seat && it.place == PilePlace.AtSeat && it.layout == PileLayout.STACK }
            val chained = pile.layout == PileLayout.CHAIN && place.direction in setOf(Direction.LEFT, Direction.RIGHT)
            assertTrue("$told: ${pile.id} around ${place.pile}", lies && (pile.layout == PileLayout.ROW || chained))
        }
        assertEquals(told, around.size, around.distinctBy { (_, place) -> place }.size)
    }

    /** As a table lays out a row for each seat. */
    fun aChainAroundNothingIsItsOwnersOnlyOneBesideOneOtherPile(match: Match<S>, told: String) {
        val view = match.snapshot(match.seats.first()).view
        val (straight, others) = view.piles.partition { it.layout == PileLayout.CHAIN && it.place !is PilePlace.Around }
        val owners = straight.map { it.id.seat }
        val beside = others.filter { it.id.seat != null && it.id.seat in owners }

        for (piles in listOf(straight, beside)) {
            assertTrue("$told: $piles", piles.all { it.place == PilePlace.AtSeat } && piles.distinctBy { it.id.seat } == piles)
        }
        assertTrue(told, straight.isEmpty() || view.sheet == null)
    }

    // What the slow checks turn on, so that each is made once
    private val tried = mutableSetOf<Any>()

    fun everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice(match: Match<S>, told: String) {
        for (seen in match.able.map(match::snapshot)) {
            val shown = seen.view.piles.associate { it.id to it.pieces }

            fun PileId.holds(positions: List<Int>) = shown[this]?.let { cards -> positions.all { it in cards.indices } } == true

            val amiss = seen.moves.filterNot { move ->
                when (move) {
                    is Move.Flip -> move.from in shown && move.to in shown
                    is Move.Play -> move.from.holds(move.positions) && move.to in shown
                    is Move.Arrange -> move.pieces.all { it.pile.holds(listOf(it.position)) } && move.to.all(shown::containsKey)
                    is Move.Take -> move.from in shown && move.to in shown
                    is Move.Swap -> move.from.holds(listOf(move.position)) && move.with.holds(listOf(move.other))
                    is Move.Say -> true
                    is Move.Roll -> move.pile.holds(move.kept)
                    is Move.Score -> seen.view.sheet?.lines.orEmpty().any { it.label == move.line }
                    is Move.Point -> move.seat in match.seats
                    is Move.Write -> move.text.isEmpty() || move.covers(move)
                    is Move.Flick -> move.pile in shown
                }
            }
            assertEquals(told, emptyList<Move>(), amiss)

            // What a touch does turns on the pieces too, and a table is stuck where the only move there is cannot be made
            if (seen.moves.size == 1 || tried.add(seen.moves to seen.view.piles.filter { it.isNamed }.map { it.id })) {
                val times = seen.moves.groupingBy { it }.eachCount()
                val many = seen.moves.filter { it is Move.Play && it.most != null || it is Move.Arrange || it is Move.Roll || it is Move.Write || it is Move.Flick }
                assertEquals("$told: more than one choice covers", emptyList<Move>(), seen.moves.filter { move -> times.getValue(move) > 1 || many.any { it != move && it.covers(move) } })
                assertEquals("$told: no touch makes", emptyList<Move>(), ByTouch(seen.view, seen.moves).beyondReach())
            }
        }
    }

    /** Or the table would offer it apart from the others, for all to see that it is legal. */
    fun whereMovesAreHiddenEveryLegalOneThatMovesAPieceIsAmongThoseToTry(match: Match<S>, told: String) {
        for (seat in match.able) {
            val offered = match.snapshot(seat)
            val tries = if (offered.view.hidesMoves) game.tries(match.state, seat) else emptyList()
            if (tries.isEmpty()) continue

            assertTrue("$told: says nothing of showMoves", showMoves in game.options)
            assertEquals("$told, $seat", emptyList<Move>(), offered.moves.drop(tries.size).filter { it !is Move.Say && it !is Move.Point })
        }
    }

    /** The numbers of [Game.stats] that no game played at random comes to. The game's own tests show that they are right. */
    protected open val statsBeyondRandomPlay: Set<String> = emptySet()

    /** So that a game never lists a number that nobody will see. */
    private fun everyNumberTheGameTellsComesToSomethingInSomeGame(results: List<Results>) {
        val stats = game.stats
        val labels = stats.own.map { it.label } + stats.totals.map { it.many } + listOfNotNull(stats.rounds?.many)
        val told = results.flatMap { result -> result.lines.map { it.label } + result.totals.map { it.many } }.toSet()

        assertEquals("${game.name}: two alike", labels.distinct(), labels)
        assertEquals("${game.name}: never comes to anything", emptySet<String>(), labels.toSet() - told - statsBeyondRandomPlay)
        assertTrue("${game.name}: a number without a name", labels.none { it.isBlank() })
        assertEquals("${game.name}: too long to show", emptyList<String>(), (labels + listOfNotNull(stats.rounds?.label, stats.race?.label)).filter { it.length > Results.LONGEST_LABEL })
        assertTrue("${game.name}: no chart of its points", stats.rounds?.points == null && stats.race == null || results.any { it.chart != null })
    }

    /** Runs [check] on every match of every playthrough. */
    fun everyMatch(check: MatchCheck<S>) = playthroughs().forEach { it.everyMatch(check) }

    private fun Playthrough<S>.everyMatch(check: MatchCheck<S>) = matches.forEach { check(it, "$description, version ${it.version}") }

    /** So that a device is turned away at the door, and not in the middle of a game. */
    @Test
    fun everyDeviceLetInKnowsAllThatTheGameShows() {
        val newer = playthroughs().distinctBy { it.players to it.rules }.flatMapTo(sortedSetOf()) { playthrough ->
            playthrough.matches.flatMap { match -> match.seats.flatMap { match.snapshot(it).wordsAfter(game.wire) } } + game.worths(playthrough.rules).wordsAfter(game.wire)
        }

        assertEquals("${game.name}: newer than its wire, ${game.wire}", sortedSetOf<String>(), newer)
    }

    /** A vote names the category of each game, by its medium, to everyone at the table, all of whom can show those games. */
    @Test
    fun whoeverCanShowTheGameKnowsWhatItIsListedUnder() = game.category.medium.let { assertTrue("$it", WIRE_WORDS.getValue("PieceKind.$it").since <= game.wire) }

    protected fun playthroughs(): List<Playthrough<S>> = buildList {
        for (players in game.players) {
            for ((ruleName, rules) in ruleChoices()) {
                // The same games, but for what the table shows of them
                val isShown = rules[showMoves]
                if (isShown && players != game.players.first) continue

                for (seed in if (isShown) seeds.take(1) else seeds) {
                    val description = "${game.name}, $players players, $ruleName, seed $seed"
                    add(Playthrough(description, players, rules, playAtRandom(description, players, rules, seed)))
                }
            }
        }
    }

    /** The defaults, then each other choice of each option on its own; trying every combination would grow too fast. */
    private fun ruleChoices(): List<Pair<String, Rules>> =
        listOf("default rules" to Rules.DEFAULT) + game.options.flatMap { it.otherChoices() }

    private fun <T : Any> RuleOption<T>.otherChoices(): List<Pair<String, Rules>> =
        choices.filter { it != default }.map { "$key=$it" to alongside(this).with(this, it) }

    /**
     * Ends at the first match with an outcome, and fails rather than end any other way. It also fails a game whose move
     * changes the state it was given, which every walk would otherwise read as the same game played twice.
     */
    private fun playAtRandom(description: String, players: Int, rules: Rules, seed: Long) = sequence {
        val random = Random(seed)
        var match = Match.start(game, players, rules, seed)
        yield(match)

        while (match.outcome == null) {
            if (match.version >= moveLimit) {
                throw AssertionError("$description: still going after $moveLimit moves")
            }

            val onward = match.onward
            if (onward != null) {
                match = onward
                yield(match)
                continue
            }

            if (match.toAct.isEmpty() && match.timer == null) {
                throw AssertionError("$description: not over, yet it waits on nobody at version ${match.version}")
            }

            if (match.isTimeUp(random)) {
                match = match.timeUp()
                yield(match)
                continue
            }

            val seat = match.able.random(random)
            val offered = match.snapshot(seat)
            val move = choose(if (offered.view.hidesMoves) offered.copy(moves = game.legalMoves(match.state, seat)) else offered, random)
            val before = match
            val unchanged = before.state.hashCode()

            match = before.play(seat, move, before.version) ?: throw AssertionError("$description: a legal move was refused")
            if (before.state.hashCode() != unchanged) {
                throw AssertionError("$description: the move to version ${match.version} changed the state it was played on")
            }
            yield(match)
        }
    }
}

/** Whether the time of its timer, if it has one, is up by chance, or because nobody can move until it is: one so short that it is never waited for is up as often as not. */
fun Match<*>.isTimeUp(random: Random): Boolean = timer?.let { able.isEmpty() || random.nextInt(if (it < 1.seconds) 2 else 20) == 0 } == true
