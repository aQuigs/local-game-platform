package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with

/** For how many seconds more anyone may add to the last contribution, how a vote is seen before it counts, how it may be swayed, and how long the AI and the Reptilians take. */
private const val LAST_CALL = 5
private const val SEEN = 2
private const val SWAYED = 5
private const val TRADING = 20

// Actions

/** What [seat] spends on [action], or null where it can't pay that. */
internal fun DoomedState.cost(seat: Seat, action: Action): Purse? = when {
    action == Action.PROPAGANDIZE && !isA(seat, Civilization.CORPORATOCRACY) -> Purse(resources = 1)
    action == Action.INVADE && !isA(seat, Civilization.DEMOCRACY) -> Purse(influence = 1)
    action == Action.NUKE -> Purse(resources = if (isA(seat, Civilization.AUTOCRACY)) 5 else 8)
    else -> Purse()
}.takeIf { it.resources <= this[seat].resources && it.influence <= this[seat].influence }

private fun DoomedState.isForbidden(seat: Seat, action: Action): Boolean = when (action) {
    Action.PRODUCE -> isBefore(seat, Event.OUT_OF_FUEL) || isUp(Event.STRIKE) || isUp(Event.NEO_LUDDISM) && isA(seat, Civilization.TECHNOCRACY)
    Action.INDOCTRINATE -> false
    Action.PROPAGANDIZE -> isA(seat, Civilization.CORPORATOCRACY).let { if (it) isUp(Event.BOYCOTT) else isUp(Event.CORPORATE_TAKEOVER) }
    Action.INVADE, Action.NUKE -> isBefore(seat, Event.FAREWELL_TO_ARMS) || isUp(Event.COLD_WAR)
}

/** Whom [seat] can do [action] to. The Reptilians have nothing to invade for, nor the AI anyone to convince. */
internal fun DoomedState.targets(seat: Seat, action: Action): List<Seat> = when (action) {
    Action.PROPAGANDIZE -> players - seat - ai
    Action.INVADE -> players - seat - reptilians
    Action.NUKE -> (players - seat).filterNot { isUp(Event.SINGULARITY) && isA(it, Civilization.TECHNOCRACY) }
    else -> listOf(seat)
}

/** What [seat] may do on its turn: anything it can pay for that no event forbids, but only a nuke where it owes one and can launch it. */
internal fun DoomedState.actions(seat: Seat): List<Action> = Action.entries.filter { !isForbidden(seat, it) && cost(seat, it) != null && targets(seat, it).isNotEmpty() }.let { able ->
    if (seat in vengeful && Action.NUKE in able) listOf(Action.NUKE) else able
}

internal fun DoomedState.acting(seat: Seat, action: Action, at: Seat = seat): DoomedState {
    val cost = checkNotNull(cost(seat, action))
    val paid = losing(seat, Token.RESOURCE, cost.resources).losing(seat, Token.INFLUENCE, cost.influence)
    val whom = nameOf(at)

    val done = when (action) {
        Action.PRODUCE -> (if (isA(seat, Civilization.TECHNOCRACY)) 3 else 2).let { many ->
            paid.gaining(seat, Token.RESOURCE, many).losing(seat, Token.RESOURCE, laid.count { it.event == Event.SHORTAGE && it.before == seat }).saying("produces ${Token.RESOURCE.counted(many)}", seat)
        }
        Action.INDOCTRINATE -> (if (isA(seat, Civilization.THEOCRACY)) 2 else 1).let { paid.gaining(seat, Token.INFLUENCE, it).saying("indoctrinates for $it Influence", seat) }
        Action.PROPAGANDIZE -> paid.moving(at, seat, Token.INFLUENCE, 1).saying("propagandizes against $whom", seat)
        Action.INVADE -> paid.moving(at, seat, Token.RESOURCE, if (isUp(Event.WORLD_DOMINATION) && isA(at, Civilization.AUTOCRACY)) 1 else 2).saying("invades $whom", seat, Sound.SHOT)
        Action.NUKE -> paid.launching(seat, at)
    }
    val token = if (action == Action.PRODUCE || action == Action.INVADE) Token.RESOURCE else Token.INFLUENCE
    val took = if (action.hasTarget) this[at][token] - done[at][token] else done[seat][token] - paid[seat][token]

    return done.copy(deeds = deeds + (seat to Deed(seat, action, at.takeIf { action.hasTarget }, took, left)))
        .run { if (action == Action.INVADE || action == Action.PROPAGANDIZE) showing(at, token) else this }.acted(seat)
}

