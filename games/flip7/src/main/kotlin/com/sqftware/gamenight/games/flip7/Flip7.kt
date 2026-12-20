package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.cardsDrawn
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tieAt
import com.sqftware.gamenight.table.together
import kotlin.random.Random

/** How a seat is doing in a round. */
enum class Standing(val word: String) {
    IN(""),
    STAYED("Stayed"),
    FROZEN("Frozen"),
    BUST("Bust"),
}

/** What [seat] does before anyone has another turn. */
sealed interface Task {
    val seat: Seat
}

/** To flip so many more, which for a first card is done for it, and then to stay if it [isLast]. */
data class Flips(override val seat: Seat, val left: Int = 1, val isDealt: Boolean = false, val isLast: Boolean = false) : Task

/** To say whom [card] acts on, and if that is a Steal, by which [thief]. */
data class Act(override val seat: Seat, val card: ColorCard, val thief: Thief = Thief.ANYONE) : Task

/** Who may steal by a Steal: anyone, until its seat gives it away, and then only whoever it is given to. */
enum class Thief { ANYONE, SOMEONE_ELSE, ITS_SEAT }

data class Flip7State(
    val table: TableOf<ColorCard>,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    val dealer: Seat,
    /** Who had the last turn, or before the first one the dealer. */
    val last: Seat,
    val standings: Map<Seat, Standing>,
    val scores: Scores,
    /** The next one first. */
    val tasks: List<Task> = emptyList(),
    /** What each seat scored, once the round is over. */
    val won: Map<Seat, Int>? = null,
    val notice: Notice? = null,
)

/** Flip 7: flip one card after another for points, and stop before a number comes up again, or flip seven different ones. */
object Flip7 : DeckGame<Flip7State, ColorCard> {
    val targetOption = RuleOption.Pick("flip7.target", "Points that win the game", choices = listOf(100, 200), default = 200)
    val vengeance = RuleOption.Switch("flip7.vengeance", "With a Vengeance", default = false)
    val brutal = RuleOption.Switch("flip7.brutal", "Brutal Mode", default = false, onlyWith = Chosen(vengeance) { it })

    override val name = "Flip 7"
    override val players = 3..8
    override val playedWith = Deck.DECO
    override val options = listOf(targetOption, vengeance, brutal)
    override val inPlay = MidGame(20, deal = 2)
    override val hasHands = false

