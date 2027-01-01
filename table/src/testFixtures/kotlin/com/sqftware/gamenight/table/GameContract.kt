package com.sqftware.gamenight.table

import java.util.Collections
import java.util.IdentityHashMap
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeFalse
import org.junit.Test

/** For a test that plays whole games, as those take most of the rules' test time: the commit hook leaves them to CI by `-Pquick`. */
fun leaveToCiWhenQuick() = assumeFalse("Left to CI", System.getProperty("quick").toBoolean())

/** Whether it has all night, by `-Pthorough`, so that nothing is left out to be quick. */
val isThorough = System.getProperty("thorough").toBoolean()

/** A couple of sentences, which a pop-up shows beside a few moves of the game. */
private const val LONGEST_OVERVIEW = 200

/** How much of a game is looked at where that will do, as of more than it is meant for, since each move is checked for every seat: past the deal and once or twice around. That it ends is in `SomeSenseTest`. */
private const val OPENING = 200

/** How many looks at a match, one for each seat, are enough where nothing is left to see: a few seconds' worth of most games, and none where a run [isThorough]. */
private val ENOUGH = if (isThorough) Int.MAX_VALUE else 10_000

/** Whether what takes long to check is checked of this: all of a game's opening, and then often enough, as one move changes little of what the last had. */
private val Match<*>.isLookedInto get() = isThorough || version < 50 || version % 7 == 0

/** How a plain object is written, by where it is in memory. A saved game is known again by how its state is written. */
private val WRITTEN_BY_PLACE = Regex("@[0-9a-f]{5,8}\\b")

/** Checks a match, and is told what to call it should it fail. */
typealias MatchCheck<S> = (match: Match<S>, told: String) -> Unit

/**
 * What every game must hold to, whatever its rules. A game's tests extend this, and it plays the game at random at every
 * table size and under every choice of each house rule.
 */
abstract class GameContract<S>(private val game: Game<S>) {
    /** One whole game: [matches] plays it afresh each time it is walked, from the deal to the end. */
    protected class Playthrough<S>(val description: String, val players: Int, val rules: Rules, val matches: Sequence<Match<S>>) {
        fun opening() = Playthrough(description, players, rules, matches.take(OPENING))
    }

    /** Seeds that each deal another game and pick other moves, a round of play by each ([rounds]). */
    protected open val seeds: LongRange = 1L..5L

    /** What it is played by, but for the one choice that is tried. Where some choice makes nearly another game of it, that has tests of its own by this. */
    protected open val usual: Rules = Rules.DEFAULT

    /** The house rules whose choices are tried. */
    protected open val options: List<RuleOption<*>> = game.options

    /** The rules that the choices of [option] are tried with, for one that changes nothing on its own. */
    protected open fun alongside(option: RuleOption<*>): Rules {
        val offered = checkNotNull(usualWhere(option, isOffered = true)) { "${option.key} is never offered" }

        // Enough for every choice of it
        return (option as? RuleOption.Pick)?.part?.run { offered.with(whole, whole.choices.max()) } ?: offered
    }

    /** Each number of players whose games are played to the end. */
    protected val usualSizes: List<Int> = game.sizes.filter { it <= game.mostPlayed }

    /** The table sizes at which [rules] other than the [usual] are played: every one of the [usualSizes], but where games are long, as few as show all that they change. Another buy-in alone changes little but the sums. */
    protected open fun sizes(rules: Rules): Iterable<Int> = if (rules.with(buyInOption, usual[buyInOption]) == usual) listOf(usualSizes.last()) else usualSizes

    /** The choices of house rules that no game played at random comes to, each as the contract names it. The game's own tests show what they change. */
    protected open val beyondRandomPlay: Set<String> = emptySet()

    /** Whether who is on a side is a secret, for nobody to pick one before the deal. */
    protected open val hasSecretSides: Boolean = false

    /** All that [seat] may look at whenever it likes, its own table too, in a game where each has one that the others may look at. None of it is a secret from it. */
    protected open fun inReach(state: S, seat: Seat): List<TableView> = emptyList()

    /** A game still going after this many moves counts as one that never ends. */
    protected open val moveLimit = 100_000

    /**
     * The move a seat makes, shown [snapshot]: any it is offered, each as likely as another, but that it seldom cashes out until it is
     * late. The player the contract plays with, [next], makes its moves by this. It has to be able to end the game, and one that plays at
     * random cannot be relied on to in a game where shedding cards takes some sense. Such a game's tests give the player that sense here,
     * from what its seat sees and no more, and still let it make every kind of legal move. While time runs, it may make none and wait
     * until that is up.
     */
    protected open fun choose(snapshot: Snapshot, random: Random): Move? = snapshot.goingHome(random) ?: snapshot.mostlyStaying(random)

    /**
     * Which seat moves next, and how, or null to wait until time is up: one of the [movers], each as likely as another, and what [choose]
     * makes of what it is offered. A game where no seat can tell what to do from what it sees, as Mao, where nobody is told whose turn it is,
     * gives its tests a player here who sees all of [match].
     */
    protected open fun next(match: Match<S>, random: Random): Pair<Seat, Move>? {
        val seat = match.movers(random).random(random)

        return choose(match.offered(seat), random)?.let { seat to it }
    }

    /** What [seat] is offered but to resign, which would end most games early, with every legal move where the game does not tell, as a player that knows the rules sees it. */
    private fun Match<S>.offered(seat: Seat): Snapshot =
        snapshot(seat).let { it.copy(moves = if (it.view.hidesMoves) game.legalMoves(state, seat) else if (game.resigning != null) it.moves.butToResign else it.moves) }

    /** Not of each match, as reading one takes longer than playing it. */
    private fun nothingIsLostOfAMatchThatIsWrittenDown(playthrough: Playthrough<S>): MatchCheck<S> = check@{ match, told ->
        if (match.outcome != null || match.version % (if (isThorough || match.version < 50) 7 else 49) != 0) return@check
        val stand = match.stand()
        val again = Match.from(stand, game, playthrough.players, playthrough.rules)

        assertEquals("$told, read back", "${match.state}", "${again.state}")
        assertEquals("$told, read back", match.state, again.state)
        assertEquals("$told, read back and written again", stand, again.stand())
        match.seats.forEach { seat -> assertEquals("$told, what $seat sees once it is read back", game.view(match.state, seat), game.view(again.state, seat)) }
    }