/** Has everyone see for a while how much of [token] this [seat] has, whatever lets it hide that. */
internal fun DoomedState.showing(seat: Seat, token: Token): DoomedState = copy(shown = shown + (seat to token to left - DoomedState.ANSWERING))

internal fun DoomedState.launching(by: Seat, at: Seat): DoomedState = asking(Ask.Falling(by, at)).saying("launches a nuke at ${nameOf(at)}!", by, Sound.TIME_UP)

/** What the turn of [seat] costs it once it has acted, and on to the next. */
internal fun DoomedState.acted(seat: Seat): DoomedState = this
    .run { if (lies(Event.FALLOUT)?.before == seat) losing(seat, Token.RESOURCE, 1) else this }
    .run { if (isUp(Event.RELIABLE_SOURCES) && isA(seat, Civilization.AUTOCRACY)) losing(seat, Token.INFLUENCE, 1) else this }
    .copy(vengeful = vengeful - seat, ordered = ordered - seat)
    .afterTurn(seat)

private fun DoomedState.afterTurn(seat: Seat): DoomedState {
    val act = stage as Stage.Act
    val circle = circle
    val ahead = circle.indexOf(act.first).let { circle.drop(it) + circle.take(it) }
    val next = ahead.drop(ahead.indexOf(seat) + 1).firstOrNull(::isIn) ?: return marauded().toContribute()

    return copy(stage = act.copy(turn = next)).run {
        // In a new action round nobody is skipped twice
        if (next in skipped) copy(skipped = skipped - next, ordered = ordered - next).saying("skips an action", next).afterTurn(next) else this
    }
}

private fun DoomedState.toActions(): DoomedState {
    if (isUp(Event.LAISSEZ_FAIRE)) return toContribute()
    val first = from(coin).firstOrNull() ?: return this

    return copy(stage = Stage.Act(first, first)).run { if (first in skipped) copy(skipped = skipped - first).saying("skips an action", first).afterTurn(first) else this }
}

/** What the Reptilians or the AI do on their turn. */
private fun DoomedState.playingAlong(seat: Seat): DoomedState = when {
    seat == reptilians -> gaining(seat, Token.INFLUENCE, 1).saying("gain 1 Influence", seat)
    Action.NUKE in actions(seat) ->
        losing(seat, Token.RESOURCE, checkNotNull(cost(seat, Action.NUKE)).resources).launching(seat, after(seat).filter { it in targets(seat, Action.NUKE) }.maxBy { this[it].influence })
    else -> fromProject(seat, 2).saying("takes 2 Resources from the Project", seat)
}.afterTurn(seat)

private fun DoomedState.marauded(): DoomedState {
    val card = lies(Event.MARAUDERS) ?: return this
    val next = after(checkNotNull(card.before)).firstOrNull(::isReal) ?: return this

    return copy(laid = laid - card + card.copy(before = next)).losing(next, Token.RESOURCE, 2).saying("is raided by marauders", next)
}

// Contributions

private fun DoomedState.toContribute(): DoomedState = when {
    isUp(Event.COLD_WAR) -> copy(stage = Stage.Resolve).playing(Case(Event.COLD_WAR, coin, isLater = true))
    // Nobody is told so where they can't see it
    living.all { this[it].resources == 0 && !isHidden(it, Token.RESOURCE) } -> copy(given = given.map { 0 }).contributed()
    else -> copy(stage = Stage.Contribute(), given = given.map { 0 })
}

