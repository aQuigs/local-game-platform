package com.sqftware.gamenight.table

import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What one seat is told after every move. */
data class Snapshot(
    val version: Int,
    val view: TableView,
    val moves: List<Move>,
    /** The version at which this seat was first offered [moves]: a move answers any snapshot from then on. */
    val offeredSince: Int,
    /** Every seat the game is waiting on, which a seat offered [moves] need not be. */
    val toAct: Set<Seat>,
    val outcome: Outcome?,
    /** The version that prompted each of [moves], which is null for one that nobody races to make. Empty when no seat has one to race for. */
    val promptedSince: List<Int?> = emptyList(),
    val timer: Timer? = null,
    /** How it went, once it is over. */
    val results: Results? = null,
    /** The positions in [moves] of those that its seat's screen may show [at once][TableView.atOnce], before the host answers. */
    val atOnce: List<Int> = emptyList(),
    /** Where it is shown ahead of the host, the places of the pieces that its seat has moved, which the host has yet to confirm. Null for one the host sent, or where that holds back nothing. */
    val unsure: Set<PiecePlace>? = null,
    /** What this seat may set aside for its next turn while it waits, as [Game.premoves]. */
    val premoves: List<Premove> = emptyList(),
    /** The one of them that its player has set aside, which no device but their own is told. */
    val queued: Premove? = null,
    val hold: Hold? = null,
    /** As [Game.isStudied]. Never once it is over, and an older host never says. */
    val isStudied: Boolean = false,
    /** How each seat's hand lies that [PileView.isHandled] and has any cards, alike for everyone. */
    val handled: Map<Seat, Handling> = emptyMap(),
    /** The version to show the last move again from, just before it was made, and how far into the match this one comes as that is shown. Null in a game that is not [replayed][Game.isReplayed]. */
    val replaysFrom: Int? = null,
    val replaysAt: Duration = Duration.ZERO,
    /** Whether this device has a last move to show again, or null where it never does, how many times its table has started afresh for one, and whether this is part of that. No other device is told. */
    val hasLastMove: Boolean? = null,
    val replays: Int = 0,
    val isReplay: Boolean = false,
) {
    /** The moves that seats race to make, each with the version that prompted it. */
    val prompted: Map<Move, Int> get() = moves.zip(promptedSince).mapNotNull { (move, since) -> since?.let { move to it } }.toMap()

    val raced: Set<Move> get() = prompted.keys

    val isAhead: Boolean get() = unsure != null

    /**
     * Whether the table is covered, for nobody to [study][isStudied] it for free: while it waits for someone to be back, and while its player is [aside], by
     * a line that is down or to say whether to pause or leave, though time runs on then. Not in the seconds before it goes on, which are to look back at it.
     */
    fun isCovered(aside: Boolean): Boolean = isStudied && (aside || hold != null && hold.goesOn == null)

    /**
     * What its seat's screen shows on making [move] against the version numbered [seen], until the host answers: the table as the gesture
     * leaves it, and of what to do only what names no piece, which is not to be made yet, with nothing to set aside, as what [premoves] name
     * may have moved. One that [goes on][Move.isOngoing] holds back nothing. Null where the move is not shown at once, or where the host would not take it against [seen], as once it has: its seat
     * is then offered moves afresh.
     */
    fun ahead(move: Move, seen: Int): Snapshot? {
        if (seen !in offeredSince..version || moves.indexOfFirst { it.covers(move) } !in atOnce) return null

        val made = view.atOnce(move) ?: return null
        if (move.isOngoing) return copy(view = made.view)

        return copy(
            view = made.view, moves = moves.filter { it.pieces.isEmpty() && it !is Move.Arrange }, atOnce = emptyList(), unsure = made.unsure, premoves = emptyList(),
            handled = handled.mapValues { (seat, lies) -> lies.after(view.handledBy(seat)?.pieces.orEmpty(), made.view.handledBy(seat)?.pieces.orEmpty()) },
        )
    }

    /** The version from which the time taken over [move] is counted. */
    fun timedFrom(move: Move): Int = promptedSince.getOrNull(moves.indexOfFirst { it.covers(move) }) ?: offeredSince
}

