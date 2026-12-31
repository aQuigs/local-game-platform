package com.sqftware.gamenight.games.phase10

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.decksOption
import com.sqftware.gamenight.cards.playedBy
import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.amountIn
import com.sqftware.gamenight.table.choices
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.isWild
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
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
    /** Everyone, until some tie for first place. Only they play the last phase again. */
    val contenders: Contenders = Contenders(made.size),
    val spare: Spare? = null,
    val notice: Notice? = null,
)

/** So many [wilds] have just gone at the high end of the run in [place], where there is room for them at its low end too. */
@Serializable
data class Spare(val place: PileId, val wilds: Int)

/** Phase 10: make ten phases in order, at most one a hand, with as few points as can be. */
object Phase10 : DeckGame<Phase10State, ColorCard> {
    val phasesOption = RuleOption.Pick("phase10.phases", "Phases that win the game", choices = listOf(5, 10), default = 10)
    val decks = decksOption("phase10.decks") { it * 6 }.copy(before = Before.As(1))

    override val name = "Phase 10"
    override val overview = "Rummy in ten steps. Finish each phase, such as two sets of three or a run of seven, before you can move on to the next."
    override val traits = Traits(Length.LONG, Difficulty.MODERATE)
    override val serializer = Phase10State.serializer()
    override val wire = 60
    override val players = 2..MOST_SEATED
    override val usualMost = 6
    override val options = listOf(phasesOption, decks, showMoves)
    override val inPlay get() = recorded
    override val hasHands = true
    override val playedWith = Deck.BANDED

    private const val DEALT = 10
    private const val HIT = "Hit"

    internal val cards: List<ColorCard> = List(2) { CardColor.entries.flatMap { color -> (1..HIGHEST).map { ColorCard(CardSign.NUMBER, it, color) } } }.flatten() +
        List(8) { ColorCard(CardSign.WILD) } + List(4) { ColorCard(CardSign.SKIP) }

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun worths(rules: Rules) = rules.phases.mapIndexed { index, phase -> Worth("Phase ${index + 1}", "$phase", PieceKind.CARD, pieces = emptyList()) }

    val deck = PileId("deck")
    val discard = PileId("discard")

    fun hand(seat: Seat) = PileId("hand", seat)

    /** Where [seat] lays a part of its phase: in the middle of the table, for everyone to add to. */
    fun place(seat: Seat, part: Int) = PileId("laid${seat.index}$part")

    internal fun pack(rules: Rules): List<ColorCard> = List(rules[decks]) { cards }.flatten()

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

    override fun notice(state: Phase10State, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: Phase10State, seat: Seat): List<Fact> = with(state) {
        everyone.flatMap { other -> factsOf(other, isOwn = other == seat).map { it.copy(seats = setOf(other)) } }
    }

    private fun Phase10State.factsOf(seat: Seat, isOwn: Boolean): List<Fact> {
        val points = scores.getValue(setOf(seat))

        return when {
            seat !in playing -> listOf(Fact("$points pts"))
            turn == null -> listOf(Fact(if (hasLaid(seat)) "Made phase" else "Still on phase", number(seat)), Fact("Points", "$points (+${pointsHeld(seat)})"))
            else -> listOfNotNull(
                Fact("Skipped").takeIf { seat in skipped },
                Fact(if (hasLaid(seat)) "Made phase" else "Phase", number(seat)),
                Fact("$points pts"),
                Fact("${phase(seat)}").takeUnless { hasLaid(seat) },
                if (isOwn && rules[showMoves] && laid(seat).isEmpty()) Fact(shortfall(seat), isSecret = true) else null,
            )
        }
    }

    private fun Phase10State.shortfall(seat: Seat) = when (val cards = phase(seat).shortfall(table[hand(seat)])) {
        0 -> "Ready to lay"
        1 -> "1 card short"
        else -> "$cards cards short"
    }

    // A skip goes to the discards, though it is played on whom it skips
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.word != "Skip"

    /** Where others have yet to lay cards is no business of [seat]'s. Its own places say what its phase asks for. */
    override fun view(state: Phase10State, seat: Seat): TableView = with(state) {
        val spare = everyone.filterNot { it == seat && seat in playing && turn != null }.flatMap { places(it) + hand(it) }

        super.view(state, seat).run { copy(piles = piles.filterNot { it.id in spare && it.pieces.isEmpty() }) }
    }

    override fun choices(state: Phase10State, seat: Seat): List<Choice<Phase10State>> = with(state) {
        when {
            turn == null -> listOf(nextHand.together { dealtAgain() })
            seat != turn -> emptyList()
            !drawn -> listOf(deck, discard).filterNot { table[it].last().isSkip && it == discard }.map { from -> Move.Flip(from, hand(seat)).then { drawing(seat, from) } }
            hasLaid(seat) -> hits(seat) + discards(seat) + lowering(seat)
            laid(seat).isEmpty() -> lays(seat) + discards(seat)
            else -> lays(seat) + lowering(seat)
        }
    }