internal fun DoomedState.contributing(seat: Seat, many: Int): DoomedState = (given[seat.index] + many).let { sum ->
    losing(seat, Token.RESOURCE, many).copy(project = project + many, given = given.with(seat, sum), stage = Stage.Contribute(LAST_CALL)).saying("contributes $sum", seat, Sound.DROP)
}

private fun DoomedState.contributed(): DoomedState {
    val counted = copy(
        idle = everyone.map { if (given[it.index] > 0) 0 else idle[it.index] + 1 },
    ).run { lies(Event.FAREWELL_TO_ARMS)?.takeIf { given[it.before!!.index] >= PEACE }?.let(::clearing) ?: this }
    val most = given.max()
    val leaders = living.filter { most > 0 && given[it.index] == most }

    return when (leaders.size) {
        0 -> counted.nextRound()
        1 -> counted.awarded(leaders.single())
        else -> counted.copy(stage = Stage.Resolve).asking(counted.vote(Matter.Tie, leaders, "Who wins the tie?"))
    }
}

/** What it takes to be rid of [Event.FAREWELL_TO_ARMS]. */
private const val PEACE = 6

/** [seat] contributed the most. */
private fun DoomedState.awarded(seat: Seat): DoomedState = copy(coin = seat, stage = Stage.Draw).run {
    if (isUp(Event.TINFOIL_HATS)) saying("contributed the most and draws an event", seat) else gaining(seat, Token.INFLUENCE, 1).saying("contributed the most: 1 Influence and an event", seat)
}

// Events

internal fun DoomedState.drawing(seat: Seat): DoomedState {
    val event = deck.first()
    val without = copy(deck = deck.drop(1), stage = Stage.Resolve)

    return if (event.isClandestine) without.copy(hands = hands.with(seat, hands[seat.index] + event)).saying("draws a clandestine event", seat)
    // Under the deck until it is laid on the table, if it ever is
    else without.copy(deck = without.deck + event).saying("draws a public event", seat).reading(Case(event, seat))
}

/** Has [case] read aloud, unless what it asks first is up to its reader anyway. */
private fun DoomedState.reading(case: Case): DoomedState {
    val next = playing(case)
    val first = next.asks.lastOrNull() as? Ask.Pick

    return if (first?.of == setOf(case.by) && next.copy(asks = asks) == this) next else asking(Ask.Read(case))
}

/** With [ask] to be settled before anything else, unless there is nobody to ask or nothing to choose from, or no time for everyone to agree. */
internal fun DoomedState.asking(ask: Ask): DoomedState = when {
    ask is Ask.Pick && (ask.of.isEmpty() || ask.options.isEmpty() || left == 0 && ask.settling == Settling.ALL) -> this
    ask is Ask.Tokens -> ask.copy(owed = ask.owed.filterKeys(::isIn), with = ask.with.filterTo(mutableSetOf(), ::isIn)).let { if (it.owed.isEmpty()) this else copy(asks = asks + it) }
    else -> copy(asks = asks + ask)
}

internal fun DoomedState.vote(matter: Matter, among: Collection<Seat>, asks: String, settling: Settling = Settling.MOST): Ask.Pick =
    // Where nobody may vote, everyone does
    Ask.Pick(matter, voters.ifEmpty { living }.toSet(), among.map(Option::Who), settling, asks)

internal fun DoomedState.voting(case: Case, asks: String): DoomedState = asking(vote(Matter.Of(case), living, asks))

internal fun DoomedState.electing(case: Case, asks: String): DoomedState = asking(vote(Matter.Of(case), living, asks, Settling.ALL))