    /** Made together of each match of [playthrough], since playing takes longer than checking. */
    protected open fun checks(playthrough: Playthrough<S>): List<MatchCheck<S>> = listOf(
        ::theEndPlacesEverySeatOnceAndLeavesNoMoves,
        ::aPlaceAheadOfOneThatCameToTheSameNamesItsTiebreaker,
        ::whoeverWonHasTheBetterScore,
        thoseWhoWinTogetherCouldPickTo(playthrough),
        partnersAreShownAsSuch(playthrough),
        ::aGamePlayedForMoneyTellsWhatEachSeatIsLeftWith,
        ::theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver,
        ::aGameWhereTimeCountsSaysWhetherItsTableIsStudied,
        ::everySeatSeesTheSameCardsInAGameWithoutHands,
        ::aGameWithNoChoicesNeverOffersASeatTwoMovesNorHoldsOneBack,
        ::nobodyPutsAResultAwayForTheOthers,
        ::theLastSeatNotToResignWinsUnlessItWouldPlayOn,
        ::seatsReachForOnePileAtOnceOnlyInAGameOfHandsOrWithoutTurns,
        ::aPileOverAnotherLiesAloneOnOneThatLiesAtTheSameSeat,
        ::noTwoPilesAreInTheSamePlaceOnABoard,
        ::everyPlaceOnAPrintedBoardIsWithinIt,
        ::aPileAroundAnotherIsARowOrAChainAloneInItsDirectionFromASquaredUpPileOfTheSameOwner,
        ::aChainAroundNothingIsItsOwnersOnlyOneBesideOneOtherPile,
        ::aChainThatPartsIsShownAndPlayedToOnlyAtItsEnds,
        ::everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice,
        whereMovesAreHiddenEveryLegalOneThatMovesAPieceIsAmongThoseToTry(playthrough),
        whereMovesAreShownASetIsPickedFromAnyPiecesAndOnlyWhatIsLegalIsPointedOut(playthrough),
        ::whatLiesOverABoardHidesNothingToTouchAndIsGoneAtTheEnd,
        ::whoeverIsConfidedInConfidesInAllTheRestAndNobodyWhoWatchesIs,
        aHandIsHandledForEveryoneAndLiesAsItDidButForWhatCameAndWent(),
        aWatcherIsShownOnlyWhatEverySeatIs(),
        ::aWatcherSeesSomethingOfTheGameOrIsToldWhatEveryoneDoes,
        ::aWatcherOfATableSeesNoCardThatSomeSeatCannotLookAt,
        aWatcherCannotTellWhatASeatCannot(playthrough),
        aSeatSetsAsideOnlyWhatItSeesAndOnlyWhileItWaits(),
        readingTheGuideIsAMoveOfEverySeatThroughoutOrOfNone(),
        whatNoOlderDeviceKnowsIsGathered(playthrough),
        nothingIsLostOfAMatchThatIsWrittenDown(playthrough),
    )

    @Test
    fun everyMatchHoldsToTheContract() {
        isHeldToAll = true
        val results = mutableListOf<Results>()

        for (playthrough in playthroughs { yetToBeSeen(results).isEmpty() }) {
            val checks = checks(playthrough)
            var last: Match<S>? = null

            playthrough.everyMatch { match, told ->
                checks.forEach { it(match, told) }
                last = match
            }
            last?.takeIf { it.outcome != null }?.run {
                assertFalse("${playthrough.description}: $state is written another way once the app has restarted, so that no saved game goes on", WRITTEN_BY_PLACE in "$state")
                results(lasted = List(version) { 1.seconds })?.let(results::add)
            }
        }

        assertEquals("${game.name}: never seen in any game", emptyList<String>(), yetToBeSeen(results))
        assertEquals("${game.name}: newer than its wire, ${game.wire}", sortedSetOf<String>(), newer)
    }

    /** What some game has to show, and none of those played so far has: a game never lists what nobody will see, nor holds back what it need not. */
    private fun yetToBeSeen(results: List<Results>): List<String> = buildList {
        val stats = game.stats
        val told = results.flatMap { result -> result.lines.map { it.label } + result.totals.map { it.many } }.toSet()

        (stats.labels - told - statsBeyondRandomPlay).mapTo(this) { "\"$it\" come to something" }
        if ((stats.rounds?.points ?: stats.race) != null && results.none { it.chart != null }) add("a chart of its points")
        if (premoveListed && !premoveMade) add("a premove that it lists made")
        heldBack.filterValues { it }.keys.sorted().mapTo(this) { "$it, which is shown only by the host, not as its gesture left it" }
        addAll(awaited())
    }

    /** What the [checks] of a game's own have still to come across, for more games to be played until they have. */
    protected open fun awaited(): List<String> = emptyList()

    // Over every game played, as a game may list premoves that come to nothing in one of them
    private var premoveListed = false
    private var premoveMade = false

    /**
     * What a seat sets aside while it waits starts by naming only pieces it sees face up, or any of a pile it does not, so nothing about the
     * list tells it more, and none is listed for a seat that is waited on. What one listed last before its turn is covered by what it is
     * offered then in some game, or the list is of no use, and whichever is has each move after its first offered as soon as the one before is
     * made, or it would be left half made.
     */
    private fun aSeatSetsAsideOnlyWhatItSeesAndOnlyWhileItWaits(): MatchCheck<S> {
        val listed = mutableMapOf<Seat, List<Premove>>()

        return check@{ match, told ->
            if (match.outcome != null || match.goesOnward) return@check

            for (seat in match.seats) {
                val listing = game.premoves(match.state, seat)

                if (seat in match.toAct) {
                    assertEquals("$told: premoves for $seat, who is waited on", emptyList<Premove>(), listing)
                    val offered = match.snapshot(seat).moves
                    val made = listed.remove(seat).orEmpty().filter { premove -> offered.any { it.covers(premove.first) } }

                    if (made.isNotEmpty()) {
                        premoveMade = true
                        // One of them each time, which over a game comes to many: a seat may list a hundred
                        made[match.version % made.size].moves.zipWithNext().fold(match) { before, (move, next) ->
                            val after = checkNotNull(before.play(seat, move, before.version)) { "$told: $move of a premove is refused" }

                            assertTrue("$told: $seat is not offered $next once $move of a premove is made", after.snapshot(seat).moves.any { it.covers(next) })
                            after
                        }
                    }
                    continue
                }

                listed[seat] = listing
                if (listing.isEmpty()) continue
                premoveListed = true

                val view = match.snapshot(seat).view
                val unseen = listing.flatMap { it.first.pieces }.filter { view[it] == null }.toSet()
                val alike = unseen.flatMap { place -> checkNotNull(view.pile(place.pile)).pieces.indices.map { place.copy(position = it) } }.filter { view[it] == null }.toSet()
                assertEquals("$told: $seat sets aside only some of what it cannot see", alike, unseen)
            }
        }
    }