    /** A phone between eight players would have no room for what each can do. */
    override val isPassedAround = true

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to ${rules[targetOption]} points, and if there's a tie for the most, play another round. Every round, flip cards to collect numbers, which score what they say. But get a number you already have and you bust: nothing for the round.",
        "On your turn, hit to flip a card or stay to keep what you have. There's one 1 in the deck, two 2s, and so on up to ${if (rules[vengeance]) "thirteen 13s" else "twelve 12s"}, so the bigger a number is, the likelier it comes up again. There's one 0.",
        "Get seven different numbers and the round ends at once, with $BONUS extra points for you. Otherwise it ends when nobody is still in.",
    ) + if (rules[vengeance]) vengeful(rules) else paragraphs(
        "+2 to +10 add to your score, and ×2 doubles your numbers first. Neither counts toward seven.",
        "Freeze: give it to anyone still in, even yourself. They keep their points and are out of the round.",
        "Flip Three: give it to anyone still in, even yourself. They have to flip three cards. Any Freeze or Flip Three among those waits until all three are flipped.",
        "Second Chance: keep it. If you'd bust, lose it and the card that came up again instead. If you get another, give it to someone without one.",
    )

    private fun vengeful(rules: Rules) = paragraphs(
        "No cards are safe: others can get at yours until you bust, even after you stay.",
        "The 0: you score nothing unless you get seven, and can't stay. The Unlucky 7: you lose all your other cards. The Lucky 13: you can have another 13.",
        "−2 to −10 and ÷2: give it to ${if (rules.isBrutal) "anyone" else "anyone who hasn't bust"}. It comes off their score, which is halved first. ${if (rules.isBrutal) "A round can cost you points." else "A round never costs you points."}",
        "Just One More: give it to anyone who hasn't bust. They have to flip a card and then stay.",
        "Flip Four: give it to anyone who hasn't bust. They have to flip four cards. Whatever among those isn't a number waits until all four are flipped.",
        "Swap: switch any two players' cards. Steal: take anyone's card, or give it to someone who then has to. Discard: get rid of anyone's card.",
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
    val reward = Move.Say("Score $BONUS extra")

    val giveAway = Move.Say("Give it away")

    fun flip(left: Int) = Move.Say("Flip ($left to go)", listOf(deck))

    override fun start(players: Int, rules: Rules, seed: Long): Flip7State = inPlay(List(players) { emptyList() }, packFor(rules), rules, seed).shuffled().dealt(by = Seat(players - 1))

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

        return Flip7State(TableOf(piles), rules, seed, dealer = everyone.last(), last = everyone.last(), everyone.associateWith { Standing.IN }, everyone.associate { setOf(it) to 0 })
    }

    override fun table(state: Flip7State) = state.table

    override fun notice(state: Flip7State, seat: Seat) = outcome(state)?.lastWord() ?: state.question(seat) ?: state.won?.let { state.scores.tieAt(state.rules[targetOption], "round") } ?: state.notice

    override fun facts(state: Flip7State, seat: Seat): List<Fact> = listOf(Fact("First to", "${state.rules[targetOption]}")) + state.scores.flatMap { (side, score) ->
        val word = state.won?.getValue(side.single())?.let { if (it < 0) it.shown else "+$it" } ?: state.standings.getValue(side.single()).word

        listOfNotNull(Fact("Score", score.shown, side), Fact(word, seats = side).takeIf { word.isNotEmpty() })
    }

    // A card goes to the line or the side of whoever gets it, as it is a number or not, and an action does what it says
    override fun showsAtOnce(move: Move, view: TableView) = when (move) {
        is Move.Play -> move.word == "Discard" || move.from.name == move.to.name
        is Move.Swap -> move.from.name == move.with.name
        else -> false
    }

    /** A seat has either its cards in front of it or those it lost. Only its numbers have a place even without any. */
    override fun view(state: Flip7State, seat: Seat): TableView = with(state) {
        val absent = everyone.flatMap { listOf(above(it), if (it in bust) line(it) else lost(it)) }.filter { table[it].isEmpty() }

        super.view(state, seat).run { copy(piles = piles.filter { it.id !in absent }.map { it.copy(tally = tally(it.id)) }) }
    }

    override fun choices(state: Flip7State, seat: Seat): List<Choice<Flip7State>> = with(state) {
        val task = tasks.firstOrNull()

        when {
            won != null -> listOf(nextRound.together { cleared().dealt(by = everyone.inTurnAfter(dealer).first()) })
            seat != (seven ?: task?.seat ?: stillIn.inTurnAfter(last).first()) -> emptyList()
            seat == seven -> rewards(seat)
            task is Flips -> listOf(flip(task.left).then { flipping(task) })
            task is Act -> acts(task)
            else -> turn(seat)
        }
    }

    /** A number that comes up again, or the seventh, is seen where it lands before anything comes of it. */
    override fun onward(state: Flip7State): Flip7State? = with(state) {
        val task = tasks.firstOrNull()
        val clashing = state.clashing
        val seven = state.seven

        when {
            won != null -> null
            clashing != null -> clashed(clashing)
            seven != null -> if (rules.isBrutal) null else scored(Notice("flips seven for $BONUS extra!", seven, Sound.CHEER))
            task is Act -> byItself(task)
            table[deck].isEmpty() -> restocked()
            task is Flips && task.isDealt -> flipping(task)
            task == null && stillIn.isEmpty() -> scored(Notice("The round is over"))
            else -> null
        }
    }

    /** Whoever's card it is while something comes of it, so that they are not called to a turn twice. */
    override fun waitingOn(state: Flip7State, able: Set<Seat>) =
        able.ifEmpty { setOfNotNull(state.clashing ?: state.tasks.firstOrNull()?.takeUnless { it is Flips && it.isDealt }?.seat) }

    override fun outcome(state: Flip7State): Outcome? = if (state.won == null) null else state.scores.outcomeAt(state.rules[targetOption])

    override val stats: Stats<Flip7State> = Stats(
        cardsDrawn(deck, "Cards flipped", Flip7State::table),
        count("Busts") { seat -> starts { seat in it.bust } },
        count("Second chances") { seat -> before.clashing == seat && seat !in after.bust },
        count("Times frozen") { seat -> starts { it.standings[seat] == Standing.FROZEN } },
        count("Sevens flipped") { seat -> isRoundOver && after.seven == seat },
        mostScored("Best round", Flip7State::scores),
        rounds = Rounds("round", points = Flip7State::scores) { isRoundOver },
    )

    private val Change<Flip7State>.isRoundOver get() = starts { it.won != null }

    private val Flip7State.everyone get() = standings.keys

    private val Flip7State.stillIn get() = standings.filterValues { it == Standing.IN }.keys

    private val Flip7State.bust get() = standings.filterValues { it == Standing.BUST }.keys

    private val Flip7State.clashing get() = everyone.firstOrNull { table[line(it)].clash != null }

    private val Flip7State.seven get() = everyone.firstOrNull { table[line(it)].areSeven }

    private fun Flip7State.hasChance(seat: Seat) = table[above(seat)].any { it.sign == CardSign.HEART }

    private fun Flip7State.hasCards(seat: Seat) = (table[line(seat)] + table[above(seat)]).isNotEmpty()

    private fun Flip7State.points(seat: Seat) = points(table[line(seat)], table[above(seat)], rules)

    /** What stands for all of a seat's cards. */
    private fun Flip7State.front(seat: Seat) = if (seat in bust) lost(seat) else line(seat)

    private fun Flip7State.tally(pile: PileId) = everyone.firstOrNull { pile == front(it) && hasCards(it) }?.let { points(it).shown }.orEmpty()

    /** The cards of [seat] that others can get at. */
    private fun Flip7State.loot(seat: Seat): List<PiecePlace> = if (seat in bust) emptyList() else listOf(above(seat), line(seat)).flatMap { pile ->
        table[pile].indices.filter { table[pile][it].run { isNumber || isPenalty } }.map { PiecePlace(pile, it) }
    }

    private operator fun TableOf<ColorCard>.get(place: PiecePlace) = this[place.pile][place.position]

    private fun TableOf<ColorCard>.move(place: PiecePlace, to: PileId) = move(place.pile, listOf(place.position), to)

    private fun ColorCard.pileOf(seat: Seat) = if (isNumber) line(seat) else above(seat)

    private fun Flip7State.turn(seat: Seat) = listOfNotNull(
        stay.then { out(seat, Standing.STAYED, "stays on ${points(seat)}").copy(last = seat) }.takeIf { hasCards(seat) && !table[line(seat)].areZeroed(rules) },
        hit.then { copy(last = seat).flipping(Flips(seat)) },
    )

    private fun Flip7State.takers(act: Act): List<Seat> = when {
        act.card.isPenalty && rules.isBrutal -> everyone
        rules[vengeance] -> everyone - bust
        else -> stillIn.filterNot { act.card.sign == CardSign.HEART && hasChance(it) }
    }.inTurnAfter(act.seat)

    private fun Flip7State.acts(act: Act): List<Choice<Flip7State>> = when (act.card.sign) {
        CardSign.SWAP -> everyone.flatMap { one -> everyone.filter { it.index > one.index }.flatMap { swaps(act, one, it) } }
        CardSign.STEAL -> steals(act)
        CardSign.DISCARD -> everyone.flatMap { loot(it) }.map { place ->
            Move.Play(place.pile, listOf(place.position), discard, word = "Discard").then { copy(table = table.move(place, discard)).used(act, "discards the ${table[place].title}") }
        }
        else -> takers(act).map { to -> handing(act, to).then { given(act, to) } }
    }

    private fun Flip7State.handing(act: Act, to: Seat) = Move.Play(acting, listOf(table[acting].indexOf(act.card)), front(to))

    /** One that is bust has nowhere to put a card, but may still have someone else steal. */
    private fun Flip7State.steals(act: Act): List<Choice<Flip7State>> {
        val worthRobbing = everyone.filter { loot(it).isNotEmpty() }
        val others = (takers(act) - act.seat).filter { (worthRobbing - it).isNotEmpty() }

        fun next(task: Act, said: Notice? = null) = copy(tasks = listOf(task) + tasks.drop(1), notice = said)

        if (isGivenAway(act)) {
            return others.map { to -> handing(act, to).then { next(Act(to, act.card, Thief.ITS_SEAT), Notice("has to steal a card", to)) } }
        }

        val own = thefts(act)

        return if (own.isEmpty() || others.isEmpty() || act.thief == Thief.ITS_SEAT) own else own + giveAway.then { next(act.copy(thief = Thief.SOMEONE_ELSE)) }
    }

    private fun Flip7State.isGivenAway(act: Act) = act.thief == Thief.SOMEONE_ELSE || act.seat in bust

    private fun Flip7State.thefts(act: Act) = (everyone - act.seat).flatMap { loot(it) }.map { place ->
        val card = table[place]

        Move.Play(place.pile, listOf(place.position), line(act.seat), word = "Steal").then { copy(table = table.move(place, card.pileOf(act.seat))).used(act, "steals the ${card.title}").struckBy(card, act.seat) }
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
    private fun Flip7State.byItself(act: Act): Flip7State? {
        val acts = acts(act)

        return if (acts.isEmpty()) used(act, "has no use for the ${act.card.title}") else acts.singleOrNull()?.run { effect(move) }
    }

    private fun Flip7State.question(seat: Seat): Notice? {
        val act = tasks.firstOrNull() as? Act
        val rewarded = seven.takeIf { won == null && rules.isBrutal }

        return when {
            rewarded == seat -> Notice("Seven! Score $BONUS extra or take $BONUS from someone", sound = Sound.CHEER)
            rewarded != null -> Notice("flips seven!", rewarded, Sound.CHEER)
            act?.seat != seat || onward(this) != null -> null
            act.card.sign == CardSign.SWAP -> Notice("Swap any two players' cards")
            act.card.sign == CardSign.STEAL && isGivenAway(act) -> Notice("Who has to steal?")
            act.card.sign == CardSign.STEAL || act.card.sign == CardSign.DISCARD -> Notice("${act.card.title} anyone's card")
            else -> Notice("Who gets the ${act.card.title}?")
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

    /** What a flip turns up to act does so after the last of them, but for a spare Second Chance. */
    private fun Flip7State.flipping(flips: Flips): Flip7State {
        val seat = flips.seat
        val card = table[deck].last()
        val acts = when (card.sign) {
            CardSign.PLUS, CardSign.TIMES -> false
            CardSign.HEART -> hasChance(seat)
            else -> !card.isNumber
        }
        val act = listOf(Act(seat, card)).filter { acts }
        val more = listOf(flips.copy(left = flips.left - 1)).filter { it.left > 0 }
        val waiting = tasks.drop(1).takeWhile { it is Act && it.seat == seat }
        val next = (if (card.sign == CardSign.HEART) act + more + waiting else more + waiting + act) + tasks.drop(1 + waiting.size)

        val flipped = copy(table = table.moveTop(deck, 1, if (acts) acting else card.pileOf(seat)), tasks = next).struckBy(card, seat)
        val numbers = flipped.table[line(seat)]
        val after = when {
            // What a Just One More found waiting is still to be seen to, even if it busts its seat
            flips.isLast -> if (seat in stillIn) flipped.out(seat, Standing.STAYED) else flipped
            numbers.clash != null && !hasChance(seat) -> flipped.withoutActs(seat)
            else -> flipped
        }
        val also = when {
            card.sign == CardSign.UNLUCKY && loot(seat).isNotEmpty() -> " and loses all else"
            flips.left > 1 -> ", ${flips.left - 1} to go"
            card.isNumber && numbers.size == 6 && numbers.clash == null -> ": one more for seven!"
            else -> ""
        }

        return after.copy(notice = Notice("${if (flips.isDealt) "is dealt" else "flips"} ${card.said}$also", seat))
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

    private fun Flip7State.done(act: Act, to: PileId, said: String, of: Seat) = copy(table = table.settled(act, to), tasks = tasks.drop(1), notice = Notice(said, of))

    /** Takes its card from those waiting to act. */
    private fun TableOf<ColorCard>.settled(act: Act, to: PileId) = move(acting, listOf(this[acting].indexOf(act.card)), to)

    private fun Flip7State.withoutActs(seat: Seat): Flip7State {
        val lost = tasks.filterIsInstance<Act>().filter { it.seat == seat }

        return copy(table = lost.fold(table) { table, act -> table.settled(act, discard) }, tasks = tasks - lost)
    }

    /** Once [card] has come to [seat], which loses all else to the unlucky one. */
    private fun Flip7State.struckBy(card: ColorCard, seat: Seat): Flip7State {
        if (card.sign != CardSign.UNLUCKY) return this

        // From the last, so that the rest stay where they are
        val others = loot(seat).filter { table[it] != card }.asReversed()

        return copy(table = others.fold(table) { table, place -> table.move(place, discard) }).withoutActs(seat)
    }

    private fun Flip7State.clashed(seat: Seat): Flip7State {
        val at = checkNotNull(table[line(seat)].clash)
        val chance = table[above(seat)].indexOfFirst { it.sign == CardSign.HEART }

        return if (chance >= 0) {
            copy(table = table.move(line(seat), listOf(at), discard).move(above(seat), listOf(chance), discard), notice = Notice("is saved by a Second Chance", seat))
        } else {
            copy(table = table.moveAll(line(seat), lost(seat)).moveAll(above(seat), lost(seat))).out(seat, Standing.BUST, "busts on another ${table[line(seat)][at].number}", Sound.BUST)
        }
    }

    /** [seat] has no more turns this round, nor cards to flip. */
    private fun Flip7State.out(seat: Seat, standing: Standing, did: String = "", sound: Sound? = null) =
        copy(standings = standings + (seat to standing), tasks = tasks.filterNot { it is Flips && it.seat == seat }, notice = Notice(did, seat, sound))

    /** The points for seven are lost by [robbed], if it is anyone, rather than won. */
    private fun Flip7State.scored(said: Notice, robbed: Seat? = null): Flip7State {
        val won = everyone.associateWith { points(it) - if (robbed != null && (it == robbed || it == seven)) BONUS else 0 }

        return copy(won = won, scores = scores.adding { won.getValue(it.single()) }, tasks = emptyList(), notice = said)
    }

    private val Int.shown get() = "$this".replace('-', '−')
}