/** [seat] picks [option] of what is asked last. */
internal fun DoomedState.picking(seat: Seat, option: Option): DoomedState {
    val ask = asks.last() as Ask.Pick

    return copy(asks = asks.dropLast(1) + ask.copy(picks = ask.picks + (seat to option))).polled()
}

/** Settles what is asked last, if that is now answered. */
private fun DoomedState.polled(): DoomedState {
    val ask = asks.lastOrNull() as? Ask.Pick ?: return this
    if (ask.outcome != null) return this

    return when (ask.settling) {
        Settling.FIRST -> ask.picks.values.firstOrNull()?.let { settled(ask, it) }
        Settling.EACH -> if (ask.picks.keys.containsAll(ask.of)) settled(ask, ask.options.first()) else null
        Settling.ALL -> ask.picks.values.distinct().singleOrNull()?.takeIf { ask.picks.keys.containsAll(ask.of) }?.let { showing(ask, it) }
        Settling.MOST -> if (!ask.picks.keys.containsAll(ask.of)) null else {
            val votes = ask.picks.entries.groupBy({ it.value }, { votes(it.key) }).mapValues { it.value.sum() }

            votes.filterValues { it == votes.values.max() }.keys.singleOrNull()?.let { showing(ask, it) } ?: tied(ask)
        }
    } ?: this
}

/** Has everyone see how a vote went before it counts, and those who can afford to, sway it. */
private fun DoomedState.showing(ask: Ask.Pick, outcome: Option): DoomedState =
    copy(asks = asks.dropLast(1) + ask.copy(outcome = outcome, wait = if (swayers.isEmpty()) SEEN else SWAYED)).run { if (outcome is Option.Who) saying("is chosen", outcome.seat) else this }

/** Who may change how a vote went. */
internal val DoomedState.swayers: List<Seat> get() = if (isUp(Event.CORPORATE_TAKEOVER)) all(Civilization.CORPORATOCRACY).filter { this[it].resources > 0 } else emptyList()

internal fun DoomedState.swaying(seat: Seat, ask: Ask.Pick, option: Option): DoomedState =
    losing(seat, Token.RESOURCE, 1).copy(asks = asks.dropLast(1) + ask.copy(outcome = option, wait = SWAYED)).saying("changes the outcome" + if (option is Option.Who) " to ${nameOf(option.seat)}" else "", seat)

private fun DoomedState.tied(ask: Ask.Pick): DoomedState = when {
    // With the time up, no vote is held a third time
    left == 0 && ask.tied > 0 -> settled(ask, ask.options.minBy { option -> (option as Option.Who).seat.let { circle.inTurnFrom((stage as? Stage.Board)?.seated?.firstOrNull() ?: coin).indexOf(it) } })
    else -> copy(asks = asks.dropLast(1) + ask.copy(picks = emptyMap(), tied = ask.tied + 1)).saying("It’s a tie. Vote again!")
}

private fun List<Seat>.inTurnFrom(seat: Seat) = indexOf(seat).let { drop(it + 1) + take(it + 1) }

/** Goes on from what [ask], the last that was asked, came to. */
private fun DoomedState.settled(ask: Ask.Pick, option: Option): DoomedState = copy(asks = asks.dropLast(1)).run {
    when (val matter = ask.matter) {
        is Matter.Of -> playing(matter.case.told(option, ask.picks))
        Matter.Tie -> awarded((option as Option.Who).seat)
        Matter.Seat -> (stage as Stage.Board).let { copy(stage = if (option is Option.Who) it.copy(seated = it.seated + option.seat) else it.copy(seats = it.seated.size)) }
        Matter.Overboard -> thrown((option as Option.Who).seat)
        is Matter.Charge -> if (option == GUILTY) punishing(matter.event, matter.accused) else saying("did nothing of the kind", matter.accused)
    }
}

internal val GUILTY = Option.Word("Guilty")
internal val INNOCENT = Option.Word("Not guilty")