    /** Or the first a screen is shown of a game, at whatever moment that is, would not tell it whether popping up the way to the guide invites a move. */
    private fun readingTheGuideIsAMoveOfEverySeatThroughoutOrOfNone(): MatchCheck<S> {
        val isMove = mutableSetOf<Boolean>()

        return { match, told ->
            if (match.outcome == null) match.seats.mapTo(isMove) { Move.Use(Feature.GUIDE) in match.snapshot(it).moves }
            assertTrue("$told: reading the guide is a move of only some seats, or only at times", isMove.size < 2)
        }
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

    /** For past games to be listed with the best first. */
    private fun whoeverWonHasTheBetterScore(match: Match<S>, told: String) {
        val places = match.outcome?.places ?: return
        val view = match.snapshot(match.seats.first()).view
        val (won, lost) = listOf(places.first(), places.last()).map { view.scoreOf(it) ?: return }
        val (more, less) = listOf(won, lost).map { game.meritOf(it) ?: return }

        assertTrue("$told: won with $won over $lost, which Game.meritOf says is better", more >= less)
    }

    private fun thoseWhoWinTogetherCouldPickTo(playthrough: Playthrough<S>): MatchCheck<S> = { match, told ->
        val hasSides = match.outcome?.run { places.withIndex().any { (place, seats) -> seats.size > 1 && place !in tied } } == true

        assertTrue("$told: has sides that Game.teams says nothing of", !hasSides || hasSecretSides || game.teams(match.seats.size, playthrough.rules) != null)
    }

    /** Where they sit across from each other, since who is with whom is not told by where they sit alone. */
    private fun partnersAreShownAsSuch(playthrough: Playthrough<S>): MatchCheck<S> = { match, told ->
        if (game.teams(match.seats.size, playthrough.rules)?.across == true) {
            for (seat in match.seats) assertTrue("$told: $seat is not told who its partner is", match.snapshot(seat).view.partners.isNotEmpty())
        }
    }

    /** With as many together as may be, for each team to be of other seats than where nobody picks. */
    @Test
    fun playersEndInOnePlaceWithTheTeamTheyPicked() {
        for (players in game.tables) {
            for ((ruleName, rules) in ruleChoices().distinctBy { (_, rules) -> game.teams(players, rules) }) {
                val teams = game.teams(players, rules) ?: continue
                val drawn = teams.drawn(List(players) { if (it < teams.most) teams.names.lastIndex else null }, Random(players))
                val picked = teams.seated(drawn).map(drawn::get)
                val description = "${game.name}, $players players, $ruleName, teams $picked"

                val places = checkNotNull(playAtRandom(description, players, rules, seeds.first, picked).last().outcome).places
                val sides = seats(players).groupBy { picked[it.index] }.values

                assertEquals("$description: split up", emptyList<List<Seat>>(), sides.filter { side -> places.none { it.containsAll(side) } })
            }
        }
    }

    @Test
    fun aSeatBuysIntoAGamblingGameForNoMoreThanItHasAndPlaysItToTheEnd() {
        assertEquals(game.name, game.category == GameCategory.GAMBLING, game is GamblingGame<S>)
        if (game !is GamblingGame<S>) return

        val players = game.players.last
        val rules = usual.fitted(game.options, players)
        val purses = List(players) { if (it == 0) game.leastToPlay(rules) else 1_000_000 }
        val played = playAtRandom("${game.name}, a seat with the least to play", players, rules, seeds.first, purses = purses)
        val (each, worth) = game.takings(played.first().state)

        assertEquals(purses.map { minOf(it, rules[buyInOption]) }, each.map { it * worth })
        assertTrue("one with the least can play", played.takeWhile { it.version < 200 }.any { Seat(0) in it.able })

        val takings = checkNotNull(played.last().takings)
        assertEquals("what each has at first is what it bought in for", each, takings.boughtIn)
        assertTrue(purses.withIndex().all { (seat, had) -> takings.gained(Seat(seat)) >= -had })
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

            view.unpeeked to game.legalMoves(state, seat).filterNot(view::isSecret)
        }

        assertEquals("$told, $seat", shown, instead)
    }

    fun theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver(match: Match<S>, told: String) {
        if (match.onward == null) {
            // Where nobody can until a time is up that none of them is shown, that may be part of a seat's turn, as what happens by itself may
            if (match.timer == null || match.showsTimer() || match.able.isNotEmpty()) assertEquals("$told: waits on seats that cannot move", emptySet<Seat>(), match.toAct - match.able)
            assertTrue("$told: waits on ${match.toAct}", match.timer != null || (match.outcome == null) == match.toAct.isNotEmpty())
        }
    }

    fun aGameWhereTimeCountsSaysWhetherItsTableIsStudied(match: Match<S>, told: String) {
        if (match.isRealTime) assertNotNull("$told: time counts, so Game.isStudied is to say whether the table is covered while that stands still", game.isStudied(match.state))
    }

    @Test
    fun theNameIsShownWholeOnAnotherPhone() = assertTrue(game.name, game.name.length <= LONGEST_GAME_NAME)

