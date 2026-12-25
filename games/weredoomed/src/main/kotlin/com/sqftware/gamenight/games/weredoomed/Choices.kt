package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.games.weredoomed.WereDoomed.action
import com.sqftware.gamenight.games.weredoomed.WereDoomed.before
import com.sqftware.gamenight.games.weredoomed.WereDoomed.civilization
import com.sqftware.gamenight.games.weredoomed.WereDoomed.held
import com.sqftware.gamenight.games.weredoomed.WereDoomed.tokens
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with

/** [effect] as this move of [seat]'s, after which whatever then follows by itself does, and nobody counts them down any more if they [decide] with it. */
private inline fun DoomedState.on(move: Move, seat: Seat, prompt: Any? = null, decide: Boolean = true, crossinline effect: DoomedState.() -> DoomedState): Choice<DoomedState> =
    move.then(prompt) { (if (decide) copy(moved = left, countdown = countdown?.run { copy(on = on - seat) }?.takeIf { it.on.isNotEmpty() }) else this).effect().goingOn() }

/** Where [seat], or whoever else plays along, is touched to be pointed at. */
private fun DoomedState.pointingAt(seat: Seat): Move = when (seat) {
    reptilians -> Move.PointAt(WereDoomed.other(Event.REPTILIAN_OVERLORDS), 0)
    ai -> Move.PointAt(WereDoomed.other(Event.ARTIFICIAL_INTELLIGENCE), 0)
    else -> Move.Point(seat)
}

private fun DoomedState.cardOf(seat: Seat): PileId = when (seat) {
    reptilians -> WereDoomed.other(Event.REPTILIAN_OVERLORDS)
    ai -> WereDoomed.other(Event.ARTIFICIAL_INTELLIGENCE)
    else -> civilization(seat)
}

internal fun DoomedState.tokensOf(seat: Seat, token: Token): PileId = when (seat) {
    reptilians -> WereDoomed.otherTokens(Event.REPTILIAN_OVERLORDS, token)
    ai -> WereDoomed.otherTokens(Event.ARTIFICIAL_INTELLIGENCE, token)
    else -> tokens(seat, token)
}

/** How many of [token] are seen to lie before [seat]: one alone where it won't say how many there are, for its own player too, or a watcher could tell when that is all there is. */
internal fun DoomedState.seen(seat: Seat, token: Token): Int = if (isHidden(seat, token)) 1 else this[seat][token]

/** One [token] of [from]'s goes to that pile. */
private fun DoomedState.passing(token: Token, from: Seat, to: PileId) = Move.Play(tokensOf(from, token), listOf(seen(from, token) - 1), to)

private val PLAYING_ALONG = setOf(Event.REPTILIAN_OVERLORDS, Event.ARTIFICIAL_INTELLIGENCE)

/** The events that lie [before] a player, or for everyone, but for those that play along or have a button, which lie by themselves. */
internal fun DoomedState.lying(before: Seat?): List<Laid> = laid.filter { it.before == before && !it.hasButton && it.event !in PLAYING_ALONG }

internal fun DoomedState.placeOf(card: Laid): PiecePlace = when {
    card.event in PLAYING_ALONG -> PiecePlace(WereDoomed.other(card.event), 0)
    card.hasButton -> PiecePlace(WereDoomed.mined(card.event, checkNotNull(card.before)), 0)
    else -> PiecePlace(card.before?.let(::before) ?: WereDoomed.inForce, lying(card.before).indexOf(card))
}