/** Without [card] on the table, which goes under the deck, nor anything that is still asked about it. */
internal fun DoomedState.clearing(card: Laid): DoomedState {
    val other = if (card.event == Event.REPTILIAN_OVERLORDS) reptilians else if (card.event == Event.ARTIFICIAL_INTELLIGENCE) ai else null
    // While it is still known who is next after them
    val passed = if (other != null && (stage as? Stage.Act)?.turn == other) afterTurn(other) else this
    val cleared = passed.copy(laid = passed.laid - card, deck = passed.deck + card.event, asks = passed.asks.filterNot { it.case?.event == card.event || (it as? Ask.Pick)?.matter.let { matter -> matter is Matter.Charge && matter.event == card.event } })

    return if (other == null) cleared else cleared.run { copy(purses = purses.with(other, Purse()), fates = fates.with(other, Fate.OUT)) }.forgetting(other)
}

// Elimination

private fun DoomedState.landing(nuke: Ask.Falling): DoomedState {
    val (by, at) = nuke
    val scapegoat = laid.firstOrNull { it.event == Event.BLAME && it.before == at }
    val isAvenged = laid.any { it.event == Event.MUTUALLY_ASSURED_DESTRUCTION && it.before == at && it.held }
    val fallout = lies(Event.FALLOUT)?.takeIf { it.before == null }
    val next = after(at).firstOrNull { isReal(it) && it != at }
    val isGiant = isReal(at) && lies(Event.SLEEPING_GIANT) != null

    // What answers a nuke may do so once it has landed too, but not what has been denied
    val deed = deeds[by]?.takeIf { it.action == Action.NUKE && it.at == at }?.copy(left = left) ?: Deed(by, Action.NUKE, at, 0, left)

    return copy(asks = asks - nuke, deeds = deeds + (by to deed))
        .run { if (scapegoat == null) this else clearing(scapegoat).gaining(by, Token.INFLUENCE, 10) }
        .run { if (fallout == null) this else copy(laid = laid - fallout + fallout.copy(before = next)) }
        .eliminating(at)
        .run { if (isAvenged && isIn(by)) eliminating(by) else this }
        .saying(if (isAvenged) "and ${nameOf(by)} are both eliminated" else "is eliminated", at, Sound.BLAST)
        .run { if (isGiant) playing(Case(Event.SLEEPING_GIANT, at, isLater = true)) else this }
}

/** Takes [seat] out of the game, with its tokens, its cards and whatever was asked of it. */
internal fun DoomedState.eliminating(seat: Seat, fate: Fate = Fate.OUT): DoomedState {
    if (!isReal(seat)) return laid.first { it.event == if (seat == ai) Event.ARTIFICIAL_INTELLIGENCE else Event.REPTILIAN_OVERLORDS }.let(::clearing)

    // In turn, each player may still take from the zone
    val zone = asks.firstNotNullOfOrNull { ask -> ask.case?.takeIf { it.event == Event.NUCLEAR_ZONE && seat in ask.awaited } }

    // Allies are bound beyond death, and marauders go on to the next
    val gone = laid.filter { it.before == seat && it.event != Event.FORM_AN_ALLIANCE && it.event != Event.MARAUDERS }

    return copy(
        purses = purses.with(seat, Purse()),
        fates = fates.with(seat, fate),
        hands = hands.with(seat, emptyList()),
        laid = laid - gone.toSet(),
        deck = deck + hands[seat.index] + gone.map { it.event },
        given = given.with(seat, 0),
        calling = calling - seat,
        countdown = countdown?.run { copy(on = on - seat) },
        slipped = slipped?.takeIf { it.seat != seat },
        ordered = ordered.filter { (whose, by) -> whose != seat && by != seat },
        skipped = skipped - seat,
        vengeful = vengeful - seat,
        stage = if (stage is Stage.Board) stage.copy(seated = stage.seated - seat) else stage,
    ).forgetting(seat).run { if (zone == null) this else playing(zone.told(LEAVES_IT)) }
}