/** Time that seats have, which is so much in all, and up at [end]. */
data class Timer(val lasts: Duration, val end: ComparableTimeMark) {
    /** How much of it is gone. */
    val gone: Duration get() = (lasts + end.elapsedNow()).coerceIn(Duration.ZERO, lasts)
}

/** A match that stands still, with nothing offered: [awaiting] seats whose lines are down, or once none is, until [goesOn] runs out. */
data class Hold(val awaiting: Set<Seat>, val goesOn: Timer? = null)

/** As shown while [hold], if any, stands the match still: nothing is offered, drawn or ticking. */
fun Snapshot.held(hold: Hold?) = if (hold == null) this else copy(view = view.copy(draws = null, ticks = null), moves = emptyList(), promptedSince = emptyList(), atOnce = emptyList(), hold = hold)

/** One game being played, as a value. This is the only place a move is checked and applied, whoever sends it. */
class Match<S> private constructor(
    private val game: Game<S>,
    val seats: List<Seat>,
    val state: S,
    val version: Int,
    private val hidesMoves: Boolean,
    previous: Match<S>?,
    private val mover: Seat?,
    isTimeUp: Boolean = false,
    /** Why what a seat tried came to nothing, until it moves again, or until anyone does where they take turns. */
    private val refusals: Map<Seat, String> = emptyMap(),
    /** Whether each seat has a screen of its own, and so makes for itself the moves that are made together. */
    private val isApart: Boolean = true,
    /** The seats that have made one, while others have yet to. */
    private val ready: Set<Seat> = emptySet(),
    private val resigned: Resigned = Resigned(),
    private val past: Past<S>? = null,
    /** What each seat was dealt in with, where that was before this went on from a [Stand]. */
    boughtIn: List<Int>? = null,
) {
    // Only what it came from and by what, since all that each match along the way offered would be a lot to keep
    private class Past<S>(val change: Change<S>, val earlier: Past<S>?)

    val outcome: Outcome? = game.outcome(state)

    /** Told by the match and not by its game, for no gambling game to forget to show who wins. */
    private val bankrolls: List<Int> = if (game.category == GameCategory.GAMBLING) checkNotNull(game.takings(state)) { "${game.name} tells of no chips" }.each else emptyList()

    /** What each seat was dealt in with, at a gambling game. */
    private val boughtIn: List<Int> = previous?.boughtIn ?: boughtIn ?: bankrolls

    val takings: Takings? get() = if (outcome == null) null else game.takings(state)?.copy(boughtIn = boughtIn.ifEmpty { null })

    private val next: S? = if (outcome == null) game.onward(state) else null

    private val choices: Map<Seat, List<Choice<S>>> = seats.associateWith { seat ->
        if (outcome == null && (next == null || game.canBeStopped(state))) game.choices(state, seat).filterNot { it.together && seat in ready } else emptyList()
    }

    /** What each seat that has yet to make one is offered to make together. */
    private val together: List<Choice<S>> = choices.values.mapNotNull { offered -> offered.firstOrNull { it.together } }

    private val tries: Map<Seat, List<Try>> = choices.mapValues { (seat, offered) -> if (offered.isNotEmpty()) game.tries(state, seat).filter { hidesMoves || it.always } else emptyList() }

    private val seen = BySeat { game.view(state, it) }

    // Made once, as a table that ticks is sent them many times a second. Alike for every seat, since a phone that several share shows what one of them sees
    private val shown = BySeat { seen[it].withMatch() }
    private val views = BySeat(::view)

    /** What every seat alike is shown, made from what was of the match before where that was asked for, and only once this is. */
    private val alike: Lazy<TableView> = previous?.alike?.takeIf { it.isInitialized() }?.value.let { before -> lazy { watched(seats.map(seen::get), before) } }

    /** Of a player alone it is all they see, as they have nobody to keep it from. */
    private val watched: TableView by lazy {
        if (isApart) (if (seats.size == 1) alike.value else game.watched(state, alike.value)).withMatch() else TableView(emptyList())
    }

    /** With what the match tells, and not its game. */
    private fun TableView.withMatch() = copy(
        notice = resigned.last?.let { Notice("resigns", it) } ?: notice,
        facts = facts + resigned.did.map { Fact("Resigned", seats = setOf(it)) },
        hidesMoves = tries.values.any { it.isNotEmpty() },
        bankrolls = this@Match.bankrolls,
    )

    /** Every seat with a legal move, but to resign, which nobody waits for. */
    val able: Set<Seat> = choices.filterValues { it.isNotEmpty() }.keys

    val toAct: Set<Seat> = game.waitingOn(state, able)

    private val staying: Set<Seat> = if (outcome == null) resigned.staying(state) else emptySet()
    private val asked: Set<Seat> = resigned.asked intersect staying

    private val moves: Map<Seat, List<Move>> = choices.mapValues { (seat, _) -> if (seat in asked) listOf(EarlyEnd.RESIGNING.yes, EarlyEnd.RESIGNING.no) else offered(seat, tries.getValue(seat)) }

    /** What [seat] may do, after what it may try, of which those cover the rest where moves are hidden. */
    private fun offered(seat: Seat, tried: List<Try>): List<Move> =
        tried.map { it.move } + choices.getValue(seat).map { it.move }.filterNot { legal -> hidesMoves && tried.any { it.move == legal || it.move.covers(legal) } } + listOfNotNull(EarlyEnd.RESIGNING.ask.takeIf { mayResign(seat) })

    // Never where the next seat to play may be looking on, at one phone
    private val premoves = BySeat { if (isApart && outcome == null && it !in toAct && it !in asked) game.premoves(state, it) else emptyList() }

    private val prompts: Map<Seat, Map<Move, Prompt?>> = choices.mapValues { (seat, offered) -> prompted(offered, previous?.prompts?.get(seat), version) }

    private val offeredSince: Map<Seat, Int> = seats.associateWith { seat ->
        // The mover is offered its moves afresh even when they read the same, since its own move changed what they would do
        // So is it where a word reads the same but answers something else, as OK does once one more card has been played
        val unchanged = previous != null && seat != mover && previous.moves[seat] == moves[seat] && previous.prompts.getValue(seat).worded == prompts.getValue(seat).worded

        if (unchanged) previous.offeredSince.getValue(seat) else version
    }

    /** Since when each seat has had pieces to arrange. With none for a while, those it gets then may be for something else. */
    private val arrangingSince: Map<Seat, Int> = moves.filterValues { offered -> offered.any { it is Move.Arrange } }.mapValues { (seat, _) -> previous?.arrangingSince?.get(seat) ?: version }

    private val lastMoved: Map<Seat, Int> = previous?.lastMoved.orEmpty() + listOfNotNull(mover).associateWith { version }

    private val isPrompted: Boolean get() = prompts.values.any { offered -> offered.values.any { it != null } }

    // None while seats race, where only the host can say who won, and where moves are hidden a race would tell the legal ones apart
    private val atOnce = BySeat { seat ->
        val offered = moves.getValue(seat)

        if (isPrompted) emptyList() else offered.indices.filter { game.showsAtOnce(offered[it], shown[seat]) }
    }

    /** Whether seats now race to make a move, so that the order of all their moves matters. */
    val isRace: Boolean get() = isPrompted && game.isContested(state)

    /** Whether a seat that cannot move now loses by it, as its time runs out or others race it. Not while a result waits, which goes on without whoever is gone. */
    val isRealTime: Boolean get() = isRace || isTimed

    /** Whether the time that runs is the game's own. */
    internal val isTimed: Boolean get() = ready.isEmpty() && timer != null

    /** Whether a seat that gives up leaves the others to play on, as where each has a board of its own. */
    internal val resignsAlone: Boolean get() = game.resigning == null

    /** As [Game.standIn]. */
    internal fun standIn(seat: Seat): Move? = game.standIn(state, seat)

    private val isStudied: Boolean get() = outcome == null && game.isStudied(state) == true

    /** As [Game.isReplayed]. */
    val isReplayed: Boolean get() = game.isReplayed

    /** Whether the move that led here was only tried, and changed nothing but what its seat is told. */
    val wasTried: Boolean get() = mover != null && mover in refusals

    /** Whether something happens next by itself. */
    val goesOnward: Boolean get() = next != null

    /** The match after that, if so. */
    val onward: Match<S>? get() = next?.let { then(it) }

    /** This, then each match that follows it by itself, the last of them [settled]. */
    val onwards: Sequence<Match<S>> get() = generateSequence(this) { it.onward }

    /** As it is once all that happens by itself has, or after [most] steps of it. */
    fun settled(most: Int = Int.MAX_VALUE): Match<S> = onwards.take(most).last()

    /** How long everyone has to see this before that happens. */
    val pause: Duration get() = game.pause(state)

    /** As [Game.isDeadline]. */
    val isDeadline: Boolean get() = game.isDeadline(state)

    /** As [Game.timer]. */
    val timer: Duration? = when {
        outcome != null -> null
        ready.isNotEmpty() -> PATIENCE
        else -> game.timer(state)
    }

    /** As [Game.showsTimer], and [Game.showsTimerTo] where it is shown to a [seat]. */
    fun showsTimer(seat: Seat? = null): Boolean = ready.isEmpty() && game.showsTimer(state) && (seat == null || game.showsTimerTo(state, seat))

    /** How much sooner the [timer] is up for [seat] than it says, as [Game.timeLost]. */
    fun timeLost(seat: Seat): Duration = if (timer == null || ready.isNotEmpty()) Duration.ZERO else game.timeLost(state, seat)

    private val timerFrom: Any? = game.timerFrom(state)

    /** The version it runs from. */
    val timerSince: Int = if (previous != null && previous.timer == timer && previous.timerFrom == timerFrom && previous.ready.isEmpty() == ready.isEmpty() && !isTimeUp) previous.timerSince else version

    /** The match once that time is up. */
    fun timeUp(): Match<S> =
        then(if (ready.isEmpty()) game.timeUp(state) else together.first().run { effect(move) }, isTimeUp = true, refusals = refusals)

    /** The match once the time of [seat] is up, which [lost][timeLost] some of it. */
    fun timeUpFor(seat: Seat): Match<S> = then(game.timeUpFor(state, seat), refusals = refusals)

    /** The match as it goes on after it was cut short or held, as [Game.resumed], or null where that is as it was. */
    fun resumed(): Match<S>? = game.resumed(state).takeIf { it != state }?.let { then(it) }

    private fun then(
        next: S, mover: Seat? = null, isTimeUp: Boolean = false, refusals: Map<Seat, String> = emptyMap(), ready: Set<Seat> = emptySet(), by: Pair<Seat, Move>? = null, resigned: Resigned = this.resigned.copy(last = null),
    ): Match<S> {
        val staying = if (resigned.did.isEmpty() || game.outcome(next) != null) null else resigned.staying(next)
        val isDecided = staying != null && isOver(next, staying)
        val after = staying?.firstOrNull()?.takeIf { isDecided }?.let { game.resigning!!.won(next, it) } ?: next
        // Who resigned is past once that has won the game, or a part of it, or once the others all went out at the same time
        val left = if (!isDecided) resigned else Resigned(last = resigned.last.takeIf { game.outcome(after) != null })

        return Match(game, seats, after, version + 1, hidesMoves, previous = this, mover, isTimeUp, refusals, isApart, ready, left, Past(Change(state, after, by?.first, by?.second, toAct.singleOrNull()), past))
    }

    /** Those still in as of [state] that have yet to resign. */
    private fun Resigned.staying(state: S): Set<Seat> = game.resigning?.run { stillIn(state, seats).toSet() - did }.orEmpty()

    /** Whether those [staying] have nobody left to play against. */
    private fun isOver(state: S, staying: Set<Seat>): Boolean = staying.size < 2 || staying.first().let { game.view(state, it).partners.containsAll(staying - it) }

    private fun mayResign(seat: Seat): Boolean = seat in staying && game.resigning!!.run {
        if (isTogether || isApart && resigned.did.isNotEmpty()) isApart else seat in toAct && room(state)
    }

    /** As it was dealt, to seats that share one screen. */
    fun onOnePhone(): Match<S> = Match(game, seats, state, version, hidesMoves, previous = null, mover = null, isApart = false)

    /** All that a later version of the app needs to go on from here. */
    fun stand(): Stand = Stand(game.stateFormat.encodeToJsonElement(game.serializer, state), resigned.did, boughtIn)

    fun snapshot(seat: Seat): Snapshot {
        val offered = moves.getValue(seat)
        val promptedSince = if (isPrompted) offered.map { prompts.getValue(seat)[it]?.since } else emptyList()

        return Snapshot(version, views[seat], offered, offeredSince.getValue(seat), toAct, outcome, promptedSince, atOnce = atOnce[seat], premoves = premoves[seat], isStudied = isStudied)
    }

    /** [snapshot] for a player with some sense, who where moves are shown tries nothing else. */
    fun shownTo(seat: Seat): Snapshot =
        snapshot(seat).let { if (hidesMoves || seat in asked) it else it.copy(view = it.view.copy(hidesMoves = false), moves = offered(seat, tried = emptyList())) }

    /**
     * What someone at the table without a seat is told, which has no moves. It holds what was shown of the match before, if that was watched,
     * so whoever runs a match for watchers has each one watched as it comes.
     */
    val watching: Snapshot get() = Snapshot(version, watched, emptyList(), offeredSince = 0, toAct, outcome, isStudied = isStudied)

    private fun view(seat: Seat): TableView {
        val view = shown[seat]

        // On a phone they share, seats see what one of them is shown
        if (seat in asked || !isApart && asked.isNotEmpty()) {
            val by = if (seat in asked) seat else asked.first()
            val left = staying - by
            val question = when {
                isOver(state, left) -> "Resign the game?"
                isOver(state, left - shown[by].partners) -> "Resign? The game ends once your partner has too"
                else -> "Resign? The game ends once all but one have"
            }

            return view.copy(notice = Notice(question), ask = "", holdsTaps = true)
        }

        // What was tried from a hand is nobody else's business, nor what was while they were all busy with their own
        val why = refusals[seat] ?: if (!game.hasHands && game.takesTurns) refusals.entries.firstOrNull()?.let { (other, why) -> "${other.named}: $why" } else null

        // The end of the game has the last word
        return if (why != null && outcome == null) view.copy(notice = Notice(why)) else view
    }

    /**
     * The match after [seat] makes [move], or null when that is not offered or is stale. A move is stale once its seat has
     * moved, unless this one [standsAlone], or been offered other moves, since the snapshot numbered [seen], as when a second tap
     * lands after the first was played. Seats acting at once do not make each other stale. A move they race to make is good for as long as what
     * prompted it, and stale once that has gone, as when the card it slaps has been covered by one its seat had yet to see. One of a [Move.Arrange] is good until its seat moves, or has none to arrange.
     * [took] is how long after that the move was made, where it is known. One that was only a try changes nothing but what is said.
     */
    fun play(seat: Seat, move: Move, seen: Int, took: Duration? = null): Match<S>? {
        if (!accepts(seat, move, seen)) {
            return null
        }

        val others = if (game.takesTurns) emptyMap() else refusals - seat
        if (game.resigning != null) resigned.after(seat, move)?.let { return then(state, mover = seat, refusals = others, ready = ready, by = seat to move, resigned = it) }

        val choice = choices.getValue(seat).firstOrNull { it.move.covers(move) }
            ?: return then(state, mover = seat, refusals = others + (seat to tries.getValue(seat).first { it.move.covers(move) }.refusal(move)), ready = ready)

        if (choice.together && isApart && together.size > 1) {
            return then(state, mover = seat, refusals = others, ready = ready + seat)
        }

        val played = choice.effect(move)
        val clocked = if (took == null || choice.prompt == null) played else game.clocked(played, seat, took)

        // More of it may be on its way, made against what was shown before this, as a tilt sent faster than a line answers is
        return then(clocked, mover = seat.takeUnless { move.isOngoing }, refusals = others, by = seat to move)
    }

    /** Whether [results] may take long to work out. */
    val areResultsSlow: Boolean get() = game.stats.readsDrawings

    /** How it went, once it is over, where each version [lasted] so long before the next, and that was [drawn] on its sketches. Without the first nothing is timed. */
    fun results(lasted: List<Duration> = emptyList(), drawn: Map<Int, Drawing> = emptyMap()): Results? {
        if (outcome == null || !game.stats.areAny) return null

        val all = generateSequence(past) { it.earlier }.map { it.change }.toList().asReversed()
        var since = Duration.ZERO
        val changes = all.mapIndexedNotNull { version, change ->
            since += lasted.getOrElse(version) { Duration.ZERO }

            if (change.isNothing) null else change.after(since).also { since = Duration.ZERO }
        }

        return if (changes.isEmpty()) null else game.stats.of(Past(changes, drawn), seats, hasTurns = game.takesTurns && game.hasChoices)
    }

    /** Whether [play] would. A move it would not accept now, it will never accept. */
    fun accepts(seat: Seat, move: Move, seen: Int): Boolean {
        val offered = moves.getValue(seat).firstOrNull { it.covers(move) } ?: return false
        val since = if (offered is Move.Arrange) arrangingSince.getValue(seat) else timedFrom(seat, move)

        return seen in maxOf(lastMoved[seat]?.takeUnless { standsAlone(seat, move) } ?: 0, since)..version
    }

    /** As [Game.movesStandAlone]. */
    fun standsAlone(seat: Seat, move: Move): Boolean = game.movesStandAlone && prompt(seat, move) != null

    /** As [Snapshot.timedFrom]. */
    fun timedFrom(seat: Seat, move: Move): Int = prompt(seat, move)?.since ?: offeredSince.getValue(seat)

    /** What prompted the move offered to [seat] that [move] is made as. */
    /** Whether [move] would only let things go on, as [Choice.isPassing]. */
    fun isPassing(seat: Seat, move: Move): Boolean = choices.getValue(seat).any { it.isPassing && it.move.covers(move) }

    private fun prompt(seat: Seat, move: Move): Prompt? = prompts.getValue(seat).let { offered ->
        if (move in offered) offered[move] else offered.entries.firstOrNull { it.key.covers(move) }?.value
    }

    /** What [make] makes for each seat, once it is first asked for, since a game played ahead with nobody watching asks only for whoever moves. */
    private inner class BySeat<T>(make: (Seat) -> T) {
        private val made = seats.map { lazy { make(it) } }

        operator fun get(seat: Seat): T = made[seat.index].value
    }

    companion object {
        /** How long a result stays for whoever has yet to put it away, who may have put their phone down or lost their line. */
        val PATIENCE = 30.seconds

        /** Deals [game], on a device that has [had] so much of it before if it is [Stocked], to seats on these [teams] where they were picked, and with so many dollars each in [purses] where that limits what they buy in for. */
        fun <S> start(game: Game<S>, players: Int, rules: Rules, seed: Long, had: List<String> = emptyList(), teams: List<Int>? = null, purses: List<Int>? = null): Match<S> {
            require(players in game.players) { "${game.name} takes ${game.players} players, not $players" }

            val played = rules.fitted(game.options, players)
            val dealt = if (game is Stocked<S>) game.start(players, played, seed, had) else game.start(players, played, seed)

            val teamed = if (teams == null) dealt else game.teamed(dealt, teams)
            val ready = if (purses != null && game is GamblingGame<S>) game.boughtInto(teamed, purses) else teamed

            return Match(game, seats(players), ready, version = 0, hidesMoves = !played[showMoves], previous = null, mover = null)
        }

        /**
         * Goes on from where one of [game] [stood], as if it had just been dealt so, whichever version of the app wrote that down. Its seats share a screen unless they are
         * [apart][isApart]. Fails where this version cannot read it, has nothing to show for it or takes it to be over.
         */
        fun <S> from(stood: Stand, game: Game<S>, players: Int, rules: Rules, isApart: Boolean = true): Match<S> {
            val state = game.stateFormat.decodeFromJsonElement(game.serializer, stood.state)
            val match = Match(
                game, seats(players), state, version = 0, hidesMoves = !rules.fitted(game.options, players)[showMoves], previous = null, mover = null, isApart = isApart,
                resigned = Resigned(did = stood.resigned), boughtIn = stood.boughtIn,
            )
            match.seats.forEach(match::snapshot)
            check(match.outcome == null) { "It is over" }

            return match
        }
    }
}

/** What a move offered answers, unchanged since the version numbered [since], so that one made off what was seen since then still means what it meant. */
class Prompt internal constructor(val by: Any, val since: Int)

/** Those with a [word][Move.isWorded]. */
val Map<Move, Prompt?>.worded: Map<Move, Prompt?> get() = filterKeys { it.isWorded }

/** What each of [offered] answers at [version], and since when: since the version before where it answered the same [before]. */
fun <S> prompted(offered: List<Choice<S>>, before: Map<Move, Prompt?>?, version: Int): Map<Move, Prompt?> =
    offered.associate { choice -> choice.move to choice.prompt?.let { by -> before?.get(choice.move)?.takeIf { it.by == by } ?: Prompt(by, version) } }