/** What [seat] can answer to what is asked now. */
internal fun DoomedState.answers(seat: Seat): List<Choice<DoomedState>> = when (val ask = asks.lastOrNull()) {
    null, is Ask.Falling -> emptyList()

    is Ask.Read -> when (seat) {
        ask.case.by -> listOf(on(WereDoomed.finish, seat) { copy(asks = asks.dropLast(1)).playing(ask.case) })
        // The reader reads faster for a token or two
        in living if ask.case.event == Event.FILIBUSTER -> handingOver(seat, setOf(ask.case.by)) { token, to -> moving(seat, to, token, 1).saying("pays ${to.named} to read faster", seat) }
        else -> emptyList()
    }

    is Ask.Pick -> when {
        ask.outcome != null -> if (seat in swayers) (ask.options - ask.outcome).map { option -> on(picked(option), seat) { swaying(seat, ask, option) } } else emptyList()
        // What everyone has to agree on can be thought better of
        seat !in ask.of || seat in ask.picks && ask.settling != Settling.ALL -> emptyList()
        else -> (ask.optionsFor(seat) - setOfNotNull(ask.picks[seat])).map { option -> on(picked(option), seat) { picking(seat, option) } }
    }

    is Ask.Tokens -> if (seat !in ask.owed) emptyList() else handing(ask, seat) + if (ask.mayStop) listOf(on(WereDoomed.stop, seat) { stopping(ask, seat) }) else emptyList()
}

private fun DoomedState.picked(option: Option): Move = when (option) {
    is Option.Who -> pointingAt(option.seat)
    is Option.Word -> Move.Say(option.text)
    is Option.Card -> {
        val lying = laid.firstOrNull { it.event == option.event }

        when {
            option.holder != null -> Move.PointAt(held(option.holder), hands[option.holder.index].indexOf(option.event))
            lying != null -> placeOf(lying).let { (pile, position) -> Move.PointAt(pile, position) }
            else -> Move.PointAt(UNDERWAY, 0)
        }
    }
}

/** The event that is being read or resolved. */
internal val UNDERWAY = PileId("underway")

private fun DoomedState.handing(ask: Ask.Tokens, seat: Seat): List<Choice<DoomedState>> = when (ask.way) {
    Way.DISCARD -> Token.entries.filter { isMovable(ask, it, seat) }.map { token -> on(passing(token, seat, WereDoomed.bag(token)), seat) { handing(ask, seat, token, seat) } }

    Way.GIVE -> handingOver(seat, ask.with - seat, ask.token) { token, to -> handing(ask, seat, token, to) }

    Way.TAKE, Way.LOOT -> ask.with.flatMap { from ->
        val isRace = ask.way == Way.LOOT
        // Each token that is there to be grabbed is a race of its own
        val each = Token.entries.filter { isMovable(ask, it, from) }.map { token -> on(passing(token, from, tokens(seat, token)), seat, prompt = if (isRace) token to this[from][token] else null) { handing(ask, seat, token, from) } }

        each + if (isRace) hands[from.index].indices.map { at -> on(Move.PointAt(held(from), at), seat, prompt = hands[from.index][at]) { looting(seat, from, at) } } else emptyList()
    }
}

/** One of [seat]'s tokens for any of [others]. */
private fun DoomedState.handingOver(seat: Seat, others: Set<Seat>, only: Token? = null, effect: DoomedState.(Token, Seat) -> DoomedState) =
    Token.entries.filter { (only == null || it == only) && this[seat][it] > 0 }.flatMap { token -> others.map { to -> on(passing(token, seat, tokensOf(to, token)), seat) { effect(token, to) } } }

