package com.sqftware.gamenight.games.phase10

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class Phase10State(
    val table: TableOf<ColorCard>,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    val scores: Scores,
    /** How many phases each seat had made before this hand. */
    val made: List<Int>,
    /** Null once the hand is over. */
    val turn: Seat?,
    val handsDealt: Int = 0,
    /** Whether the seat in turn has drawn its card yet. */
    val drawn: Boolean = false,
    /** The seats that miss their next turn. */
    val skipped: Set<Seat> = emptySet(),
    /** Those that have missed one, and cannot miss another before they have had one. */
    val missed: Set<Seat> = emptySet(),
    /** The only seats that play on once they have tied for the win. */
    val tied: Set<Seat> = emptySet(),
    val notice: Notice? = null,
)

/** Phase 10: make ten phases in order, at most one a hand, with as few points as can be. */
object Phase10 : DeckGame<Phase10State, ColorCard> {
    val phasesOption = RuleOption.Pick("phase10.phases", "Phases that win the game", choices = listOf(5, 10), default = 10)

    override val name = "Phase 10"
    override val players = 2..6
    override val options = listOf(phasesOption)
    override val hasHands = true
    override val playedWith = Deck.BANDED

    private const val DEALT = 10

    internal val cards: List<ColorCard> = List(2) { CardColor.entries.flatMap { color -> (1..HIGHEST).map { ColorCard(CardSign.NUMBER, it, color) } } }.flatten() +
        List(8) { ColorCard(CardSign.WILD) } + List(4) { ColorCard(CardSign.SKIP) }

    override fun howToPlay(rules: Rules) = listOf(
        "Be the first to make all ${rules[phasesOption]} phases, in order. You can make one each hand. If you don't, you try for it again in the next.",
        rules.phases.withIndex().joinToString(" ") { (index, phase) -> "Phase ${index + 1}: $phase." },
        "A set is cards of one number. A run is cards in a row, like 3, 4, 5 and 6, in any colors. A wild is any card you like, but every set and run needs one that isn't wild. At the end of a run it goes on the high end if it can.",
        "Start your turn by drawing from the deck or taking the top discard. End it by discarding a card.",
        "Once you hold your whole phase, lay it: pick the cards for each set or run, and lay them in its place. " +
            "From then on you can also hit, which is to add cards to any phase on the table, yours or not.",
        "To discard a skip, pick it and tap another player's cards. They miss their next turn, and can't be skipped again until they've had one. Nobody can take a skip from the discards.",
        "The hand ends when someone has no cards left. The others get points for what they still hold, and points are bad: 5 for each card up to 9, 10 for a 10, 11 or 12, 15 for a skip and 25 for a wild.",
        "If two players make the last phase in the same hand, the one with fewer points wins. If they're tied, they alone play another hand, and whoever goes out wins.",
    )

    val deck = PileId("deck")
    val discard = PileId("discard")

    internal val undo = Move.Say("Undo")

    fun hand(seat: Seat) = PileId("hand", seat)

    /** Where [seat] lays a part of its phase: in the middle of the table, for everyone to add to. */
    fun place(seat: Seat, part: Int) = PileId("laid${seat.index}$part")

    override fun start(players: Int, rules: Rules, seed: Long) = deal(List(players) { emptyList() }, rules = rules, seed = seed).dealtAgain()