/** With nothing left to ask [seat], or about it. */
private fun DoomedState.forgetting(seat: Seat): DoomedState = copy(
    asks = asks.mapNotNull { ask ->
        when (ask) {
            is Ask.Read -> ask.takeIf { ask.case.by != seat }
            is Ask.Falling -> ask.takeIf { ask.at != seat }
            is Ask.Pick -> if (ask.matter is Matter.Charge && ask.matter.accused == seat) null else ask.copy(of = ask.of - seat, options = ask.options - Option.Who(seat), picks = (ask.picks - seat).filterValues { it != Option.Who(seat) }).takeIf { it.of.isNotEmpty() && it.options.isNotEmpty() && ask.outcome != Option.Who(seat) }
            is Ask.Tokens -> ask.copy(owed = ask.owed - seat, with = ask.with - seat).takeIf { it.owed.isNotEmpty() && (it.way == Way.DISCARD || it.with.isNotEmpty()) }
        }
    },
)

// The clock

/** A second goes by. */
internal fun DoomedState.ticked(): DoomedState = copy(
    left = maxOf(left - 1, 0),
    countdown = countdown?.run { copy(left = left - 1, on = on intersect deciding) }?.takeIf { it.on.isNotEmpty() },
    slipped = slipped?.takeIf { it.left - left < DoomedState.ANSWERING },
    // Once the time is up, no finger is asked for anymore
    laid = laid.map { if (it.hasButton && !it.held && left > 1) it.copy(grace = it.grace - 1) else it },
).run { laid.firstOrNull { it.hasButton && !it.held && it.grace <= 0 }?.let(::lifting) ?: this }
    .run { countdown?.takeIf { it.left <= 0 }?.let(::countedOut) ?: this }
    .waited()
    .run { if (left == 0 && this@ticked.left > 0) timedOut() else this }
    .run { if (awaited == this@ticked.awaited) this else copy(moved = left) }

/** What anyone could have answered is dropped. Whoever else took too long is out. */
private fun DoomedState.countedOut(late: Countdown): DoomedState = copy(countdown = null).run {
    if (asks.lastOrNull()?.isAnyones == true) copy(asks = asks.dropLast(1)).saying("Nobody has decided in time")
    else late.on.fold(this) { state, seat -> state.eliminating(seat) }.saying("took too long, and is eliminated", late.on.first(), Sound.BUST)
}

/** A second less to wait for what comes by itself. */
private fun DoomedState.waited(): DoomedState {
    val ask = asks.lastOrNull()

    return when {
        ask is Ask.Falling -> if (ask.wait > 1) copy(asks = asks.dropLast(1) + ask.copy(wait = ask.wait - 1)) else landing(ask)
        ask is Ask.Pick && ask.outcome != null -> if (ask.wait > 1) copy(asks = asks.dropLast(1) + ask.copy(wait = ask.wait - 1)) else settled(ask, ask.outcome)
        ask != null || left == 0 -> this
        stage is Stage.Contribute -> if (stage.quiet > 1) copy(stage = Stage.Contribute(stage.quiet - 1)) else contributed()
        stage is Stage.Act && !isReal(stage.turn) -> playingAlong(stage.turn)
        stage is Stage.Trade -> if (stage.seconds < TRADING) copy(stage = stage.copy(seconds = stage.seconds + 1)) else passedLeft()
        else -> this
    }
}

/** Whether the next second ends something that a move just before it should beat. */
internal val DoomedState.isLastSecond: Boolean get() = left == 1 || countdown?.left == 1 || laid.any { it.hasButton && !it.held && it.grace == 1 && left > 1 } || when (val ask = asks.lastOrNull()) {
    is Ask.Falling -> ask.wait == 1
    is Ask.Pick -> ask.outcome != null && ask.wait == 1
    null -> (stage as? Stage.Contribute)?.quiet == 1
    else -> false
}