/** What it is [seat]'s part to do in the round, while nothing is asked. */
internal fun DoomedState.turn(seat: Seat): List<Choice<DoomedState>> = if (asks.isNotEmpty()) emptyList() else when (stage) {
    is Stage.Act -> if (!isReal(stage.turn) || chooser(stage.turn) != seat) emptyList() else {
        val turn = stage.turn
        val own = actions(turn).flatMap { does ->
            if (does.hasTarget) targets(turn, does).map { at -> on(Move.Play(action(does), listOf(0), cardOf(at)), seat) { acting(turn, does, at) } }
            else listOf(on(Move.PointAt(action(does), 0), seat) { acting(turn, does) })
        }

        own + listOfNotNull(
            on(WereDoomed.bailOut, seat) { fromProject(turn, 6).saying("is too big to fail, and takes 6 Resources", turn) }.takeIf { isBefore(turn, Event.TOO_BIG_TO_FAIL) && this[turn].resources == 0 && project > 0 },
            on(WereDoomed.doom, seat) { fromProject(turn, 8).saying("takes 8 Resources from the Project", turn).acted(turn) }.takeIf { isBefore(turn, Event.SACRED_CATACLYSM) && turn !in vengeful && project > 0 },
        )
    }

    is Stage.Contribute -> (1..this[seat].resources).map { many -> on(WereDoomed.contributing(many), seat) { contributing(seat, many) } }
    Stage.Draw -> if (seat == coin) listOf(on(WereDoomed.draw, seat) { drawing(seat) }) else emptyList()
    is Stage.Trade -> (living - seat - setOfNotNull(stage.offers[seat])).map { other -> on(Move.Point(other), seat) { trading(seat, other) } }
    else -> emptyList()
}

/** Counts down whoever holds everyone up. */
internal fun DoomedState.hurrying(seat: Seat): List<Choice<DoomedState>> = if (countdown != null || (stalling - seat).isEmpty()) emptyList() else
    listOf(on(WereDoomed.countDown, seat, decide = false) { copy(countdown = Countdown(TEN, stalling - seat)).saying("counts down from ten", seat, Sound.KNOCK) })

/** What [seat] can do whoever's turn it is. */
internal fun DoomedState.anytime(seat: Seat): List<Choice<DoomedState>> = buildList {
    hands[seat.index].forEachIndexed { at, event ->
        for (case in playable(seat, event)) add(on(Move.PointAt(held(seat), at, word = wordOf(case)), seat, decide = false) { playingFrom(case) })
        // From the card, or the bags would tell who has it
        if (event == Event.AIRTIGHT_ALIBI) for (token in Token.entries) add(on(Move.Play(held(seat), listOf(at), WereDoomed.bag(token), word = "Slip one out"), seat, decide = false) { slipping(seat, token) })
    }

    for (card in laid) {
        val (pile, position) = placeOf(card)

        when {
            card.isDown -> if (card.by != seat) add(on(Move.PointAt(pile, position, word = "Look"), seat, decide = false) { looking(seat, card) })
            card.event.crime.isNotEmpty() -> add(on(Move.PointAt(pile, position, word = "Caught!"), seat, decide = false) { suspects(seat, card.event).let { if (it.size == 1) catching(seat, card.event, it.single()) else copy(calling = calling + (seat to card.event)) } })
        }
    }

    if (laid.any { it.event == Event.TERRORIST_DEMANDS && it.before == seat && it.held }) for (many in LOTS.filter { it <= project }) add(on(WereDoomed.demanding(many), seat, decide = false) { removing(many).saying("removes $many from the Project", seat) })

    // It takes a card to cheat, and any that they hold could be that
    if (rules[WereDoomed.inRoom]) for (accused in living - seat) for (at in hands[accused.index].indices) {
        add(on(Move.PointAt(held(accused), at, word = "Caught cheating!"), seat, decide = false) { catchingCheat(accused) })
    }
}

/** Puts a finger on each button that [seat] is to keep one on, or lets go of it. */
internal fun DoomedState.fingers(seat: Seat): List<Choice<DoomedState>> = laid.filter { it.hasButton && it.before == seat }.map { card ->
    on(Move.Touch(WereDoomed.button(card.event), 0, isDown = !card.held), seat, decide = false) { if (card.held) lifting(card) else copy(laid = laid.map { if (it == card) it.copy(held = true) else it }) }
}

private const val TEN = 10

/** How many Resources can be removed at once, as often as wanted. */
private val LOTS = listOf(1, 5, 10, 25)