    override fun tries(state: Phase10State, seat: Seat): List<Try> = with(state) {
        if (seat != turn || !drawn) return emptyList()

        val held = table[hand(seat)]
        val left = left(seat)
        val lays = left.distinctBy { (part, _) -> part }.map { (part, place) ->
            tryAny(hand(seat), held.size, place, most = held.size, word = "Lay $part", always = true) {
                if (isReady(seat)) "That won't do for your $part" else "You need your whole phase first"
            }
        }
        val hasLaid = hasLaid(seat)
        val rest = "Lay the rest of your phase first".takeIf { laid(seat).isNotEmpty() && !hasLaid }
        val noHit = rest ?: if (hasLaid) "That can't be added there" else "Lay your own phase first"
        // Several cards picked before its phase is laid can only be for that, which one place to go gives a button
        val hits = everyone.flatMap { laid(it) }.map { tryAny(hand(seat), held.size, it, most = if (hasLaid) held.size else 1, word = HIT, always = true) { noHit } }
        val skips = discards(seat).map { it.move }.filter { (it as Move.Play).to != discard }.map { Try(it, always = true) { rest.orEmpty() } }

        return lays + hits + skips + tryAny(hand(seat), held.size, discard, word = "Discard", always = true) { rest ?: "Tap the player to skip" }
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

    override fun outcome(state: Phase10State): Outcome? = state.ranked?.takeIf { it.places.first().size == 1 }

    override fun meritOf(score: String) = if ("phase" in score) amountIn(score) else null

    override val stats: Stats<Phase10State> = Stats(
        count("Times went out") { seat -> isHandOver && seat in after.playing && after.table[hand(seat)].isEmpty() },
        count("Phases missed") { seat -> isHandOver && seat in after.playing && !after.hasLaid(seat) },
        sum("Cards hit") { seat -> if ((move as? Move.Play)?.word == HIT) playedBy(seat, Phase10State::table).size else 0 },
        count("Turns missed") { seat -> starts { seat in it.missed } },
        drawsFrom(discard, "Discards taken"),
        mostScored("Worst hand", Phase10State::scores),
        rounds = Rounds("hand", points = Phase10State::scores) { isHandOver },
    )

    private val Change<Phase10State>.isHandOver get() = starts { it.turn == null }

    /** How everyone places once the last phase is made. Any who still tie for first are to make it again. */
    private val Phase10State.ranked: Outcome? get() {
        if (turn != null || playing.none { madeNow(it) == rules.phases.size }) return null

        return contenders.placed(Tiebreaker("fewer points") { -scores.getValue(setOf(it)) }) { madeNow(it) }
    }

    internal val Rules.phases get() = Phase.all.take(this[phasesOption])

    private val Phase10State.everyone get() = contenders.seats

    /** All but those who are only watching others break a tie. */
    private val Phase10State.playing get() = contenders.stillIn

    private fun Phase10State.after(seat: Seat) = playing.inTurnAfter(seat).first()

    private fun Phase10State.phase(seat: Seat) = rules.phases[made[seat.index]]

    private fun Phase10State.number(seat: Seat) = "${made[seat.index] + 1}"

    private fun Phase10State.places(seat: Seat) = phase(seat).parts.indices.map { place(seat, it) }

    /** Where [seat] has laid cards. */
    private fun Phase10State.laid(seat: Seat) = places(seat).filter { table[it].isNotEmpty() }

    private fun Phase10State.hasLaid(seat: Seat) = laid(seat) == places(seat)

    private fun Phase10State.madeNow(seat: Seat) = made[seat.index] + if (hasLaid(seat)) 1 else 0

    private fun Phase10State.pointsHeld(seat: Seat): Int = table[hand(seat)].sumOf { it.points }

    internal val ColorCard.points get() = when {
        isWild -> 25
        isSkip -> 15
        number >= 10 -> 10
        else -> 5
    }

    private fun Phase10State.dealtAgain(): Phase10State {
        val random = Random(seed)
        // Those who tie on the last phase are to make it again
        val next = everyone.map { minOf(madeNow(it), rules.phases.lastIndex) }
        val fresh = deal(everyone.map { emptyList() }, pack(rules).shuffled(random), made = next, rules = rules, seed = random.nextLong()).copy(contenders = ranked?.let { Contenders(made.size, out = it.places.drop(1).reversed()) } ?: contenders)
        val dealtIn = fresh.playing.toList()
        val dealt = fresh.table.dealt(deck, dealtIn.map(::hand), DEALT).moveTop(deck, 1, discard)

        // Another seat starts each hand
        val first = dealtIn[handsDealt % dealtIn.size]
        val isSkipped = dealt[discard].single().isSkip

        return fresh.copy(
            table = dealt,
            scores = scores,
            handsDealt = handsDealt + 1,
            turn = first,
            skipped = if (isSkipped) setOf(first) else emptySet(),
            notice = when {
                isSkipped -> Notice("The first card is a skip!")
                dealtIn.size < made.size -> Notice("It's a tie! ${dealtIn.joinToString(" and ") { it.named }} play the last phase again")
                else -> Notice("starts", first)
            },
        )
    }

    private fun Phase10State.reshuffled(): Phase10State {
        val (shuffled, next) = table.move(discard, table[discard].indices.toList().dropLast(1), deck).shuffled(deck, seed)

        return copy(table = shuffled, seed = next, notice = Notice("The discards are shuffled into a new deck"))
    }

    private fun Phase10State.drawing(seat: Seat, from: PileId): Phase10State {
        val card = table[from].last().takeIf { from == discard }

        return copy(table = table.moveTop(from, 1, hand(seat)), drawn = true, notice = Notice(card?.let { "takes the $it" } ?: "draws a card", seat))
    }

    /** The parts of its phase that [seat] has yet to lay, with the place for each. */
    private fun Phase10State.left(seat: Seat) = phase(seat).parts.zip(places(seat)).filter { (_, place) -> table[place].isEmpty() }

    private fun Phase10State.hasNumber(seat: Seat) = laid(seat).any { place -> table[place].any { !it.isWild } }

    /** Whether [seat] holds all that it has yet to lay. */
    private fun Phase10State.isReady(seat: Seat) = Phase(left(seat).map { (part, _) -> part }).shortfall(table[hand(seat)], hasNumber(seat)) == 0

    /** The parts of its phase that [seat] may lay, which are only those that leave it able to lay the rest. */
    private fun Phase10State.lays(seat: Seat): List<Choice<Phase10State>> {
        val held = table[hand(seat)]
        val left = left(seat)
        val parts = left.map { (part, _) -> part }
        val hasNumber = hasNumber(seat)

        if (!isReady(seat)) {
            return emptyList()
        }

        return left.distinctBy { (part, _) -> part }.flatMap { (part, place) ->
            val rest = Phase(parts - part)

            part.among(held).filter { cards -> rest.shortfall(held.filterIndexed { at, _ -> at !in cards }, hasNumber || cards.any { !held[it].isWild }) == 0 }
                .map { cards -> Move.Play(hand(seat), cards, place, word = "Lay $part").then { laying(seat, part, cards, place) } }
        }
    }

    private fun Phase10State.laying(seat: Seat, part: Part, positions: List<Int>, place: PileId): Phase10State {
        val laid = adding(seat, part.kind, positions, place).run { copy(table = table.turned(place, Faces.UP, PileLayout.ROW), notice = Notice("lays a $part", seat)) }

        return if (laid.hasLaid(seat)) laid.copy(notice = Notice("makes phase ${number(seat)}!", seat, Sound.CHEER)).played(seat) else laid
    }

    /** Every card, or several at once, that [seat] may add to a phase. */
    private fun Phase10State.hits(seat: Seat): List<Choice<Phase10State>> {
        val held = table[hand(seat)]

        return everyone.flatMap { other -> phase(other).parts.zip(laid(other)) }.flatMap { (part, place) ->
            held.choices().filter { part.kind.fit(table[place], held, it) != null }
                .map { cards -> Move.Play(hand(seat), cards, place, word = HIT).then { hitting(seat, part, cards, place) } }
        }
    }

    private fun Phase10State.hitting(seat: Seat, part: Part, positions: List<Int>, place: PileId): Phase10State {
        val cards = positions.joinToString(" and ") { "a ${table[hand(seat)][it]}" }

        return adding(seat, part.kind, positions, place).copy(notice = Notice("hits with $cards", seat)).played(seat)
    }

    /** A wild just laid at the high end of a run, put at its low end instead. */
    private fun Phase10State.lowering(seat: Seat): List<Choice<Phase10State>> = listOfNotNull(spare).map { (place, wilds) ->
        Move.Say("Wild to the low end").then {
            copy(table = table.tucked(place), spare = Spare(place, wilds - 1).takeIf { wilds > 1 }, notice = Notice("puts the wild at the low end", seat))
        }
    }

    /** With the cards at [positions] in [seat]'s hand laid in [place], at whichever ends of it they fit. */
    private fun Phase10State.adding(seat: Seat, kind: Kind, positions: List<Int>, place: PileId): Phase10State {
        val (under, over, spare) = checkNotNull(kind.fit(table[place], table[hand(seat)], positions))
        // Once some have left the hand, those after them have moved down
        val added = table.move(hand(seat), over, place).moveUnder(hand(seat), under.reversed().map { at -> at - over.count { it < at } }, place)

        return copy(table = added, spare = if (spare > 0) Spare(place, spare) else null)
    }

    private fun Phase10State.discards(seat: Seat): List<Choice<Phase10State>> {
        val held = table[hand(seat)]
        val others = playing - seat - skipped - missed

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

    private fun Phase10State.turnTo(seat: Seat) = copy(turn = seat, drawn = false, spare = null, missed = if (seat in skipped) missed else missed - seat)

    /** [seat] has put cards on the table, which may have been its last. */
    private fun Phase10State.played(seat: Seat): Phase10State = if (table[hand(seat)].isNotEmpty()) this else copy(
        table = everyone.fold(table) { table, each -> table.turned(hand(each), Faces.UP, PileLayout.ROW) },
        turn = null,
        scores = scores.adding { pointsHeld(it.single()) },
        notice = Notice("goes out!", seat, Sound.CHEER),
    )
}