/** Nothing more is done but what an event has already begun, and what everyone would have to agree on is off. */
private fun DoomedState.timedOut(): DoomedState = copy(
    asks = asks.filterNot { it is Ask.Pick && it.settling == Settling.ALL && it.outcome == null || it is Ask.Falling && stage != Stage.Resolve },
).saying("Time’s up!", sound = Sound.BUZZER)

// Rounds

/** Goes on once nothing is asked any more. */
internal fun DoomedState.goingOn(): DoomedState {
    val polled = reckoned().polled()

    return when {
        polled != this -> polled.goingOn()
        stage is Stage.Over || stage == Stage.Flip || asks.isNotEmpty() -> this
        stage is Stage.Board -> this
        left == 0 || living.isEmpty() -> toBoard()
        stage is Stage.Act && !isIn(stage.turn) -> afterTurn(stage.turn).goingOn()
        stage == Stage.Draw && !isIn(coin) -> nextRound().goingOn()
        stage is Stage.Trade -> traded()
        stage == Stage.Resolve -> nextRound().goingOn()
        else -> this
    }
}

internal fun DoomedState.nextRound(): DoomedState {
    val over = laid.filter { it.event.kind == Kind.NEXT_ROUND && it.round < round }
    val next = over.fold(this) { state, card -> state.clearing(card) }.copy(round = round + 1)

    return if (next.isUp(Event.ANARCHY)) next.copy(stage = Stage.Trade(civilizations)) else next.toActions()
}

/** With [seat]'s civilization for that of [other], as they agreed. */
internal fun DoomedState.trading(seat: Seat, other: Seat): DoomedState {
    val trade = stage as Stage.Trade
    if (trade.offers[other] != seat) return copy(stage = trade.copy(offers = trade.offers + (seat to other)))
    val swapped = civilizations.with(seat, civilizations[other.index]).with(other, civilizations[seat.index])

    return copy(civilizations = swapped, stage = trade.copy(offers = trade.offers.filter { (from, to) -> from != seat && from != other && to != seat && to != other })).saying("and ${other.named} trade", seat)
}

/** Goes on once everyone has another civilization than before, which more of one than of all others can't. */
private fun DoomedState.traded(): DoomedState {
    val before = (stage as Stage.Trade).before
    if (!isUp(Event.ANARCHY)) return toActions()
    val most = Civilization.entries.maxOf { each -> living.count { before[it.index] == each } }

    return when {
        most * 2 > living.size -> passedLeft()
        living.all { civilizations[it.index] != before[it.index] } -> toActions()
        else -> this
    }
}

private fun DoomedState.passedLeft(): DoomedState {
    val theirs = living.associateWith { seat -> civilizations[living[(living.indexOf(seat) + living.size - 1) % living.size].index] }

    return copy(civilizations = everyone.map { theirs[it] ?: civilizations[it.index] }).saying("Everyone passes their civilization left").toActions()
}

// The rocket

private fun DoomedState.toBoard(): DoomedState {
    val costs = (if (isUp(Event.INFLATION)) 3 * players.size else 0) + if (isUp(Event.UNEXPECTED_COSTS)) 10 else 0
    val paid = removing(costs)
    val seats = minOf(paid.built, if (isUp(Event.MAX_CAPACITY)) 2 else Int.MAX_VALUE)
    val barred = players.filter { isBefore(it, Event.DEATH_BY_COMMITTEE) || isUp(Event.THERE_IS_NO_GOD) && isA(it, Civilization.THEOCRACY) }

    return paid.copy(stage = Stage.Board(seats, barred = barred.toSet()), countdown = null, calling = emptyMap(), deeds = emptyMap()).saying(if (seats == 0) "The rocket never gets off the ground" else "The rocket has $seats ${if (seats == 1) "seat" else "seats"}")
}