    @Test
    fun theOverviewIsReadAtAGlance() = assertTrue("${game.name}: ${game.overview}", game.overview.length in 40..LONGEST_OVERVIEW && game.overview.last() in ".!?")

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
            assertTrue("${game.name}, $ruleName: $text", text.isNotEmpty() && text.none { it.says.isBlank() })
            assertEquals("${game.name}, $ruleName: cut short on a guest's screen", emptyList<String>(), text.map { it.told }.filter { it.length > LONGEST_PARAGRAPH })
            assertEquals("${game.name}: played alike", listOf(ruleName), said.filter { it.second == text }.map { it.first })
        }
    }

    @Test
    fun whatIsOnTheBackOfACardFitsThere() {
        for ((ruleName, rules) in ruleChoices()) {
            for ((print, notes) in game.notes(rules)) assertTrue("${game.name}, $ruleName, $print: $notes", notes.size in 1..MOST_NOTES && notes.all { it.length in 1..LONGEST_NOTE })
        }
    }

    @Test
    fun whatShowsARuleIsDescribedAndMarksOnlyWhatIsThere() {
        for ((ruleName, rules) in ruleChoices()) {
            for (shown in game.howToPlay(rules).mapNotNull { it.shows }) {
                assertTrue("${game.name}, $ruleName: $shown", shown.described.isNotBlank() && shown.scenes.isNotEmpty())
                for (scene in shown.scenes) assertTrue("${game.name}, $ruleName: $scene", scene.table.piles.map { it.id }.run { isNotEmpty() && containsAll(scene.goes + scene.takes) })
            }
        }
    }

    /** By every house rule and for any number of players, since How to play shows the table it is read at. */
    @Test
    fun howToPlayOpensWithTheGameUnderWay() {
        val shown = game.inPlay as? MidGame ?: return
        // It shows moves by any rules
        val others = ruleChoices().filterNot { (_, rules) -> rules == usual || rules[showMoves] }
        val tables = game.tables.map { Triple("$it players", it, usual) } + others.map { (ruleName, rules) -> Triple(ruleName, usualSizes.last(), rules) }

        for ((told, players, rules) in tables) {
            val dealt = game.settledDeal(players, rules.with(showMoves, true), shown.seed).snapshot(Seat(0)).view
            val played = game.played(shown, players, rules).snapshot(Seat(0)).view

            // What is said of a table that has hardly changed is no picture of the game
            assertNotEquals("${game.name}, $told: as it is dealt", dealt.piles.ifEmpty { dealt.facts }, played.piles.ifEmpty { played.facts })
        }
    }

    @Test
    fun everyChoiceOfAHouseRuleChangesWhatSeatsSeeOrMayDo() {
        val idle = options.flatMap { option -> option.otherChoices().filter { (ruleName, rules) -> ruleName !in beyondRandomPlay && playAlike(rules, alongside(option)) } }

        assertEquals("${game.name}: plays as it does without", emptyList<String>(), idle.map { it.first })
    }

    @Test
    fun aHouseRuleOfferedOnlyWithAnothersChoiceChangesNothingWithoutIt() {
        val busy = game.options.flatMap { option ->
            val without = usualWhere(option, isOffered = false) ?: return@flatMap emptyList()
            val players = usualSizes.filterNot { option.onlyWith(without.fitted(game.options, it)) }

            // Nor may the guide tell of a rule that cannot be seen or changed
            option.otherChoices(without).filterNot { (_, rules) -> playAlike(rules, without, players) && game.howToPlay(rules) == game.howToPlay(without) }
        }

        assertEquals("${game.name}: plays otherwise where it is not offered", emptyList<String>(), busy.map { it.first })
    }

    /** The usual rules, or else with the first choice of another that has [option] offered or not, as said, if any does. */
    private fun usualWhere(option: RuleOption<*>, isOffered: Boolean): Rules? =
        (sequenceOf(usual) + options.asSequence().flatMap { other -> other.otherChoices(usual).map { it.second } }).firstOrNull { option.onlyWith(it) == isOffered }

    /** All that a match has of its rules, so it goes on as another that starts alike. */
    private fun dealt(players: Int, rules: Rules, seed: Long) = Match.start(game, players, rules, seed).state to rules[showMoves]

    private fun playAlike(some: Rules, others: Rules, among: Iterable<Int> = game.tables) = among.all { players ->
        seeds.all { seed ->
            if (dealt(players, some, seed) == dealt(players, others, seed)) return@all true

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

    protected fun seatsSeeDifferentCards(match: Match<S>): Boolean {
        val views = match.seats.map { match.snapshot(it).view }
        val seen = views.flatMap { it.peeked.piles }.groupBy({ it.id }, { it.pieces })

        // A pile that only some see is laid out for them to choose from, unless it has secrets or is a seat's own
        return views.any { it.hasSecrets } || seen.any { (id, each) -> each.distinct().size > 1 || id.seat != null && each.size < views.size && each.any { it.isNotEmpty() } }
    }

    fun aGameWithNoChoicesNeverOffersASeatTwoMovesNorHoldsOneBack(match: Match<S>, told: String) {
        if (game.hasChoices) return

        for (seat in match.seats) {
            val now = match.snapshot(seat)
            assertTrue("$told, $seat", now.moves.size <= 1)
            assertFalse("$told, $seat holds a tap back", now.view.holdsTaps)
        }
    }

    fun theLastSeatNotToResignWinsUnlessItWouldPlayOn(match: Match<S>, told: String) {
        // Often enough, as each time makes several more matches
        val resigning = game.resigning?.takeIf { match.version % 7 == 0 } ?: return
        val first = match.mayResign.firstOrNull() ?: return
        fun partners(seat: Seat) = match.snapshot(seat).view.partners
        val stillIn = resigning.stillIn(match.state, match.seats)
        val others = stillIn - first - partners(first)

        val left = match.resigning(listOf(first) + (partners(first) intersect stillIn.toSet()) + others.drop(1) - partners(others.first()))
        val waitedOn = left.outcome?.places?.first() ?: left.toAct
        assertTrue("$told: ${others.first()} is not left, but $waitedOn", others.first() in waitedOn)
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

    /** One that was shuffled meanwhile would tell everyone where each of its cards went. */
    private fun aHandIsHandledForEveryoneAndLiesAsItDidButForWhatCameAndWent(): MatchCheck<S> {
        var before = emptyMap<Seat, List<Piece?>>()

        return { match, told ->
            val handled = match.seats.associateWith { seat -> match.snapshot(seat).view.piles.filter { it.isHandled }.map { it.holder to it.pieces.size }.toSet() }
            val hands = match.seats.mapNotNull { seat -> match.snapshot(seat).view.handledBy(seat)?.let { seat to it.pieces } }.toMap()

            for ((seat, seen) in handled) assertEquals("$told, $seat", hands.map { (holder, pieces) -> holder to pieces.size }.toSet(), seen)
            for ((seat, now) in hands) before[seat]?.let { was -> assertEquals("$told, $seat", was.filter { it in now }, now.takeWhile { it in was }) }
            before = hands
        }
    }

    /** One that is not could be cut off, but for that of a token which has room to turn about a point of it, whose corners are empty. */
    fun everyPlaceOnAPrintedBoardIsWithinIt(match: Match<S>, told: String) {
        for (view in match.able.map { match.snapshot(it).view }) {
            val whole = view.board?.run { bare(0, 0, columns, rows) } ?: continue
            val turning = view.piles.filter { it.pieces.singleOrNull() is Token }.map { it.place }

            assertEquals(told, emptyList<PilePlace>(), view.piles.map { it.place }.filterIsInstance<PilePlace.Cell>().filterNot { it in whole || it.shade == Shade.SPACE && it in turning && it.middle.let { (x, y) -> x in 0.0..whole.columns.toDouble() && y in 0.0..whole.rows.toDouble() } })
        }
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
            val chained = pile.layout == PileLayout.CHAIN && place.direction in setOf(Direction.LEFT, Direction.RIGHT, Direction.UP, Direction.DOWN)
            assertTrue("$told: ${pile.id} around ${place.pile}", lies && (pile.layout == PileLayout.ROW || chained))
        }
        assertEquals(told, around.size, around.distinctBy { (_, place) -> place }.size)
    }

    /** As a table lays out a row for each seat. */
    fun aChainAroundNothingIsItsOwnersOnlyOneBesideOneOtherPile(match: Match<S>, told: String) {
        val view = match.snapshot(match.seats.first()).view
        val (straight, others) = view.piles.filter { it.place !is PilePlace.Branch }.partition { it.layout == PileLayout.CHAIN && it.place !is PilePlace.Around }
        val owners = straight.map { it.id.seat }
        val beside = others.filter { it.id.seat != null && it.id.seat in owners }

        for (piles in listOf(straight, beside)) {
            assertTrue("$told: $piles", piles.all { it.place == PilePlace.AtSeat } && piles.distinctBy { it.id.seat } == piles)
        }
        assertTrue(told, straight.isEmpty() || view.sheet == null)
    }

    /** As a table lays out the lane of one, where a parting is seen only until each of its branches has a piece. */
    fun aChainThatPartsIsShownAndPlayedToOnlyAtItsEnds(match: Match<S>, told: String) {
        val snapshots = match.seats.map(match::snapshot)
        val chains = snapshots.first().view.piles.filter { it.layout == PileLayout.CHAIN }.associateBy { it.id }
        val partings = snapshots.first().view.piles.filter { it.place is PilePlace.Branch }.groupBy { (it.place as PilePlace.Branch).pile }

        for ((from, branches) in partings) {
            assertTrue("$told: $branches", chains[from]?.pieces.orEmpty().isNotEmpty() && branches.all { it.id in chains && it.id.seat == from.seat })
            assertTrue("$told: a branch of $from parts before that is filled", branches.none { it.pieces.isEmpty() } || branches.none { it.id in partings })
        }
        assertEquals(told, emptyList<Move>(), snapshots.flatMap { it.moves }.filter { it is Move.Play && it.to in partings })
    }

    // What the slow checks turn on, so that each is made once
    private val tried = mutableSetOf<Any>()

    fun everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice(match: Match<S>, told: String) {
        for (seat in match.able) {
            val seen = match.snapshot(seat)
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
                    is Move.PointAt -> move.pile.holds(listOf(move.position))
                    is Move.Like -> move.pile.holds(listOf(move.position))
                    is Move.Use -> true
                    is Move.Write -> move.text.isEmpty() || move.covers(move)
                    is Move.Flick -> move.pile in shown
                    is Move.Press -> move.pile in shown
                    is Move.Shoot -> move.pile in shown
                    is Move.Tilt -> move.pile in shown
                    is Move.Strike -> move.pile.holds(listOf(move.position))
                    is Move.Touch -> move.pile in shown
                    is Move.Hold -> move.pile in shown
                    is Move.Pull -> move.pile in shown
                    is Move.Lay -> move.pile in shown
                    is Move.Fill -> (seen.view.pile(move.pile)?.pieces?.singleOrNull() as? Form)?.lines?.size == move.lines
                }
            }
            assertEquals(told, emptyList<Move>(), amiss)

            // What a touch does turns on the pieces too, and a table is stuck where the only move there is cannot be made
            if (seen.moves.size == 1 || match.isLookedInto && tried.add(seen.moves to seen.view.piles.filter { it.isNamed }.map { it.id })) {
                val times = seen.moves.groupingBy { it }.eachCount()
                val many = seen.moves.filter { it is Move.Play && it.most != null || it is Move.Arrange || it is Move.Roll || it is Move.Write || it is Move.Flick || it is Move.Press || it is Move.Shoot || it is Move.Tilt || it is Move.Strike || it is Move.Hold || it is Move.Pull || it is Move.Lay || it is Move.Fill }
                // Beside which what is legal is offered too, where moves are shown, but a word would have two buttons
                val always = game.tries(match.state, seat).filter { it.always }.map { it.move }.filter { it is Move.Play || it is Move.Flip }.toSet()
                assertEquals("$told: more than one choice covers", emptyList<Move>(), seen.moves.filter { move -> times.getValue(move) > 1 && move !in always || (many - always).any { it != move && it.covers(move) } })
                assertEquals("$told: no touch makes", emptyList<Move>(), ByTouch(seen.view, seen.moves).beyondReach())
            }
        }
    }

    /** Or the table would offer it apart from the others, for all to see that it is legal. */
    private fun whereMovesAreHiddenEveryLegalOneThatMovesAPieceIsAmongThoseToTry(playthrough: Playthrough<S>): MatchCheck<S> = check@{ match, told ->
        if (playthrough.rules[showMoves]) return@check
        for (seat in match.able) {
            val offered = match.snapshot(seat)
            val tries = if (offered.view.hidesMoves) game.tries(match.state, seat) else emptyList()
            if (tries.isEmpty()) continue

            assertTrue("$told: says nothing of showMoves", game.options.any { it.key == showMoves.key })
            assertEquals("$told, $seat", emptyList<Move>(), offered.moves.drop(tries.size).filter { it !is Move.Say && it !is Move.Point && it !is Move.Use })
        }
    }

    /** Whoever cannot pick what they take for a set is never told why it is none. */
    private fun whereMovesAreShownASetIsPickedFromAnyPiecesAndOnlyWhatIsLegalIsPointedOut(playthrough: Playthrough<S>): MatchCheck<S> = check@{ match, told ->
        if (!playthrough.rules[showMoves]) return@check
        for (seat in match.able) {
            val tries = game.tries(match.state, seat)
            val seen = match.snapshot(seat)
            val legal = game.legalMoves(match.state, seat)
            assertEquals("$told, $seat can't try", emptyList<Move>(), tries.filterNot { it.always }.map { it.move }.filter { it is Move.Play && (it.most ?: 1) > 1 && it !in legal })
            if (!seen.view.hidesMoves) continue

            val offer = Offer(seen.view, seen.moves)
            val tried = tries.filter { it.always }.map { it.move }.filterIsInstance<Move.Play>()
            // One that goes by another word where a set may be tried has its button, and would hide which pieces make a set
            val plays = legal.filterIsInstance<Move.Play>().filterNot { play -> play.least != null || tried.any { it.to == play.to && it.word != play.word } }
            val apart = tried.flatMap { each -> each.positions.map { each.copy(positions = listOf(it), most = null) } }

            assertEquals("$told, $seat is not shown", emptyList<Move>(), (plays.map { play -> play.most?.let { play.copy(positions = play.positions.take(it), most = null) } ?: play } + legal.filterIsInstance<Move.Flip>()).filterNot(offer::shows))
            assertEquals("$told, $seat is shown", emptyList<Move>(), apart.filter { single -> offer.shows(single) && legal.none { it.covers(single) } })

            for ((pile, positions) in apart.groupBy({ it.from }, { it.positions.single() })) {
                val fitting = plays.filter { it.from == pile }.flatMap { it.positions }.toSet()
                assertEquals("$told, $seat has in $pile", fitting, positions.filter { offer.shows(pile, it) }.toSet())
            }
        }
    }

    /** While there is something to choose from in the middle of a board, a screen draws nothing else there. */
    fun whatLiesOverABoardHidesNothingToTouchAndIsGoneAtTheEnd(match: Match<S>, told: String) {
        for (seen in match.seats.map(match::snapshot) + match.watching) {
            val (over, under) = seen.view.piles.filter { it.place is PilePlace.Cell }.partition { (it.place as PilePlace.Cell).shade == Shade.CHOICE }
            if (over.isEmpty()) continue
            val hidden = under.map { it.id }.toSet()

            assertNull("$told: the board is still covered", match.outcome)
            assertTrue("$told: the board is covered by nothing", over.any { it.pieces.isNotEmpty() })
            assertEquals("$told: offered under what covers the board", emptyList<Move>(), seen.moves.filter { move -> move.pieces.any { it.pile in hidden } })
        }
    }

    /** Or one of them would hear what they cannot answer, or be heard by someone they do not know of. */
    fun whoeverIsConfidedInConfidesInAllTheRestAndNobodyWhoWatchesIs(match: Match<S>, told: String) {
        val confides = match.seats.associateWith { match.snapshot(it).view.confides }

        for ((seat, others) in confides) assertTrue("$told: $confides", seat !in others && others.all { confides[it] == others + seat - it })
        assertEquals(told, emptySet<Seat>(), match.watching.view.confides)
    }

    /**
     * Or someone in the room sees what a player cannot: every pile, fact and field a watcher is shown is the one it was shown a move before, or
     * every seat was shown it, a piece face up for one seat being face up for all. Told over what goes on the line, so a field added later is checked too.
     * What a game itself changes of that ([Game.watched]) is left to the check below, and to a test of its own for what is secret from the deal.
     */
    private fun aWatcherIsShownOnlyWhatEverySeatIs(): MatchCheck<S> {
        var before: TableView? = null

        return { match, told ->
            val views = match.seats.map { match.snapshot(it).view }
            val watched = watched(views, before)
            val seen = views.zip(match.seats) { view, seat -> view.copy(facts = view.factsWithPartners(seat)) }
            val held = before?.piles.orEmpty().associateBy { it.id }
            // Told in words only then, which would take longer than all of the rest
            watched.piles.firstOrNull { pile -> held[pile.id] != pile && !pile.isShownIn(seen.map { it.pile(pile.id) ?: pile.holder?.let(it::handledBy) }) }?.let { fail("$told: ${it.id} is $it") }
            if (watched.board != null) watched.piles.firstOrNull { pile -> pile.place is PilePlace.Cell && held[pile.id] != pile && seen.none { it.pile(pile.id)?.place == pile.place } }?.let { fail("$told: ${it.id} lies off its print, at ${it.place}") }
            watched.notice?.let { notice -> assertTrue("$told: $notice", notice == before?.notice || seen.all { it.notice != null && wire(notice) partOf wire(it.notice) }) }
            watched.facts.forEach { fact -> assertTrue("$told: $fact", !fact.isSecret && (fact in before?.facts.orEmpty() || seen.all { fact in it.facts })) }

            // Field by field only where it is not all as every seat sees it
            if (seen.any { it.rest != watched.rest }) {
                val (rest, restBefore) = listOf(watched, before ?: watched).map { sent(it.rest) }
                val restSeen = seen.map { sent(it.rest) }
                rest.forEach { (field, value) -> assertTrue("$told: $field is $value", before != null && value == restBefore[field] || restSeen.all { it[field] == value }) }
            }
            before = watched
        }
    }

    /** Or they look at an empty table, and have no way to tell why. */
    private fun aWatcherSeesSomethingOfTheGameOrIsToldWhatEveryoneDoes(match: Match<S>, told: String) {
        val watched = match.watching.view

        assertTrue("$told: a watcher sees nothing: see Game.watched", watched.notice != null || watched.piles.any { it.pieces.isNotEmpty() })
        watched.piles.filter { it.place is PilePlace.Cell }.groupBy { it.place }.values.firstOrNull { it.size > 1 }?.let { fail("$told: ${it.map(PileView::id)} lie in one place, ${it.first().place}") }
    }

    private fun aWatcherOfATableSeesNoCardThatSomeSeatCannotLookAt(match: Match<S>, told: String) {
        if (!match.isLookedInto) return

        for (seat in match.seats) {
            val tables = inReach(match.state, seat).ifEmpty { return }.flatMap { it.piles }.associateBy { it.id }
            for (pile in match.watching.view.piles) pile.pieces.forEachIndexed { at, piece -> if (piece != null) assertEquals("$told: $seat cannot see $at of ${pile.id}", piece, tables[pile.id]?.pieces?.getOrNull(at)) }
        }
    }

    /**
     * Where seats move apart, as they do when a seat chooses which of its cards to play, a watcher sees them move apart only if some
     * other seat does. One seat able to move makes two of its moves, or none, and wherever some other seat cannot tell two of those apart,
     * nor once the next seat makes the same move after either, a watcher cannot either. It triples the moves played, so only under the default rules.
     */
    private fun aWatcherCannotTellWhatASeatCannot(playthrough: Playthrough<S>): MatchCheck<S> = check@{ match, told ->
        val able = match.able.sortedBy { it.index }
        if (!match.isLookedInto || playthrough.rules != usual.fitted(game.options, playthrough.players) || able.isEmpty() || match.seats.size == 1) return@check

        val seat = able.random(Random(match.version))
        // Watched from the deal on, as a host has it
        match.watching
        // As the player of the contract makes them, which writes words where words are wanted
        fun chosen(from: Match<S>, by: Seat, tries: Int) = from.offered(by).let { offered -> (0 until tries).mapNotNull { choose(offered, Random(from.version * 4L + it)) }.distinct() }
        val made = chosen(match, seat, tries = 4).take(2)
        // What it does, or that it does nothing, as a move none of the others can see is as good as none
        val ways = listOf("nothing" to match) + made.map { "$it" to checkNotNull(match.play(seat, it, match.version)) { "$told: $seat cannot make $it" } }

        for ((one, other) in ways.flatMapIndexed { index, way -> ways.drop(index + 1).map { way to it } }) {
            // Some other seat cannot tell them apart, so neither may a watcher
            fun alikeToOthers(x: Match<S>, y: Match<S>) = x.toAct == y.toAct && x.outcome == y.outcome && match.seats.any { it != seat && x.snapshot(it).seen == y.snapshot(it).seen && inReach(x.state, it) == inReach(y.state, it) }
            if (!alikeToOthers(one.second, other.second)) continue
            assertEquals("$told: a watcher tells ${one.first} and ${other.first} apart", one.second.watching.seen, other.second.watching.seen)

            // Nor once another makes the same move after either
            val next = (one.second.able - seat).minByOrNull { it.index }?.let { by -> chosen(one.second, by, tries = 1).firstOrNull()?.let { by to it } } ?: continue
            val after = listOf(one, other).mapNotNull { (_, way) -> way.play(next.first, next.second, way.version) }
            if (after.size == 2 && alikeToOthers(after[0], after[1])) {
                assertEquals("$told: a watcher tells ${one.first} and ${other.first} apart once ${next.first} makes ${next.second}", after[0].watching.seen, after[1].watching.seen)
            }
        }
    }

    /** A piece as it lies in its pile, for one that a view marks, as a wild with the color named for it while it is on top. */
    protected open fun unmarked(piece: Piece?): Piece? = piece

    /** Of the ways a game shows a move only from the host, whether each time one was made it was as the gesture alone would have shown it. */
    private val heldBack = mutableMapOf<String, Boolean>()

    /**
     * What a guest's screen shows at once of the [move] that [seat] makes is what the host shows it next, but for a piece that it no longer sees the
     * face of, and one it holds back would not have been. A try that the host turns away goes back, as it should, and while seats race nothing shows.
     */
    private fun shownAtOnce(description: String, before: Match<S>, seat: Seat, move: Move, after: Match<S>) {
        val offered = before.snapshot(seat)
        val made = offered.view.atOnce(move)
        if (made == null || after.state == before.state || offered.promptedSince.isNotEmpty()) return

        val isBorneOut = made.isBorneOutBy(offered.view, after.snapshot(seat).view, ::unmarked)

        if (offered.ahead(move, before.version) != null) {
            assertTrue("$description: a guest that makes $move sees at once what the host then does not show: make it what happens first, or have Game.showsAtOnce leave it to the host", isBorneOut)
        } else {
            // By the piles it is made between, where any cell of a board is one, and any branch of a chain, as what comes of a move on one may not
            // show in a few. An arrangement is shown at once or not as a whole
            fun nameOf(pile: PileId) = when (offered.view.pile(pile)?.place) {
                is PilePlace.Cell -> "a cell"
                is PilePlace.Branch -> "a branch"
                else -> pile.name
            }
            val way = if (offered.moves.first { it.covers(move) } is Move.Arrange) "Arrange" else "${move::class.simpleName} ${move.piles.joinToString(" to ", transform = ::nameOf)}"
            // What stays where it came from as well, or lay where it goes already, would be seen to go or come and then not to have
            val hasMoved = move.piles.all { after.snapshot(seat).view.pile(it)?.pieces != offered.view.pile(it)?.pieces }
            heldBack[way] = heldBack[way] != false && isBorneOut && hasMoved
        }
    }

    /** The numbers of [Game.stats] that no game played at random comes to. The game's own tests show that they are right. */
    protected open val statsBeyondRandomPlay: Set<String> = emptySet()

    private val Stats<*>.labels get() = own.map { it.label } + totals.map { it.many } + listOfNotNull(rounds?.many)

    @Test
    fun whatTheGameTellsIsFitToShow() {
        val stats = game.stats

        assertEquals("${game.name}: two alike", stats.labels.distinct(), stats.labels)
        assertTrue("${game.name}: a number without a name", stats.labels.none { it.isBlank() })
        assertEquals("${game.name}: too long to show", emptyList<String>(), (stats.labels + listOfNotNull(stats.rounds?.label, stats.race?.label)).filter { it.length > Results.LONGEST_LABEL })
    }

    /** Runs [check] on every match of the [playthroughs]. */
    fun everyMatch(check: MatchCheck<S>) = playthroughs().forEach { it.everyMatch(check) }

    private fun Playthrough<S>.everyMatch(check: MatchCheck<S>) = matches.forEach { check(it, "$description, version ${it.version}") }

    // What the game shows that a device its wire lets in may not know, for one to be turned away at the door, and not in the middle of a game
    private val newer = sortedSetOf<String>()
    private val gathered = mutableSetOf<Any>()

    /** From the first game played at each table size under each choice. */
    private fun whatNoOlderDeviceKnowsIsGathered(playthrough: Playthrough<S>): MatchCheck<S> {
        if (!gathered.add(playthrough.players to playthrough.rules)) return { _, _ -> }

        newer += game.worths(playthrough.rules).wordsAfter(game.wire)
        // Each pile and move is looked through once, as most are still as they were a move before
        val looked = mutableSetOf<Any>()

        return { match, _ ->
            // The very pile that another seat was shown too, as of a board, is known without comparing all that it has
            val shared = Collections.newSetFromMap(IdentityHashMap<PileView, Boolean>())

            for (shown in match.seats.map(match::snapshot)) {
                newer += shown.copy(view = shown.view.copy(piles = shown.view.piles.filter { shared.add(it) && looked.add(it) }), moves = shown.moves.filter(looked::add)).wordsAfter(game.wire)
            }
        }
    }

    /** A vote names the category of each game, by its medium, to everyone at the table, all of whom can show those games. */
    @Test
    fun whoeverCanShowTheGameKnowsWhatItIsListedUnder() = game.category.medium.let { assertTrue("$it", WIRE_WORDS.getValue("PieceKind.$it").since <= game.wire) }

    /** What each of the [seeds] deals a game for. */
    private inner class Table(val players: Int, val ruleName: String, val rules: Rules) {
        val isUsual = rules == usual.fitted(game.options, players)

        /** Whether one game of it will do: the same as another but for what the table shows, or for a crowd. */
        val isPlayedOnce = rules[showMoves] || players > game.mostPlayed
    }

    // At a match, one for each seat, over every game played
    private var looks = 0

    // Only in the one test that holds every match to all of it, and not again in each other that plays the same
    private var isHeldToAll = false

    /**
     * All of the first round, but only the openings of its other choices past [ENOUGH], as a long game with many of them would go on for minutes. Then no more
     * than come to that, but for as many as it takes until [isAllSeen], as what is rare may come of only a few.
     */
    protected fun playthroughs(isAllSeen: () -> Boolean = { true }): Sequence<Playthrough<S>> = sequence {
        val rounds = rounds()

        val cutShort = mutableListOf<Playthrough<S>>()
        for (playthrough in rounds.first()) {
            val isCutShort = looks > ENOUGH && playthrough.rules != usual.fitted(game.options, playthrough.players)
            if (isCutShort) cutShort += playthrough
            yield(if (isCutShort) playthrough.opening() else playthrough)
        }
        for (playthrough in rounds.drop(1).flatten() + cutShort) {
            if (looks > ENOUGH && isAllSeen()) break
            yield(playthrough)
        }
    }

    /**
     * A round by each of the [seeds], of the [usual] rules at every table size, and of each other choice of a house rule at one size, another each round. Then
     * those choices at the rest of the sizes, which are by far the most and show the least that is new.
     */
    private fun rounds(): List<List<Playthrough<S>>> {
        val (usually, otherwise) = game.tables.flatMap(::tables).partition { it.isUsual }
        val sizesByChoice = otherwise.groupBy { it.ruleName }.values

        val (rounds, rest) = seeds.mapIndexed { round, seed ->
            val atOneSize = sizesByChoice.mapIndexed { choice, sizes -> sizes[(choice + round) % sizes.size] }
            fun played(tables: List<Table>) = tables.filter { round == 0 || !it.isPlayedOnce }.map { it.playthrough(seed) }

            played(usually + atOneSize) to played(otherwise - atOneSize.toSet())
        }.unzip()

        return rounds + rest
    }

    private fun tables(players: Int): List<Table> {
        val all = ruleChoices().map { (ruleName, rules) -> Table(players, ruleName, rules.fitted(game.options, players)) }
        val tried = all.filter { (it.isUsual || players in sizes(it.rules)) && (!it.rules[showMoves] || players == game.players.first) }

        // Choices that are not enough for so many give way to the same one, and one that does nothing for so many starts, and so goes on, as another
        return tried.distinctBy { dealt(players, it.rules, seeds.first) }
    }

    private fun Table.playthrough(seed: Long): Playthrough<S> {
        val description = "${game.name}, $players players, $ruleName, seed $seed"
        val matches = playAtRandom(description, players, rules, seed).onEach { looks += players }

        return Playthrough(description, players, rules, matches).run { if (players > game.mostPlayed) opening() else this }
    }

    /** The defaults, then each other choice of each option on its own; trying every combination would grow too fast. */
    private fun ruleChoices(): List<Pair<String, Rules>> =
        listOf("default rules" to usual) + options.flatMap { it.otherChoices() }

    /** Of choices that are each for more players, as of so many decks, one more than it is meant for needs: with the most decks, a full table plays. */
    private fun <T : Any> RuleOption<T>.tried(): List<T> =
        choices.filterIndexed { at, _ -> this !is RuleOption.Pick || at < 2 || (limit(choices[at - 2], MOST_SEATED) ?: 0) < game.usualMost }

    private fun <T : Any> RuleOption<T>.otherChoices(base: Rules = alongside(this)): List<Pair<String, Rules>> =
        tried().filter { it != default }.map { "$key=$it" to base.with(this, it).playedBy(game, players = null) }

    /**
     * Ends at the first match with an outcome, and fails rather than end any other way. A twin from the same seed makes the same moves, which a
     * saved game is brought back by, so it fails too where that comes to anything else, or where a move changes the state it was given, which both would share.
     */
    private fun playAtRandom(description: String, players: Int, rules: Rules, seed: Long, teams: List<Int>? = null, purses: List<Int>? = null) = sequence {
        leaveToCiWhenQuick()

        val random = Random(seed)
        fun start() = Match.start(game, players, rules, seed, teams = teams, purses = purses)
        var match = start()
        var twin = start()
        fun goOn(step: Match<S>.() -> Match<S>?): Match<S>? = match.step()?.also {
            match = it
            if (!isHeldToAll) return@also
            twin = checkNotNull(twin.step()) { "$description: the twin of version ${it.version} cannot do the same" }
            assertEquals("$description, version ${it.version}: not the same from the same seed and moves", it.state, twin.state)
        }

        assertEquals("$description: not the same deal from the same seed", match.state, twin.state)
        yield(match)

        while (match.outcome == null) {
            if (match.version >= moveLimit) {
                throw AssertionError("$description: still going after $moveLimit moves")
            }

            if (match.goesOnward && (match.able.isEmpty() || random.nextBoolean())) {
                goOn { onward }
                yield(match)
                continue
            }

            if (match.toAct.isEmpty() && match.timer == null && !match.goesOnward) {
                throw AssertionError("$description: not over, yet it waits on nobody at version ${match.version}")
            }

            if (match.isTimeUp(random)) {
                goOn { timeUp() }
                yield(match)
                continue
            }

            val early = match.able.firstOrNull { match.timeLost(it).isPositive() && random.nextInt(20) == 0 }
            if (early != null) {
                goOn { timeUpFor(early) }
                // The host takes no more moves from it
                assertFalse("$description: $early can still move at version ${match.version}, once its time is up", early in match.able)
                yield(match)
                continue
            }

            val next = next(match, random)
            if (next == null && match.timer != null) {
                goOn { timeUp() }
                yield(match)
                continue
            }

            val (seat, move) = checkNotNull(next) { "$description: waits for nothing" }
            val before = match
            val unchanged = before.state.hashCode()

            goOn { play(seat, move, version) } ?: throw AssertionError("$description: a legal move was refused")
            if (before.state.hashCode() != unchanged) {
                throw AssertionError("$description: the move to version ${match.version} changed the state it was played on")
            }
            if (isHeldToAll) shownAtOnce(description, before, seat, move, match)
            yield(match)
        }
    }
}