    /** A hand from cards as given, bottom card first, for [start] and for tests that need to know every card. Each seat has [made] so many phases. */
    internal fun deal(
        hands: List<List<ColorCard>>,
        deck: List<ColorCard> = emptyList(),
        discard: List<ColorCard> = emptyList(),
        made: List<Int> = hands.map { 0 },
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): Phase10State {
        val everyone = seats(hands.size)
        val piles = buildMap<PileId, PileOf<ColorCard>> {
            put(Phase10.deck, PileOf(deck, Faces.DOWN, "Deck"))
            put(Phase10.discard, PileOf(discard, Faces.UP, "Discard"))
            for (seat in everyone) {
                rules.phases[made[seat.index]].parts.forEachIndexed { index, part -> put(place(seat, index), PileOf(emptyList(), Faces.UP, part.label, place = PilePlace.Owned(seat))) }
                put(hand(seat), PileOf(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
            }
        }

        return Phase10State(TableOf(piles), rules, seed, everyone.associate { setOf(it) to 0 }, made, turn = everyone.first())
    }

    override fun table(state: Phase10State) = state.table

    override fun notice(state: Phase10State, seat: Seat) = outcome(state)?.lastWord()?.copy(sound = Sound.CHEER) ?: state.notice

    override fun facts(state: Phase10State, seat: Seat): List<Fact> = with(state) {
        everyone.flatMap { other -> factsOf(other, isOwn = other == seat).map { it.copy(seats = setOf(other)) } }
    }

    private fun Phase10State.factsOf(seat: Seat, isOwn: Boolean): List<Fact> {
        val points = scores.getValue(setOf(seat))

        return when {
            seat !in playing -> listOf(Fact("Sits out"), Fact("$points pts"))
            turn == null -> listOf(Fact(if (hasLaid(seat)) "Made phase" else "Still on phase", number(seat)), Fact("Points", "$points (+${pointsHeld(seat)})"))
            else -> listOfNotNull(
                Fact("Skipped").takeIf { seat in skipped },
                Fact(if (hasLaid(seat)) "Made phase" else "Phase", number(seat)),
                Fact("$points pts"),
                Fact("${phase(seat)}").takeUnless { hasLaid(seat) },
                if (isOwn && laid(seat).isEmpty()) Fact(shortfall(seat), isSecret = true) else null,
            )
        }
    }

    private fun Phase10State.shortfall(seat: Seat) = when (val cards = phase(seat).shortfall(table[hand(seat)])) {
        0 -> "Ready to lay"
        1 -> "1 card short"
        else -> "$cards cards short"
    }

    /** Where others have yet to lay cards is no business of [seat]'s. Its own places say what its phase asks for. */
    override fun view(state: Phase10State, seat: Seat): TableView = with(state) {
        val spare = everyone.flatMap { other ->
            when {
                turn == null || other !in playing -> places(other) + hand(other)
                other == seat -> emptyList()
                else -> places(other)
            }
        }

        super.view(state, seat).run { copy(piles = piles.filterNot { it.id in spare && it.pieces.isEmpty() }) }
    }

    override fun choices(state: Phase10State, seat: Seat): List<Choice<Phase10State>> = with(state) {
        when {
            turn == null -> listOf(nextHand.then { dealtAgain() })
            seat != turn -> emptyList()
            !drawn -> listOf(deck, discard).filterNot { table[it].last().isSkip && it == discard }.map { from -> Move.Flip(from, hand(seat)).then { drawing(seat, from) } }
            hasLaid(seat) -> hits(seat) + discards(seat)
            laid(seat).isEmpty() -> lays(seat) + discards(seat)
            else -> lays(seat) + undo.then { undone(seat) }
        }
    }

    override fun waitingOn(state: Phase10State, able: Set<Seat>) = state.turn?.let(::setOf) ?: able

    override fun onward(state: Phase10State): Phase10State? = with(state) {
        when {
            turn == null -> null
            turn in skipped -> copy(skipped = skipped - turn, missed = missed + turn, notice = Notice("misses a turn", turn)).turnTo(after(turn))
            table[deck].isEmpty() -> reshuffled()
            else -> null
        }
    }

    override fun outcome(state: Phase10State): Outcome? = state.standings().takeIf { state.turn == null && state.isFinished && it.first().size == 1 }?.let(::Outcome)

    /** The more phases a seat has made, the better, and then the fewer points. Those who tied for the win are ahead of the rest whatever they do then. */
    private fun Phase10State.standings(): List<Set<Seat>> {
        fun rank(seat: Seat) = listOf(if (seat in tied) 0 else 1, -madeNow(seat), scores.getValue(setOf(seat)))

        return everyone.groupBy(::rank).toSortedMap(compareBy({ it[0] }, { it[1] }, { it[2] })).values.map { it.toSet() }
    }

    private val Phase10State.isFinished get() = everyone.any { madeNow(it) == rules.phases.size }

    private val Rules.phases get() = Phase.all.take(this[phasesOption])

    private val Phase10State.everyone get() = seats(made.size)

    private val Phase10State.playing get() = everyone.filter { tied.isEmpty() || it in tied }

    private fun Phase10State.after(seat: Seat) = playing.inTurnAfter(seat).first()

    private fun Phase10State.phase(seat: Seat) = rules.phases[made[seat.index]]

    private fun Phase10State.number(seat: Seat) = "${made[seat.index] + 1}"

    private fun Phase10State.places(seat: Seat) = phase(seat).parts.indices.map { place(seat, it) }

    /** Where [seat] has laid cards. */
    private fun Phase10State.laid(seat: Seat) = places(seat).filter { table[it].isNotEmpty() }

    private fun Phase10State.hasLaid(seat: Seat) = laid(seat) == places(seat)

    private fun Phase10State.madeNow(seat: Seat) = made[seat.index] + if (hasLaid(seat)) 1 else 0

    private fun Phase10State.pointsHeld(seat: Seat): Int = table[hand(seat)].sumOf { card ->
        when {
            card.isWild -> 25
            card.isSkip -> 15
            card.number >= 10 -> 10
            else -> 5
        }
    }

    private fun Phase10State.dealtAgain(): Phase10State {
        val random = Random(seed)
        val tied = if (isFinished) standings().first() else emptySet()
        // Those who tied play the last phase again
        val made = everyone.map { madeNow(it).coerceAtMost(rules.phases.lastIndex) }
        val fresh = deal(everyone.map { emptyList() }, cards.shuffled(random), made = made, rules = rules, seed = random.nextLong()).copy(scores = scores, handsDealt = handsDealt + 1, tied = tied)
        val dealt = fresh.table.dealt(deck, fresh.playing.map(::hand), DEALT).moveTop(deck, 1, discard)

        // Another seat starts each hand
        val first = fresh.playing[handsDealt % fresh.playing.size]
        val isSkipped = dealt[discard].single().isSkip
        val notice = when {
            tied.isNotEmpty() -> Notice("A tie! Whoever goes out first wins")
            isSkipped -> Notice("The first card is a skip!")
            else -> Notice("starts", first)
        }

        return fresh.copy(table = dealt, turn = first, skipped = if (isSkipped) setOf(first) else emptySet(), notice = notice)
    }

    private fun Phase10State.reshuffled(): Phase10State {
        val random = Random(seed)
        val shuffled = table.move(discard, table[discard].indices.toList().dropLast(1), deck).shuffle(deck, random)

        return copy(table = shuffled, seed = random.nextLong(), notice = Notice("The discards are shuffled into a new deck"))
    }

    private fun Phase10State.drawing(seat: Seat, from: PileId): Phase10State {
        val card = table[from].last().takeIf { from == discard }

        return copy(table = table.moveTop(from, 1, hand(seat)), drawn = true, notice = Notice(card?.let { "takes the $it" } ?: "draws a card", seat))
    }

    /** The parts of its phase that [seat] may lay, which are only those that leave it able to lay the rest. */
    private fun Phase10State.lays(seat: Seat): List<Choice<Phase10State>> {
        val held = table[hand(seat)]
        val left = phase(seat).parts.zip(places(seat)).filter { (_, place) -> table[place].isEmpty() }
        val parts = left.map { (part, _) -> part }

        if (Phase(parts).shortfall(held) > 0) {
            return emptyList()
        }

        return left.distinctBy { (part, _) -> part }.flatMap { (part, place) ->
            val rest = Phase(parts - part)
            // Enough cards for a larger part are meant for that
            val most = parts.filter { it.kind == part.kind && it.size > part.size }.minOfOrNull { it.size - 1 } ?: held.size

            part.among(held).filter { cards -> cards.size <= most && rest.shortfall(held.filterIndexed { at, _ -> at !in cards }) == 0 }
                .map { cards -> Move.Play(hand(seat), cards, place, word = "Lay $part").then { laying(seat, part, cards, place) } }
        }
    }

    private fun Phase10State.laying(seat: Seat, part: Part, positions: List<Int>, place: PileId): Phase10State {
        val laid = copy(table = table.adding(seat, part.kind, positions, place).turned(place, Faces.UP, PileLayout.ROW), notice = Notice("lays a $part", seat))

        if (!laid.hasLaid(seat)) {
            return laid
        }

        val isLast = laid.madeNow(seat) == rules.phases.size
        val made = Notice("${if (isLast) "finishes" else "makes"} phase ${number(seat)}!", seat, Sound.CHEER)
        val played = laid.copy(notice = made).played(seat)

        return if (isLast) played.copy(notice = made) else played
    }

    private fun Phase10State.undone(seat: Seat): Phase10State {
        val back = laid(seat).fold(table) { table, place -> table.moveAll(place, hand(seat)).turned(place, Faces.UP, PileLayout.STACK) }

        return copy(table = back, notice = Notice("takes the cards back", seat))
    }

    /** Every card, or several at once, that [seat] may add to a phase. */
    private fun Phase10State.hits(seat: Seat): List<Choice<Phase10State>> {
        val held = table[hand(seat)]

        return everyone.flatMap { other -> phase(other).parts.zip(laid(other)) }.flatMap { (part, place) ->
            held.choices().filter { part.kind.fit(table[place], held, it) != null }
                .map { cards -> Move.Play(hand(seat), cards, place, word = "Hit").then { hitting(seat, part, cards, place) } }
        }
    }

    private fun Phase10State.hitting(seat: Seat, part: Part, positions: List<Int>, place: PileId): Phase10State {
        val cards = positions.joinToString(" and ") { "a ${table[hand(seat)][it]}" }

        return copy(table = table.adding(seat, part.kind, positions, place), notice = Notice("hits with $cards", seat)).played(seat)
    }

    /** With the cards at [positions] in [seat]'s hand laid in [place], at whichever ends of it they fit. */
    private fun TableOf<ColorCard>.adding(seat: Seat, kind: Kind, positions: List<Int>, place: PileId): TableOf<ColorCard> {
        val (under, over) = checkNotNull(kind.fit(this[place], this[hand(seat)], positions))

        // Once some have left the hand, those after them have moved down
        return move(hand(seat), over, place).moveUnder(hand(seat), under.reversed().map { at -> at - over.count { it < at } }, place)
    }

    private fun Phase10State.discards(seat: Seat): List<Choice<Phase10State>> {
        val held = table[hand(seat)]
        // With its last card the hand is over, whoever that skips
        val others = if (held.size == 1) emptyList() else playing - seat - skipped - missed

        return held.flatMapIndexed { at, card ->
            if (card.isSkip && others.isNotEmpty()) {
                others.map { other -> Move.Play(hand(seat), listOf(at), hand(other), word = "Skip").then { discarding(seat, at, skipping = other) } }
            } else {
                listOf(Move.Play(hand(seat), listOf(at), discard, word = "Discard").then { discarding(seat, at) })
            }
        }
    }

    private fun Phase10State.discarding(seat: Seat, position: Int, skipping: Seat? = null): Phase10State {
        val notice = if (skipping == null) Notice("discards a ${table[hand(seat)][position]}", seat) else Notice("gets skipped!", skipping, Sound.BUST)
        val discarded = copy(table = table.move(hand(seat), listOf(position), discard), skipped = skipped + setOfNotNull(skipping), notice = notice).played(seat)

        return if (discarded.turn == null) discarded else discarded.turnTo(after(seat))
    }

    private fun Phase10State.turnTo(seat: Seat) = copy(turn = seat, drawn = false, missed = if (seat in skipped) missed else missed - seat)

    /** [seat] has put cards on the table, which may have been its last. */
    private fun Phase10State.played(seat: Seat): Phase10State = if (table[hand(seat)].isNotEmpty()) this else copy(
        table = everyone.fold(table) { table, each -> table.turned(hand(each), Faces.UP, PileLayout.ROW) },
        turn = null,
        scores = scores.adding { pointsHeld(it.single()) },
        notice = Notice("goes out!", seat, Sound.CHEER),
    )
}
