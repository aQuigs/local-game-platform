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
import com.sqftware.gamenight.table.PiecePlace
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
    val cards: List<ColorCard> get() = emptyList()
}

/** To flip so many more, which for a first card is done for it, and then to stay if it [isLast]. The [cards] flipped that act do so after the last, but for a spare Second Chance. */
data class Flips(override val seat: Seat, val left: Int = 1, val isDealt: Boolean = false, val isLast: Boolean = false, override val cards: List<ColorCard> = emptyList()) : Task

/** To say whom [card] acts on. */
data class Act(override val seat: Seat, val card: ColorCard) : Task {
    override val cards get() = listOf(card)
}

/** To lose all else to the unlucky card that has come to it. */
data class Unlucky(override val seat: Seat, override val cards: List<ColorCard>) : Task

/** To say where the points for seven go, where they may be taken from someone else. */
data class Reward(override val seat: Seat) : Task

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
    val vengeance = RuleOption.Switch("flip7.vengeance", "With a Vengeance", default = false)
    val brutal = RuleOption.Switch("flip7.brutal", "Brutal Mode, with a Vengeance", default = false)

    override val name = "Flip 7"
    override val players = 3..8
    override val playedWith = Deck.DECO
    override val options = listOf(targetOption, vengeance, brutal)
    override val hasHands = false

    /** A phone between eight players would have no room for what each can do. */
    override val isPassedAround = true

    private const val SEVEN = 7
    private const val BONUS = 15

    private val Rules.isBrutal get() = this[vengeance] && this[brutal]

    override fun howToPlay(rules: Rules) = listOf(
        "Be the first to ${rules[targetOption]} points. Every round, flip cards to collect numbers, which score what they say. But get a number you already have and you bust: nothing for the round.",
        "On your turn, hit to flip a card or stay to keep what you have. There's one 1 in the deck, two 2s, and so on up to ${if (rules[vengeance]) "thirteen 13s" else "twelve 12s"}, so the bigger a number is, the likelier it comes up again. There's one 0.",
        "Get seven different numbers and the round ends at once, with $BONUS extra points for you. Otherwise it ends when nobody is still in.",
    ) + if (rules[vengeance]) vengeful(rules) else listOf(
        "+2 to +10 add to your score, and ×2 doubles your numbers first. Neither counts toward seven.",
        "Freeze: give it to anyone still in, even yourself. They keep their points and are out of the round.",
        "Flip Three: give it to anyone still in, even yourself. They have to flip three cards. Any Freeze or Flip Three among those waits until all three are flipped.",
        "Second Chance: keep it. If you'd bust, lose it and the card that came up again instead. If you get another, give it to someone without one.",
    )

    private fun vengeful(rules: Rules) = listOfNotNull(
        "No cards are safe: others can get at yours until you bust, even after you stay.",
        "The 0: you score nothing unless you get seven, and can't stay. The Unlucky 7: you lose all your other cards. The Lucky 13: you can have another 13.",
        "−2 to −10 and ÷2: give it to ${if (rules.isBrutal) "anyone" else "anyone who hasn't bust"}. It comes off their score, which is halved first. ${if (rules.isBrutal) "A round can cost you points." else "A round never costs you points."}",
        "Just One More: give it to anyone who hasn't bust. They have to flip a card and then stay.",
        "Flip Four: give it to anyone who hasn't bust. They have to flip four cards. Whatever among those isn't a number waits until all four are flipped.",
        "Swap: switch any two players' cards. Steal: take anyone's card. Discard: get rid of anyone's card.",
        "Brutal Mode: with seven, take $BONUS from someone else instead, if you like.".takeIf { rules.isBrutal },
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
    val reward = Move.Say("Score $BONUS extra")

    fun flip(left: Int) = Move.Say("Flip ($left to go)", listOf(deck))

    fun number(number: Int) = ColorCard(CardSign.NUMBER, number)

    fun pack(rules: Rules): List<ColorCard> = if (rules[vengeance]) vengefulPack else plainPack

    private val plainPack = packed(12, CardSign.PLUS, ColorCard(CardSign.TIMES, 2), List(3) { listOf(ColorCard(CardSign.FREEZE), ColorCard(CardSign.FLIP, 3), ColorCard(CardSign.HEART)) })

    private val vengefulPack =
        packed(13, CardSign.MINUS, ColorCard(CardSign.DIVIDE, 2), List(2) { listOf(CardSign.ONE_MORE, CardSign.SWAP, CardSign.STEAL, CardSign.DISCARD).map { ColorCard(it) } + ColorCard(CardSign.FLIP, 4) }) -
            number(7) - number(13) + number(7).copy(sign = CardSign.UNLUCKY) + number(13).copy(sign = CardSign.LUCKY)

    private fun packed(highest: Int, modifier: CardSign, factor: ColorCard, actions: List<List<ColorCard>>): List<ColorCard> =
        listOf(number(0)) + (1..highest).flatMap { number -> List(number) { number(number) } } + (2..10 step 2).map { ColorCard(modifier, it) } + factor + actions.flatten()

    override fun start(players: Int, rules: Rules, seed: Long): Flip7State = inPlay(List(players) { emptyList() }, pack(rules), rules, seed).shuffled().dealt(by = Seat(players - 1))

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
        val word = state.won?.getValue(side.single())?.let { if (it < 0) it.shown else "+$it" } ?: state.standings.getValue(side.single()).word

        listOfNotNull(Fact("Score", score.shown, side), Fact(word, seats = side).takeIf { word.isNotEmpty() })
    }

    /** A seat has either its cards in front of it or those it lost. Only its numbers have a place even without any. */
    override fun view(state: Flip7State, seat: Seat): TableView {
        val absent = state.everyone.flatMap { listOfNotNull(if (state.table[lost(it)].isEmpty()) lost(it) else line(it), above(it).takeIf { pile -> state.table[pile].isEmpty() }) }
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id !in absent }.map { it.copy(tally = state.tally(it.id)) })
    }

    override fun choices(state: Flip7State, seat: Seat): List<Choice<Flip7State>> {
        val task = state.tasks.firstOrNull() ?: return state.turnChoices(seat)

        return if (seat != task.seat) emptyList() else when (task) {
            is Flips -> listOf(flip(task.left).then { state.flipping(task).copy(isResting = task.left == 1) })
            is Act -> state.acts(task)
            is Reward -> state.rewards(seat)
            is Unlucky -> emptyList()
        }
    }

    /** A card is seen where it lands before anything comes of it. */
    override fun onward(state: Flip7State): Flip7State? {
        val task = state.tasks.firstOrNull()
        val clashing = state.clashing
        val seven = state.everyone.firstOrNull { state.hasSeven(it) }

        return when {
            state.won != null -> state.rested()
            clashing != null && clashing in state.bust -> state.copy(table = state.table.moveAll(line(clashing), lost(clashing)).moveAll(above(clashing), lost(clashing)))
            task is Unlucky -> state.struck(task)
            clashing != null -> state.clashed(clashing)
            task is Reward -> null
            seven != null && state.rules.isBrutal -> state.copy(tasks = listOf(Reward(seven)), notice = Notice("flips seven!", seven, Sound.CHEER))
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

    private val ColorCard.isNumber get() = sign == CardSign.NUMBER || sign == CardSign.LUCKY || sign == CardSign.UNLUCKY

    private val ColorCard.isPenalty get() = sign == CardSign.MINUS || sign == CardSign.DIVIDE

    private fun Flip7State.has(seat: Seat, sign: CardSign) = table[above(seat)].any { it.sign == sign }

    private fun Flip7State.hasSeven(seat: Seat) = table[line(seat)].size >= SEVEN && clash(seat) == null

    private fun Flip7State.hasCards(seat: Seat) = (table[line(seat)] + table[above(seat)]).isNotEmpty()

    /** By the time they count, a bust seat has no numbers left. */
    private fun Flip7State.points(seat: Seat): Int {
        val numbers = if (isZeroed(seat) && !hasSeven(seat)) 0 else table[line(seat)].sumOf { it.number }
        val factored = numbers * (if (has(seat, CardSign.TIMES)) 2 else 1) / if (has(seat, CardSign.DIVIDE)) 2 else 1
        val points = factored + table[above(seat)].sumOf { if (it.sign == CardSign.PLUS) it.number else if (it.sign == CardSign.MINUS) -it.number else 0 }

        return (if (rules.isBrutal) points else maxOf(points, 0)) + if (hasSeven(seat)) BONUS else 0
    }

    private fun Flip7State.isZeroed(seat: Seat) = rules[vengeance] && number(0) in table[line(seat)]

    /** What stands for all of a seat's cards. */
    private fun Flip7State.front(seat: Seat) = if (table[lost(seat)].isEmpty()) line(seat) else lost(seat)

    private fun Flip7State.tally(pile: PileId) = everyone.firstOrNull { pile == front(it) && hasCards(it) }?.let { if (it in bust && pile == line(it)) "Bust" else points(it).shown }.orEmpty()

    /** The position of a number that [seat] already had, or with the lucky one had twice. */
    private fun Flip7State.clash(seat: Seat): Int? {
        val cards = table[line(seat)]
        val lucky = cards.firstOrNull { it.sign == CardSign.LUCKY }?.number

        return cards.indices.firstOrNull { at -> cards.take(at).count { it.number == cards[at].number } > if (cards[at].number == lucky) 1 else 0 }
    }

    /** The cards of [seat] that others can get at. */
    private fun Flip7State.loot(seat: Seat): List<PiecePlace> = if (seat in bust) emptyList() else listOf(above(seat), line(seat)).flatMap { pile ->
        table[pile].indices.filter { table[pile][it].run { isNumber || isPenalty } }.map { PiecePlace(pile, it) }
    }

    private operator fun TableOf<ColorCard>.get(place: PiecePlace) = this[place.pile][place.position]

    private fun TableOf<ColorCard>.move(place: PiecePlace, to: PileId) = move(place.pile, listOf(place.position), to)

    private fun ColorCard.pileOf(seat: Seat) = if (isNumber) line(seat) else above(seat)

    private val Flip7State.clashing get() = everyone.firstOrNull { clash(it) != null }

    private fun Flip7State.turnChoices(seat: Seat): List<Choice<Flip7State>> = when {
        won != null -> listOf(nextRound.then { cleared().dealt(by = everyone.inTurnAfter(dealer).first()) })
        seat != stillIn.inTurnAfter(last).first() -> emptyList()
        else -> listOfNotNull(
            stay.then { out(seat, Standing.STAYED, "stays on ${points(seat)}").copy(last = seat) }.takeIf { hasCards(seat) && !isZeroed(seat) },
            hit.then { copy(last = seat).flipping(Flips(seat)) },
        )
    }

    private fun Flip7State.takers(act: Act): List<Seat> = when {
        act.card.isPenalty && rules.isBrutal -> everyone
        rules[vengeance] -> everyone - bust
        else -> stillIn.filterNot { act.card.sign == CardSign.HEART && has(it, CardSign.HEART) }
    }.inTurnAfter(act.seat)

    private fun Flip7State.acts(act: Act): List<Choice<Flip7State>> = when (act.card.sign) {
        CardSign.SWAP -> everyone.flatMap { one -> everyone.filter { it.index > one.index }.flatMap { swaps(act, one, it) } }
        CardSign.STEAL -> (everyone - act.seat).flatMap { loot(it) }.map { place ->
            val card = table[place]

            Move.Play(place.pile, listOf(place.position), line(act.seat), word = "Steal").then { copy(table = table.move(place, card.pileOf(act.seat))).used(act, "steals the ${card.title}").struckBy(card, act.seat) }
        }
        CardSign.DISCARD -> everyone.flatMap { loot(it) }.map { place ->
            Move.Play(place.pile, listOf(place.position), discard, word = "Discard").then { copy(table = table.move(place, discard)).used(act, "discards the ${table[place].title}") }
        }
        else -> takers(act).map { to -> Move.Play(acting, listOf(table[acting].indexOf(act.card)), front(to)).then { given(act, to) } }
    }

    private fun Flip7State.swaps(act: Act, one: Seat, other: Seat) = loot(one).flatMap { from ->
        loot(other).map { with ->
            val (card, its) = table[from] to table[with]

            Move.Swap(from.pile, from.position, with.pile, with.position).then {
                copy(table = table.move(from, card.pileOf(other)).move(with, its.pileOf(one))).used(act, "swaps the ${card.title} and the ${its.title}").struckBy(card, other).struckBy(its, one)
            }
        }
    }

    private fun Flip7State.used(act: Act, did: String) = done(act, discard, did, act.seat)

    private fun Flip7State.rewards(seat: Seat) =
        listOf(reward.then { scored(Notice("takes $BONUS extra for seven", seat)) }) +
            (everyone - seat).map { from -> Move.Take(front(from), line(seat)).then { scored(Notice("loses $BONUS", from), from) } }

    /** What comes of [act] if that is not up to its seat. */
    private fun Flip7State.byItself(act: Act): Flip7State? = when {
        acts(act).isEmpty() -> done(act, discard, "has no use for the ${act.card.title}", act.seat)
        act.card.sign in meddling -> null
        else -> takers(act).singleOrNull()?.let { given(act, it) }
    }

    /** Those that act on cards, not on a seat. */
    private val meddling = setOf(CardSign.SWAP, CardSign.STEAL, CardSign.DISCARD)

    private fun Flip7State.rested() = if (isResting) copy(isResting = false) else null

    private fun Flip7State.question(seat: Seat): Notice? {
        val task = tasks.firstOrNull()?.takeIf { it.seat == seat && onward(this) == null }

        return when {
            task is Reward -> Notice("Seven! Score $BONUS extra or take $BONUS from someone", sound = Sound.CHEER)
            task !is Act -> null
            task.card.sign == CardSign.SWAP -> Notice("Swap any two players' cards")
            task.card.sign in meddling -> Notice("${task.card.title} anyone's card")
            else -> Notice("Who gets the ${task.card.title}?")
        }
    }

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
        val acts = when (card.sign) {
            CardSign.PLUS, CardSign.TIMES -> false
            CardSign.HEART -> has(seat, CardSign.HEART)
            else -> !card.isNumber
        }
        val (atOnce, later) = listOf(card).filter { acts }.partition { it.sign == CardSign.HEART }
        val cards = if (card.sign == CardSign.UNLUCKY) emptyList() else flips.cards + later
        val next = atOnce.map { Act(seat, it) } + if (left > 0) listOf(flips.copy(left = left, cards = cards)) else cards.map { Act(seat, it) }
        val rest = tasks.drop(1).filterNot { flips.isLast && it is Flips && it.seat == seat }
        val to = if (acts) acting else card.pileOf(seat)
        val standing = if (flips.isLast && seat in stillIn) Standing.STAYED else standings.getValue(seat)
        val flipped = copy(table = (if (left == 0) spent(seat) else table).moveTop(deck, 1, to), tasks = next + rest, standings = standings + (seat to standing)).struckBy(card, seat, flips.cards)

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
            CardSign.ONE_MORE -> next.copy(tasks = listOf(Flips(to, isLast = true)) + next.tasks)
            else -> next
        }
    }

    private fun Flip7State.done(act: Act, to: PileId, said: String, of: Seat) = copy(table = table.settled(act.card, to), tasks = tasks.drop(1), notice = Notice(said, of))

    /** Takes [card] from those waiting to act. */
    private fun TableOf<ColorCard>.settled(card: ColorCard, to: PileId) = move(acting, listOf(this[acting].indexOf(card)), to)

    private fun TableOf<ColorCard>.swept(tasks: List<Task>) = tasks.flatMap { it.cards }.fold(this) { left, card -> left.settled(card, discard) }

    /** With a Vengeance, what made [seat] flip is used up once it has. */
    private fun Flip7State.spent(seat: Seat): TableOf<ColorCard> {
        val cards = table[above(seat)]

        return table.move(above(seat), cards.indices.filter { rules[vengeance] && (cards[it].sign == CardSign.FLIP || cards[it].sign == CardSign.ONE_MORE) }, discard)
    }

    /** Once [card] has come to [seat], which had put [cards] aside. */
    private fun Flip7State.struckBy(card: ColorCard, seat: Seat, cards: List<ColorCard> = emptyList()) =
        if (card.sign == CardSign.UNLUCKY && loot(seat).size + cards.size > 1) copy(tasks = listOf(Unlucky(seat, cards)) + tasks) else this

    private fun Flip7State.struck(unlucky: Unlucky): Flip7State {
        val others = loot(unlucky.seat).filter { table[it].sign != CardSign.UNLUCKY }
        // From the last, so that the rest stay where they are
        val left = others.asReversed().fold(table) { left, place -> left.move(place, discard) }

        return copy(table = left.swept(listOf(unlucky)), tasks = tasks.drop(1), notice = Notice("loses all other cards", unlucky.seat))
    }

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

        return copy(table = table.swept(dropped), standings = standings + (seat to standing), tasks = left, notice = Notice(did, seat, sound))
    }

    /** The points for seven are lost by [robbed], if it is anyone, rather than won. */
    private fun Flip7State.scored(said: Notice, robbed: Seat? = null): Flip7State {
        val won = everyone.associateWith { points(it) - if (robbed != null && (it == robbed || hasSeven(it))) BONUS else 0 }

        return copy(won = won, scores = scores.adding { won.getValue(it.single()) }, tasks = emptyList(), isResting = true, notice = said)
    }

    private fun Flip7State.bestOfRound(): Notice {
        val most = everyone.maxOf { points(it) }
        val best = everyone.filter { points(it) == most }

        return when {
            most <= 0 -> Notice("Nobody scores")
            best.size == 1 -> Notice("scores the most, $most", best.single())
            else -> Notice("$most is the most anyone scores")
        }
    }

    private val Int.shown get() = "$this".replace('-', '−')

    private val ColorCard.title get() = when (sign) {
        CardSign.NUMBER -> "$number"
        CardSign.FLIP -> if (number == 3) "Flip Three" else "Flip Four"
        else -> toString().split(" ").joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
    }

    private val ColorCard.said get() = when {
        sign == CardSign.LUCKY || sign == CardSign.UNLUCKY -> "the $title"
        isNumber && (number == 8 || number == 11) -> "an $title"
        else -> "a $title"
    }
}
