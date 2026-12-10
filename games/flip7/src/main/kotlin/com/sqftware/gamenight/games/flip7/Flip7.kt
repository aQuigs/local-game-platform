package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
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
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** How a seat is doing in a round. */
enum class Standing(val word: String) {
    IN(""),
    STAYED("Stayed"),
    FROZEN("Frozen"),
    BUST("Bust"),
}

/** What [seat] does before anyone has another turn, with any [cards] put aside for it. */
sealed interface Task {
    val seat: Seat
    val cards: List<ColorCard>
}

/** To flip so many more, which for a first card is done for it. The [cards] flipped that act do so after the last, but for a spare Second Chance. */
data class Flips(override val seat: Seat, val left: Int = 1, val isDealt: Boolean = false, override val cards: List<ColorCard> = emptyList()) : Task

/** To say whom [card] acts on. */
data class Act(override val seat: Seat, val card: ColorCard) : Task {
    override val cards get() = listOf(card)
}

data class Flip7State(
    val table: TableOf<ColorCard>,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    val dealer: Seat,
    /** Who had the last turn, or before the first one the dealer. */
    val last: Seat,
    val standings: Map<Seat, Standing>,
    /** The next one first. */
    val tasks: List<Task>,
    /** What each seat scored, once the round is over. */
    val won: Map<Seat, Int>?,
    /** Whether there is a moment to see this before anyone can go on. */
    val isResting: Boolean,
    val notice: Notice?,
    val scores: Scores,
)

/** Flip 7: flip one card after another for points, and stop before a number comes up again, or flip seven different ones. */
object Flip7 : DeckGame<Flip7State, ColorCard> {
    val targetOption = RuleOption.Pick("flip7.target", "Points that win the game", choices = listOf(100, 200), default = 200)

    override val name = "Flip 7"
    override val players = 3..8
    override val playedWith = Deck.DECO
    override val options = listOf(targetOption)
    override val hasHands = false

    /** A phone between eight players would have no room for what each can do. */
    override val isPassedAround = true

    private const val SEVEN = 7
    private const val BONUS = 15

    override fun howToPlay(rules: Rules) = listOf(
        "Be the first to ${rules[targetOption]} points. Every round, flip cards to collect numbers, which score what they say. But get a number you already have and you bust: nothing for the round.",
        "On your turn, hit to flip a card or stay to keep what you have. There's one 1 in the deck, two 2s, and so on up to twelve 12s, so the bigger a number is, the likelier it comes up again. There's one 0.",
        "Get seven different numbers and the round ends at once, with $BONUS extra points for you. Otherwise it ends when nobody is still in.",
        "+2 to +10 add to your score, and ×2 doubles your numbers first. Neither counts toward seven.",
        "Freeze: give it to anyone still in, even yourself. They keep their points and are out of the round.",
        "Flip Three: give it to anyone still in, even yourself. They have to flip three cards. Any Freeze or Flip Three among those waits until all three are flipped.",
        "Second Chance: keep it. If you'd bust, lose it and the card that came up again instead. If you get another, give it to someone without one.",
    )

    val deck = PileId("deck")
    val discard = PileId("discard")

    /** Where a card that acts lies until it does. */
    val acting = PileId("turnedUp")

    /** The numbers of a seat, and the rest of its cards, which lie above them. */
    fun line(seat: Seat) = PileId("laid", seat)
    fun above(seat: Seat) = PileId("side", seat)

    /** The cards of a seat that has bust. */
    fun lost(seat: Seat) = PileId("lost", seat)

    val hit = Move.Say("Hit", listOf(deck))
    val stay = Move.Say("Stay")
    val nextRound = Move.Say("Next round")

    fun flip(left: Int) = Move.Say("Flip ($left to go)", listOf(deck))

    fun number(number: Int) = ColorCard(CardSign.NUMBER, number)

    val pack: List<ColorCard> = buildList {
        add(number(0))
        (1..12).forEach { number -> repeat(number) { add(number(number)) } }
        (2..10 step 2).mapTo(this) { ColorCard(CardSign.PLUS, it) }
        add(ColorCard(CardSign.TIMES, 2))
        repeat(3) { addAll(listOf(ColorCard(CardSign.FREEZE), ColorCard(CardSign.FLIP, 3), ColorCard(CardSign.HEART))) }
    }