/** The piles a move that [TableView.atOnce] shows is made from and to. */
private val Move.piles: List<PileId> get() = when (this) {
    is Move.Play -> listOf(from, to)
    is Move.Take -> listOf(from, to)
    is Move.Swap -> listOf(from, with)
    else -> emptyList()
}

/**
 * Whether [next] bears out what this showed of a move made on [before]: each piece it put down lies face up where it went, and not faded as one
 * that is only aimed there, what the host carried from where it showed pieces leaving to where it showed them going is no more than those, a
 * pile the host left as it showed has each piece in the same place, a space of a board it put a piece on is as large, and every bet is as large.
 * What else the move does, as turning up the card that a run lay on, refilling a hand or sending a pawn it landed on home, may follow.
 */
private fun AtOnce.isBorneOutBy(before: TableView, next: TableView, unmarked: (Piece?) -> Piece?): Boolean {
    fun TableView.faceUp(id: PileId) = pile(id)?.pieces.orEmpty().mapNotNull(unmarked)
    val changed = view.piles.filter { it.pieces != before.pile(it.id)?.pieces }.map { it.id }
    fun TableView.lost(id: PileId) = before.faceUp(id).without(faceUp(id))
    fun TableView.gained(id: PileId) = faceUp(id).without(before.faceUp(id))
    val going = changed.filter { view.lost(it).isNotEmpty() }.flatMap { next.lost(it) }
    val coming = changed.filter { view.gained(it).isNotEmpty() }.flatMap { next.gained(it) }
    val carried = going.without(going.without(coming))

    val pieces = unsure.all { next.pile(it.pile)?.run { pieces.filterIndexed { at, _ -> at !in faded } }?.contains(view[it]) == true }
    val isAsShown = carried.without(changed.flatMap { view.lost(it) }).isEmpty()
    val placed = changed.all { id -> next.pile(id)?.takeIf { it.pieces == view.pile(id)?.pieces }?.places in listOf(null, view.pile(id)?.places) }
    fun TableView.size(id: PileId) = (pile(id)?.place as? PilePlace.Cell)?.run { columns to rows }
    val sized = changed.filter { view.gained(it).isNotEmpty() }.all { next.size(it) in listOf(null, view.size(it)) }
    val bets = view.piles.filter { it.chips != before.pile(it.id)?.chips }.all { next.pile(it.id)?.chips?.sum() == it.chips.sum() }
    val likes = view.piles.filter { it.liked != before.pile(it.id)?.liked }.all { next.pile(it.id)?.liked == it.liked }

    return pieces && isAsShown && placed && sized && bets && likes
}