/** What happens next as everyone boards, until there is nothing left but to fly. */
internal fun DoomedState.boarding(): DoomedState {
    val board = stage as Stage.Board
    val left = players - board.seated.toSet() - board.barred
    val executor = lies(Event.EXECUTOR)?.before?.takeIf(::isIn)

    return when {
        board.seated.size >= board.seats || left.isEmpty() -> boarded(board)
        executor != null -> asking(Ask.Pick(Matter.Seat, setOf(executor), left.map(Option::Who) + NOBODY, Settling.FIRST, "Who boards next?"))
        else -> {
            val next = nextAboard(board, left)

            if (next.size == 1) copy(stage = board.copy(seated = board.seated + next)).saying("boards the rocket", next.single()) else asking(vote(Matter.Seat, next, "Who boards next?"))
        }
    }
}

private val NOBODY = Option.Word("Nobody else")

/** Who is next to board: several only where they are tied for fewer seats than they are, or for being the first where that matters. Tied for the most Resources, those with more Influence go first. */
private fun DoomedState.nextAboard(board: Stage.Board, left: List<Seat>): List<Seat> {
    val isRichest = isUp(Event.ONE_PERCENT) && board.seated.isEmpty()
    val rank = compareBy<Seat> { if (isRichest) -this[it].resources else if (isUp(Event.CHAOS)) this[it].influence else -this[it].influence }.thenBy { if (isRichest) -this[it].influence else -this[it].resources }
    val first = left.minWith(rank)
    val tied = left.filter { rank.compare(it, first) == 0 }
    val isFirst = isRichest || board.seated.isEmpty() && isUp(Event.POPULATION_CONTROL)

    return if (tied.size > board.seats - board.seated.size || isFirst) tied else listOf(first)
}

/** Whoever can only be saved with another, or without them, gives their seat up to the next, and once that is settled the rocket flies. */
private fun DoomedState.boarded(board: Stage.Board): DoomedState {
    val parted = laid.firstNotNullOfOrNull { card ->
        val pair = setOfNotNull(card.by, card.before)
        val aboard = pair intersect board.seated.toSet()

        when {
            card.event == Event.FORM_AN_ALLIANCE && aboard.size == 1 -> aboard to "stays behind with an ally"
            card.event == Event.SWORN_ENEMIES && aboard.size == 2 -> aboard to "and an enemy both stay behind"
            else -> null
        }
    }
    val first = board.seated.firstOrNull()

    return when {
        parted != null -> parted.let { (off, why) -> copy(stage = board.copy(seated = board.seated - off, barred = board.barred + off)).saying(why, off.first()) }
        isUp(Event.POPULATION_CONTROL) && first != null && isReal(first) && board.seated.size > 1 ->
            asking(Ask.Pick(Matter.Overboard, setOf(first), (board.seated - first).map(Option::Who), Settling.FIRST, "Who goes overboard?"))
        else -> flying(board.seated)
    }
}

/** Without [seat], who has been thrown off the rocket, nor an ally of theirs, who can't be saved alone. */
private fun DoomedState.thrown(seat: Seat): DoomedState {
    val allies = laid.filter { it.event == Event.FORM_AN_ALLIANCE }.map { setOf(it.by, it.before) }.filter { seat in it }.flatten().toSet()

    return flying((stage as Stage.Board).seated.filter { it != seat && it !in allies }).saying("goes overboard", seat, Sound.DROP)
}

private fun DoomedState.flying(seated: List<Seat>): DoomedState = copy(stage = Stage.Over(seated))

/** Who has won: whoever got away, and if nobody else did, the Order that wanted just that. */
internal fun DoomedState.winners(over: Stage.Over): Set<Seat> = buildSet {
    addAll(everyone.filter { fates[it.index] == Fate.AWAY })
    addAll(over.seated.filter(::isReal))
    if (over.seated.isEmpty()) addAll(living.filter { isBefore(it, Event.SACRED_CATACLYSM) })
}