    override fun start(players: Int, rules: Rules, seed: Long): Flip7State = inPlay(List(players) { emptyList() }, pack, rules, seed).shuffled().dealt(by = Seat(players - 1))

    /** A round in which the first seat is in turn, from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun inPlay(lines: List<List<ColorCard>>, deck: List<ColorCard>, rules: Rules = Rules.DEFAULT, seed: Long = 0): Flip7State {
        val everyone = seats(lines.size)
        val piles = buildMap<PileId, PileOf<ColorCard>> {
            for (seat in everyone) {
                val (numbers, others) = lines[seat.index].partition { it.isNumber }

                put(above(seat), PileOf(others, Faces.UP, "Other cards", PileLayout.ROW))
                put(line(seat), PileOf(numbers, Faces.UP, "Numbers", PileLayout.ROW))
                put(lost(seat), PileOf(emptyList(), Faces.DOWN, label = ""))
            }
            put(Flip7.deck, PileOf(deck, Faces.DOWN, "Deck"))
            put(acting, PileOf(emptyList(), Faces.UP, label = "", PileLayout.ROW))
            put(discard, PileOf(emptyList(), Faces.UP, "Used"))
        }

        return Flip7State(
            TableOf(piles),
            rules,
            seed,
            dealer = everyone.last(),
            last = everyone.last(),
            standings = everyone.associateWith { Standing.IN },
            tasks = emptyList(),
            won = null,
            isResting = false,
            notice = null,
            scores = everyone.associate { setOf(it) to 0 },
        )
    }

    override fun table(state: Flip7State) = state.table

    override fun notice(state: Flip7State, seat: Seat) = outcome(state)?.lastWord()?.copy(sound = Sound.CHEER) ?: state.question(seat) ?: state.notice

    override fun facts(state: Flip7State, seat: Seat): List<Fact> = listOf(Fact("First to", "${state.rules[targetOption]}")) + state.scores.flatMap { (side, score) ->
        val word = state.won?.let { "+${it.getValue(side.single())}" } ?: state.standings.getValue(side.single()).word

        listOfNotNull(Fact("Score", "$score", side), Fact(word, seats = side).takeIf { word.isNotEmpty() })
    }

    /** A seat has either its cards in front of it or those it lost. Only its numbers have a place even without any. */
    override fun view(state: Flip7State, seat: Seat): TableView {
        val absent = state.everyone.flatMap { listOfNotNull(if (state.table[lost(it)].isEmpty()) lost(it) else line(it), above(it).takeIf { pile -> state.table[pile].isEmpty() }) }
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id !in absent }.map { it.copy(tally = state.tally(it.id)) })
    }

    override fun choices(state: Flip7State, seat: Seat): List<Choice<Flip7State>> = when (val task = state.tasks.firstOrNull()) {
        null -> state.turnChoices(seat)
        is Flips -> listOf(flip(task.left).then { state.flipping(task).copy(isResting = task.left == 1) }).filter { seat == task.seat }
        is Act -> if (seat == task.seat) state.acts(task) else emptyList()
    }

    /** A card is seen where it lands before anything comes of it. */
    override fun onward(state: Flip7State): Flip7State? {
        val task = state.tasks.firstOrNull()
        val clashing = state.clashing
        val seven = state.everyone.firstOrNull { state.hasSeven(it) }

        return when {
            state.won != null -> state.rested()
            clashing != null && clashing in state.bust -> state.copy(table = state.table.moveAll(line(clashing), lost(clashing)).moveAll(above(clashing), lost(clashing)))
            clashing != null -> state.clashed(clashing)
            seven != null -> state.scored(Notice("flips seven for $BONUS extra!", seven, Sound.CHEER))
            task is Act -> state.byItself(task)
            state.table[deck].isEmpty() -> state.restocked()
            task is Flips && task.isDealt -> state.flipping(task)
            task == null && state.stillIn.isEmpty() -> state.scored(state.bestOfRound())
            // A tap meant for the last of several flips must not be taken for a hit
            else -> state.rested()
        }
    }

    /** Whoever's card it is while something comes of it, so that they are not called to a turn twice. */
    override fun waitingOn(state: Flip7State, able: Set<Seat>) =
        able.ifEmpty { setOfNotNull(state.clashing ?: state.tasks.firstOrNull()?.takeUnless { it is Flips && it.isDealt }?.seat) }

    /** A tie for the most plays on. */
    override fun outcome(state: Flip7State): Outcome? {
        val most = state.scores.values.max()

        return if (state.won != null && most >= state.rules[targetOption] && state.scores.values.count { it == most } == 1) state.scores.outcome() else null
    }

    private val Flip7State.everyone get() = standings.keys

    private val Flip7State.stillIn get() = standings.filterValues { it == Standing.IN }.keys

    private val Flip7State.bust get() = standings.filterValues { it == Standing.BUST }.keys

    private val ColorCard.isNumber get() = sign == CardSign.NUMBER

    private fun Flip7State.has(seat: Seat, sign: CardSign) = table[above(seat)].any { it.sign == sign }

    private fun Flip7State.hasSeven(seat: Seat) = table[line(seat)].size >= SEVEN && clash(seat) == null

    private fun Flip7State.hasCards(seat: Seat) = (table[line(seat)] + table[above(seat)]).isNotEmpty()

    /** By the time they count, a bust seat has no cards left. */
    private fun Flip7State.points(seat: Seat): Int =
        table[line(seat)].sumOf { it.number } * (if (has(seat, CardSign.TIMES)) 2 else 1) +
            table[above(seat)].sumOf { if (it.sign == CardSign.PLUS) it.number else 0 } +
            if (hasSeven(seat)) BONUS else 0

    private fun Flip7State.tally(pile: PileId) = everyone.firstOrNull { pile == line(it) && hasCards(it) }?.let { if (it in bust) "Bust" else "${points(it)}" }.orEmpty()

    /** The position of a number that [seat] already had. */
    private fun Flip7State.clash(seat: Seat): Int? {
        val cards = table[line(seat)]

        return cards.indices.firstOrNull { at -> cards[at] in cards.take(at) }
    }

    private val Flip7State.clashing get() = everyone.firstOrNull { clash(it) != null }

    private fun Flip7State.turnChoices(seat: Seat): List<Choice<Flip7State>> = when {
        won != null -> listOf(nextRound.then { cleared().dealt(by = everyone.inTurnAfter(dealer).first()) })
        seat != stillIn.inTurnAfter(last).first() -> emptyList()
        else -> listOfNotNull(
            stay.then { out(seat, Standing.STAYED, "stays on ${points(seat)}").copy(last = seat) }.takeIf { hasCards(seat) },
            hit.then { copy(last = seat).flipping(Flips(seat)) },
        )
    }

    private fun Flip7State.takers(act: Act): List<Seat> =
        stillIn.inTurnAfter(act.seat).filterNot { act.card.sign == CardSign.HEART && has(it, CardSign.HEART) }

    private fun Flip7State.acts(act: Act): List<Choice<Flip7State>> = takers(act).map { to -> Move.Play(acting, listOf(table[acting].indexOf(act.card)), line(to)).then { given(act, to) } }

    /** What comes of [act] if that is not up to its seat. */
    private fun Flip7State.byItself(act: Act): Flip7State? = when {
        acts(act).isEmpty() -> done(act, discard, "has no use for the ${act.card.title}", act.seat)
        else -> takers(act).singleOrNull()?.let { given(act, it) }
    }

    private fun Flip7State.rested() = if (isResting) copy(isResting = false) else null

    private fun Flip7State.question(seat: Seat) =
        (tasks.firstOrNull() as? Act)?.takeIf { it.seat == seat && onward(this) == null }?.let { Notice("Who gets the ${it.card.title}?") }

    private fun Flip7State.dealt(by: Seat) =
        copy(dealer = by, last = by, tasks = everyone.inTurnAfter(by).map { Flips(it, isDealt = true) }, notice = Notice("deals", by))

    private fun Flip7State.cleared() = copy(
        table = (table.ids - deck - discard).fold(table) { left, id -> left.moveAll(id, discard) },
        standings = standings.mapValues { Standing.IN },
        won = null,
    )

    private fun Flip7State.shuffled(): Flip7State {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    private fun Flip7State.restocked() = copy(table = table.moveAll(discard, deck), notice = Notice("The used cards are shuffled")).shuffled()

    private fun Flip7State.flipping(flips: Flips): Flip7State {
        val seat = flips.seat
        val card = table[deck].last()
        val left = flips.left - 1
        val acts = card.sign == CardSign.FREEZE || card.sign == CardSign.FLIP || card.sign == CardSign.HEART && has(seat, CardSign.HEART)
        val (atOnce, later) = listOf(card).filter { acts }.partition { it.sign == CardSign.HEART }
        val cards = flips.cards + later
        val next = atOnce.map { Act(seat, it) } + if (left > 0) listOf(flips.copy(left = left, cards = cards)) else cards.map { Act(seat, it) }
        val to = if (acts) acting else if (card.isNumber) line(seat) else above(seat)
        val flipped = copy(table = table.moveTop(deck, 1, to), tasks = next + tasks.drop(1))

        val more = when {
            left > 0 -> ", $left to go"
            card.isNumber && flipped.table[to].size == SEVEN - 1 && flipped.clash(seat) == null -> ": one more for seven!"
            else -> ""
        }

        return flipped.copy(notice = Notice("${if (flips.isDealt) "is dealt" else "flips"} ${card.said}$more", seat))
    }

    private fun Flip7State.given(act: Act, to: Seat): Flip7State {
        val next = done(act, above(to), "gets ${act.card.said}", to)

        return when (act.card.sign) {
            CardSign.FREEZE -> next.out(to, Standing.FROZEN, "is frozen on ${points(to)}")
            CardSign.FLIP -> next.copy(tasks = listOf(Flips(to, act.card.number)) + next.tasks)
            else -> next
        }
    }

    private fun Flip7State.done(act: Act, to: PileId, said: String, of: Seat) = copy(table = table.settled(act.card, to), tasks = tasks.drop(1), notice = Notice(said, of))

    /** Takes [card] from those waiting to act. */
    private fun TableOf<ColorCard>.settled(card: ColorCard, to: PileId) = move(acting, listOf(this[acting].indexOf(card)), to)

    private fun Flip7State.clashed(seat: Seat): Flip7State {
        val at = checkNotNull(clash(seat))
        val chance = table[above(seat)].indexOfFirst { it.sign == CardSign.HEART }

        return when {
            chance >= 0 -> copy(table = table.move(line(seat), listOf(at), discard).move(above(seat), listOf(chance), discard), notice = Notice("is saved by a Second Chance", seat))
            else -> out(seat, Standing.BUST, "busts on another ${table[line(seat)][at].number}", Sound.BUST)
        }
    }

    /** [seat] has no more turns this round, nor cards to flip. One that is bust loses its say in who gets what, too. */
    private fun Flip7State.out(seat: Seat, standing: Standing, did: String, sound: Sound? = null): Flip7State {
        val (dropped, left) = tasks.partition { it.seat == seat && (it is Flips || standing == Standing.BUST) }
        val swept = dropped.flatMap { it.cards }.fold(table) { left, card -> left.settled(card, discard) }

        return copy(table = swept, standings = standings + (seat to standing), tasks = left, notice = Notice(did, seat, sound))
    }

    private fun Flip7State.scored(said: Notice): Flip7State {
        val won = everyone.associateWith { points(it) }

        return copy(won = won, scores = scores.adding { won.getValue(it.single()) }, tasks = emptyList(), isResting = true, notice = said)
    }

    private fun Flip7State.bestOfRound(): Notice {
        val most = everyone.maxOf { points(it) }
        val best = everyone.filter { points(it) == most }

        return when {
            most == 0 -> Notice("Nobody scores")
            best.size == 1 -> Notice("scores the most, $most", best.single())
            else -> Notice("$most is the most anyone scores")
        }
    }

    private val ColorCard.title get() = when (sign) {
        CardSign.NUMBER -> "$number"
        CardSign.FLIP -> "Flip Three"
        else -> toString().split(" ").joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
    }

    private val ColorCard.said get() = if (isNumber && (number == 8 || number == 11)) "an $title" else "a $title"
}