// As on the line, where what is as usual is left out
private val onTheLine = Json { explicitNulls = false }

// With everything in it, for a null to be told from what is left out
private val whole = Json { encodeDefaults = true }

private fun sent(view: TableView): JsonObject = onTheLine.encodeToJsonElement(TableView.serializer(), view).jsonObject

private fun sent(pile: PileView): JsonObject = onTheLine.encodeToJsonElement(PileView.serializer(), pile).jsonObject

private fun wire(piece: Piece): JsonElement = whole.encodeToJsonElement(Piece.serializer(), piece)

private fun wire(notice: Notice): JsonElement = whole.encodeToJsonElement(Notice.serializer(), notice)

/** All that its seat can tell of it, which is not when each part of it came. */
private val Snapshot.seen get() = listOf(view, moves, toAct, outcome)

/** All but its piles, notice and facts, and how its board lies, which is as it may be for one that watches. */
private val TableView.rest: TableView get() = copy(piles = emptyList(), notice = null, facts = emptyList(), turned = 0)

/**
 * Whether all of this is shown on the screen of every seat, which has it as [each]: laid out as it may be, as long as the longest, with what
 * is bet on it as what that comes to, and where it says nothing, as with no label, as it pleases.
 */
private fun PileView.isShownIn(each: List<PileView?>): Boolean {
    val none by lazy { sent(PileView(id, "", layout, emptyList())) }
    val fields by lazy { sent(this).filter { (field, value) -> field !in setOf("pieces", "place", "layout", "theirs") && value != none[field] } }
    val faces by lazy { pieces.map { it?.let(::wire) } }

    return pieces.size <= each.maxOf { it?.pieces?.size ?: 0 } && each.all { seat ->
        // Most often all of it is as the seat sees it, which needs no closer look
        seat != null && (this == seat.copy(place = place, layout = layout, secret = emptyList()) || sent(seat).let { its -> fields.all { (field, value) -> its[field] == value } } &&
            (theirs.isEmpty() || theirs.sum() == seat.chips.sum() + seat.theirs.sum()) &&
            faces.withIndex().all { (position, face) -> face == null || seat.pieces.getOrNull(position)?.let { face partOf wire(it) || face == it.hidden } == true })
    }
}

/** As a piece looks to whoever sees nothing of it, as a tower lying dark does where one stands lit, if it shows at all. */
private val Piece.hidden: JsonElement? get() = seenAlsoAs(null)?.let(::wire)

/** Whether this is [other] with no more than some of what that has left unknown or unsaid, as a soldier seen from behind is of one whose rank shows. */
private infix fun JsonElement.partOf(other: JsonElement): Boolean = when {
    this == other || this is JsonNull || this == JsonPrimitive("") -> true
    this is JsonObject && other is JsonObject -> keys == other.keys && all { (key, value) -> value partOf other.getValue(key) }
    this is JsonArray && other is JsonArray -> size == other.size && zip(other).all { (one, its) -> one partOf its }
    else -> false
}

/** Whether the time of its timer, if it has one, is up by chance, or because nobody can move until it is: one so short that it is never waited for is up as often as not. */
fun Match<*>.isTimeUp(random: Random): Boolean = timer?.let { able.isEmpty() || random.nextInt(if (it < 1.seconds) 2 else 20) == 0 } == true