/** Whom [seat] has caught at something, before anything else. */
internal fun DoomedState.accusing(seat: Seat): List<Choice<DoomedState>> =
    calling.getValue(seat).let { event -> suspects(seat, event).map { accused -> on(Move.Point(accused), seat, decide = false) { catching(seat, event, accused) } } } + on(WereDoomed.neverMind, seat, decide = false) { copy(calling = calling - seat) }

/** Plays the clandestine event of [case] from the hand, which goes under the deck. Nobody is told what is about to lie face down. */
private fun DoomedState.playingFrom(case: Case): DoomedState = copy(hands = hands.with(case.by, hands[case.by.index] - case.event), deck = deck + case.event)
    .saying("plays ${if (case.event.liesDown) "a card" else case.event.title}", case.by).playing(case)

private val Event.liesDown get() = this == Event.EMBEDDED_AGENT || this == Event.ENTRAPMENT

/** Says whose action it answers, as others may act in the meantime. */
private fun DoomedState.wordOf(case: Case) = case.deed?.let { "Play on ${nameOf(if (it.by == case.by) checkNotNull(it.at) else it.by)}" } ?: "Play"

/** The event that is being read aloud, which its reader may do as they decide what it leaves to them. */
internal val DoomedState.reading: Case? get() = when (val ask = asks.lastOrNull()) {
    is Ask.Read -> ask.case
    is Ask.Pick -> ask.case?.takeIf { it == underway && it.step == 0 && !it.isLater && ask.of == setOf(it.by) }
    else -> null
}

/** Every way in which [seat] can play [event] just now: once for each action that it can answer, where it waits for one. */
internal fun DoomedState.playable(seat: Seat, event: Event): List<Case> {
    val others = living - seat

    fun answers(isAnswer: (Deed) -> Boolean) = fresh.filter { event !in it.denied && isAnswer(it) }.map { Case(event, seat, deed = it) }

    fun plays(isPlayable: Boolean) = if (isPlayable) listOf(Case(event, seat)) else emptyList()

    return when (event) {
        Event.AIRTIGHT_ALIBI -> emptyList()
        Event.ASSASSINATION_ATTEMPT -> plays(reading?.let { it.by != seat } == true)
        Event.CORRUPT_OFFICIAL -> plays(this[seat].resources >= 2 && others.isNotEmpty())
        Event.EMBEDDED_AGENT, Event.ENTRAPMENT -> plays(others.isNotEmpty())
        Event.COUNTERMEASURES -> plays(asks.any { it is Ask.Falling })
        Event.SEASONED_DIPLOMAT -> plays(given[seat.index] >= 8)
        Event.SECRET_BUNKER -> plays(everyone.any { fates[it.index] == Fate.OUT })
        Event.STRATEGIC_DEFENSE -> plays(cancelable(seat).isNotEmpty())
        Event.UNDER_THE_RADAR -> plays(idle[seat.index] >= 3)
        Event.DARK_WHISPERS -> answers { it.action == Action.NUKE && it.by in others }
        Event.DOOMSDAY_MACHINE -> answers { it.action == Action.NUKE && it.by == seat && asks.none { ask -> ask is Ask.Falling } && targets(seat, Action.NUKE).isNotEmpty() }
        Event.FAKE_DOCUMENTS -> answers { it.action == Action.PROPAGANDIZE && it.at == seat && it.by in others }
        Event.MINEFIELD -> answers { it.action == Action.INVADE && it.at == seat && it.by in others }
        Event.PSYCHOLOGICAL_WARFARE -> answers { it.by in others }
        Event.SABOTAGE -> answers { it.action == Action.PRODUCE && it.by in others }
        Event.SMELL_OF_NAPALM -> answers { it.action == Action.INVADE && it.by == seat && isIn(it.at!!) && !(isUp(Event.WORLD_DOMINATION) && isA(it.at, Civilization.AUTOCRACY)) }
        Event.CONSPIRACY_EXPOSED -> answers { it.action == Action.PROPAGANDIZE && it.by == seat && isIn(it.at!!) }
        else -> plays(event.isClandestine)
    }
}
