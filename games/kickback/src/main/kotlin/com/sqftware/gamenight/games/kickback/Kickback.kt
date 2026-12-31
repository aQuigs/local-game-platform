package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.decksOption
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.countRemembering
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.faces
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tryAny
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

@Serializable
data class KickbackState(
    val table: Table,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    val progress: List<Progress>,
    /** The seats whose goals are in order, which nobody else sees until everyone's are. */
    val ready: Set<Seat>,
    /** Whose turn it is, or will be once everyone is ready. */
    val turn: Seat,
    /** How many cards that seat has yet to draw before it can play any. */
    val draws: Int,
    /** How many cards each seat draws on its next turn on top of the usual, as for playing late in the first round. */
    val extra: List<Int> = progress.map { 0 },
    /** How many seats have yet to end their first turn. */
    val firstTurns: Int = 0,
    /** Whether the last card drawn this turn was from there. */
    val drewFromDeck: Boolean = false,
    /** What the last set comes to, until the next draw. */
    val effects: Effects? = null,
    val notice: Notice? = null,
    /** The goals that everyone has to finish, besides those that each picks. */
    val shared: List<Goal> = Goal.entries.take(TO_FINISH),
)

/**
 * What a set that [by] played comes to, which happens a goal at a time: [goals] says whose each of them is, first those that [by] finishes and then those that
 * others lose, and so many of them are [done]. All of the set together is [made].
 */
@Serializable
data class Effects(val by: Seat, val made: Goal, val goals: List<Seat>, val done: Int = 0) {
    /** Whose goal is next, if any is left. */
    val next: Seat? get() = goals.getOrNull(done)

    /** How many goals each of the others has lost by it so far. */
    val setBack: Map<Seat, Int> get() = goals.take(done).filter { it != by }.groupingBy { it }.eachCount()

    /** How many goals [seat] has moved on by it so far, or back if that is below zero. */
    fun moved(seat: Seat): Int = goals.take(done).count { it == seat } * if (seat == by) 1 else -1
}

/**
 * Kickback: finish so many goals, of which some are the same for everyone, in an order of one's own. A set of cards counts as every goal that is in it: it
 * finishes the one its seat is on, and costs others who are on any of them the last goal that they finished.
 */
object Kickback : CardGame<KickbackState> {
    /** One pack is enough for so many players. */
    private const val MOST_WITH_ONE_PACK = 3

    val decksOption = decksOption("kickback.decks") { if (it == 1) MOST_WITH_ONE_PACK else it * 4 }.copy(before = Before.As(1))

    val finishOption = RuleOption.Pick("kickback.finish", "Goals to finish", choices = (3..7).toList(), default = TO_FINISH, before = Before.As(TO_FINISH))

    /** How many of those each picks for themselves. The rest are the same for everyone. The most of both take the eleven goals that there are for two players. */
    val picksOption = RuleOption.Pick("kickback.picks", "Goals you pick", choices = (0..4).toList(), default = 2, words = mapOf(0 to "None"), part = RuleOption.Part(finishOption, times = 1), before = Before.As(2))
    val shortOption = RuleOption.Switch("kickback.short", "Straights and flushes of 4 cards", default = false)
    val lockOption = RuleOption.Switch("kickback.lockBefore", "You can't lose two goals in a row", default = false, before = Before.As(false))
    val severalOption = RuleOption.Switch("kickback.double", "One set can count for several goals", default = false, before = Before.As(false))
    val toFinalOption = RuleOption.Switch("kickback.toFinal", "One set can finish Jump Ahead and your final goal", default = false, onlyWith = { it[severalOption] }, before = Before.As(false))

    override val name = "Kickback"
    override val overview = "Race to finish five goals, such as a flush or a full house, in an order you choose. The goals are different every game. Play a set that others are working on, and you knock them back a goal."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer: KSerializer<KickbackState> = Mended
    override val isNiche = true
    override val wire = 302
    override val players = 2..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(decksOption, finishOption, picksOption, shortOption, lockOption, severalOption, toFinalOption, showMoves)
    override val inPlay get() = recorded
    override val glimpse get() = glimpsed
    override val hasHands = true

    private const val DRAWN = 2

    /** How many are on offer for each goal that is picked. */
    private const val OFFERED_FOR_EACH = 2

    /** More on offer than this, and than there are to finish, lie in two rows, for each to be large enough to read. */
    private const val MOST_IN_ROW = 4

    /** How many more those after the first draw in the first round: one more than whoever is before them, up to so many. */
    private const val MOST_FOR_LATE = 2

    /** For each set that knocks anyone back. */
    private const val BONUS = 2

    /** How long each goal that a set finishes or costs takes, in milliseconds, or less where all of them would take longer than so many. */
    private const val EFFECT_MILLIS = 700
    private const val MOST_MILLIS = 3500
    private const val PLAY = "Play set"

    private val picked = Tag("✓", Dye.YELLOW)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun notes(rules: Rules) = Goal.entries.associate { it.card(rules.long) to it.notes(rules) }

    val deck = PileId("deck")
    val discard = PileId("discard")

    /** Face up for all to see, and those before it out of the way. Nobody draws from either. */
    val lastSet = PileId("played")
    val spent = PileId("spent")
    val ready = Move.Say("Ready")
    val changePicks = Move.Say("Change picks")
    val keepPicks = Move.Say("Keep picks")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun goals(seat: Seat) = PileId("goals", seat)

    /** A row of the goals that it picks from, those it has picked among them. */
    fun offer(seat: Seat, row: Int = 0) = PileId(if (row == 0) "offer" else "offer2", seat)

    internal val Rules.long get() = if (this[shortOption]) SHORT else LONG
    internal val Rules.toFinish get() = this[finishOption]
    internal val Rules.picks get() = this[picksOption]

    /** How many goals of a player one set counts for. */
    internal val Rules.mostGoals get() = if (this[severalOption]) toFinish else 1

    /** Whether one set can count for both Jump Ahead and the final goal, with all that is between them. */
    internal val Rules.goesToFinal get() = this[severalOption] && this[toFinalOption]

    /** How many goals are the same for everyone, and how many are on offer to pick from. */
    internal val Rules.shared get() = toFinish - picks
    internal val Rules.offered get() = picks * OFFERED_FOR_EACH

    /** How many cards a hand has between turns. */
    internal fun handOf(players: Int) = if (players > MOST_WITH_ONE_PACK) 8 else 9

    override fun start(players: Int, rules: Rules, seed: Long): KickbackState {
        val random = Random(seed)
        val everyone = seats(players)
        val cards = pack(rules[decksOption]).shuffled(random)
        val bare = deal(everyone.map { emptyList() }, deck = cards, rules = rules, seed = random.nextLong())
        val first = everyone.random(random)
        val goals = (if (players == 2) Goal.entries - Goal.KICKER else Goal.entries).shuffled(random)
        val shared = goals.take(rules.shared).sorted()
        val offered = goals.drop(rules.shared).take(rules.offered).sorted()
        val dealt = bare.table.dealt(deck, everyone.map(::hand), handOf(players)).moveTop(deck, 1, discard)

        return bare.copy(
            table = everyone.fold(dealt) { table, seat -> table.inOrder(seat) },
            progress = everyone.map { Progress(shared, left = offered).allowed(rules) },
            shared = shared,
            ready = emptySet(),
            turn = first,
            firstTurns = players,
            extra = everyone.map { minOf((it.index - first.index).mod(players), MOST_FOR_LATE) },
        )
    }

    /** A turn of the first seat, from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        progress: List<Progress> = hands.map { Progress() },
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): KickbackState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            put(Kickback.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(Kickback.discard, Pile(discard, Faces.UP, "Discard", PileLayout.HEAP))
            put(lastSet, Pile(emptyList(), Faces.UP, "Last set", PileLayout.ROW, PilePlace.InMiddle))
            put(spent, Pile(emptyList(), Faces.DOWN, "Played"))
            for (seat in everyone) put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
        }

        return KickbackState(Table(piles), rules, seed, progress, ready = everyone.toSet(), turn = everyone.first(), draws = DRAWN)
    }

    override fun table(state: KickbackState) = state.table

    override fun notice(state: KickbackState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: KickbackState, seat: Seat): List<Fact> = with(state) {
        everyone.flatMap { each ->
            val own = setOf(each)

            if (isOrdering) {
                listOf(Fact("Ready", seats = own)).filter { each in ready }
            } else {
                listOfNotNull(Fact("Goals", "${progress[each.index].finished}", own), bonusOf(each)?.let { Fact(it, seats = own) })
            }
        }
    }

    override fun view(state: KickbackState, seat: Seat): TableView = with(state) {
        super.view(state, seat).run {
            val dealt = piles.map { if (it.id == hand(seat)) it.copy(tellsSize = true) else it }
            // Until the goals are chosen, they have the room of all that nobody can play from or to yet
            val inPlay = if (isOrdering) dealt.filter { it.id.seat != null } else dealt

            copy(piles = inPlay + everyone.flatMap { if (it == seat && isPicking(it)) toPickFrom(it) else listOf(goalsOf(it, isOwn = it == seat)) }, ask = ask(seat), holdsTaps = !isDrawingOn)
        }
    }

    /**
     * Those of several others lie at their seats, to go along with them where so many are in a row that scrolls. While they are being put in
     * order, none is current, and only their own seat sees them.
     */
    private fun KickbackState.goalsOf(seat: Seat, isOwn: Boolean): PileView {
        val goals = progress[seat.index].laid(goals(seat), rules.long, moved = effects?.moved(seat) ?: 0).copy(place = if (isOwn || progress.size == 2) PilePlace.InMiddle else PilePlace.AtSeat)
        if (!isOrdering) return goals
        if (!isOwn) return goals.copy(pieces = List(rules.toFinish) { null }, faded = emptySet())

        return goals.copy(faded = emptySet(), isNumbered = true, heading = ask(seat))
    }

    /** What [seat] picks from, under what it has to do anyway. All of it stays where it is, for the seat to see what it has picked, and to put that back. */
    private fun KickbackState.toPickFrom(seat: Seat): List<PileView> {
        fun row(id: PileId, label: String, goals: List<Goal>, heading: String) =
            PileView(id, label, PileLayout.ROW, goals.map { it.card(rules.long) }.faces, PilePlace.InMiddle, deck = Deck.GOALS, heading = heading)

        val own = progress[seat.index]
        val required = row(goals(seat), "Goals", shared, if (shared.isEmpty()) "" else "Everyone does ${if (shared.size == 1) "this one" else "these"}")

        return listOf(required) + offered(seat).entries.mapIndexed { at, (id, goals) ->
            row(id, "On offer", goals, if (at == 0) "Pick ${rules.picks} of these" else "").copy(
                faded = goals.indices.filterNot { own.mayToggle(goals[it], rules.toFinish) }.toSet(),
                tags = goals.indices.filter { goals[it] in own.order }.associateWith { picked },
            )
        }
    }

    private fun KickbackState.isPicking(seat: Seat) = isOrdering && progress[seat.index].run { isRepicking || order.size < rules.toFinish }

    private fun KickbackState.ask(seat: Seat): String = when {
        isOrdering -> if (seat in ready) "" else progress[seat.index].whyNotReady(rules) ?: "Drag them into your order"
        seat != turn || effects?.next != null -> ""
        draws > 0 -> if (spare > 0) "Draw $draws more" else "Draw $draws cards"
        // Short, as a card that is lifted lies over a second line
        else -> anyGoal(seat) ?: if (spare > 0) "Play or discard $spare" else if (spare < 0) "Play or draw ${-spare}" else "Play or end your turn"
    }

    /** What [seat] draws more than usual, and for what while it does. */
    private fun KickbackState.bonusOf(seat: Seat): String? {
        val now = if (seat == turn && draws > 0) spare + draws - DRAWN else 0
        val next = extra[seat.index]

        return when {
            isOver -> null
            now > 0 -> "+$now for ${if (firstTurns > 0) "going ${ORDINALS[progress.size - firstTurns]}" else "knocking back"}"
            next > 0 -> "Draws ${DRAWN + next} next turn"
            else -> null
        }
    }

    private fun KickbackState.anyGoal(seat: Seat): String? = goalOf(seat)?.takeIf { !it.isSet && setsFor(it, seat) == setGoals }?.let { "Any goal finishes ${it.says}" }

    override fun choices(state: KickbackState, seat: Seat): List<Choice<KickbackState>> = with(state) {
        when {
            isPicking(seat) -> picks(seat)
            isOrdering -> if (seat in ready) emptyList() else ordering(seat)
            seat != turn -> emptyList()
            // What a player mostly does lies last
            draws > 0 -> listOf(discard, deck).filter { table[it].isNotEmpty() }.map { from -> Move.Say(if (from == deck) "Draw" else "Take ${table[from].last()}", at = listOf(from)).then { drawing(from) } }
            else -> listOf(ending()) + sets()
        }
    }

    override fun tries(state: KickbackState, seat: Seat): List<Try> = with(state) {
        if (isOrdering || draws > 0) return emptyList()
        val held = table[hand(seat)]
        val least = setGoals.minOf { it.size(rules.long) }
        if (held.size < least) return emptyList()

        listOf(Try(ending().move), tryAny(hand(seat), held.size, lastSet, most = held.size, word = PLAY, always = true, least = least) { positions -> refusal(positions.map(held::get)) })
    }

    override fun onward(state: KickbackState): KickbackState? = with(state) { effects?.next?.let { afterNext(effects, it) } ?: restocked() }

    override fun pause(state: KickbackState): Duration = state.effects?.takeIf { it.next != null }?.let { minOf(EFFECT_MILLIS, MOST_MILLIS / it.goals.size).milliseconds } ?: super.pause(state)

    override fun waitingOn(state: KickbackState, able: Set<Seat>): Set<Seat> = if (state.effects?.next == null) able else setOf(state.turn)

    /** With a new deck, once the last has run out. */
    private fun KickbackState.restocked(): KickbackState? {
        val gathered = gathered()
        if (table[deck].isNotEmpty() || gathered[discard].size < 2) return null
        val (stocked, next) = gathered.restocked(deck, discard, seed)

        return copy(table = stocked, seed = next, notice = Notice("The sets and the discards are shuffled into a new deck"))
    }

    /** With every set under the discards, to be shuffled with them. The last too, or it could hold what everyone is waiting for, for good. */
    private fun KickbackState.gathered() = table.moveAllUnder(lastSet, discard).moveAllUnder(spent, discard)

    override fun outcome(state: KickbackState): Outcome? = with(state) {
        if (!isOver) null else placedByHighest(progress.size) { progress[it.index].finished }
    }

    override val stats: Stats<KickbackState> = Stats(
        sum("Players knocked back") { seat -> after.effects?.takeIf { this.seat == seat && it.done == 0 }?.run { goals.distinct().count { it != by } } },
        sum("Goals lost") { seat -> maxOf(0, -gained(seat)) },
        countRemembering("Turns with two or more goals finished") { seat, earlier -> earlier.takeLastWhile { it.before.turn == seat }.sumOf { it.gained(seat) }.let { it < 2 && it + gained(seat) >= 2 } },
        rounds = Rounds("turn", label = "Goals finished after each turn", points = { state -> state.everyone.associate { setOf(it) to state.progress[it.index].finished } }) { after.turn != before.turn },
    )

    private fun Change<KickbackState>.gained(seat: Seat) = added { it.progress[seat.index].finished }

    private val KickbackState.everyone get() = seats(progress.size)

    /** All but the seat in turn. */
    private val KickbackState.others get() = everyone - turn

    private fun KickbackState.goalOf(seat: Seat) = progress[seat.index].current

    /** The goals that [seat] picks from, always in the same order, by the row that they lie in. */
    private fun KickbackState.offered(seat: Seat): Map<PileId, List<Goal>> {
        val goals = progress[seat.index].run { left + order - shared.toSet() }.sorted()
        val most = maxOf(MOST_IN_ROW, rules.toFinish)

        return goals.chunked(if (goals.size > most) (goals.size + 1) / 2 else most).withIndex().associate { (row, each) -> offer(seat, row) to each }
    }

    private val KickbackState.isOrdering get() = ready.size < progress.size

    private val KickbackState.isOver get() = progress.any { it.isDone }

    /** How many cards the seat in turn has more than a hand has between turns, or less than nothing if it has fewer. */
    private val KickbackState.spare get() = table[hand(turn)].size - handOf(progress.size)

    /** Whether the seat in turn has drawn from the deck and is to draw again, so that a second tap is meant. After one from the discards, another card is on top of them. */
    private val KickbackState.isDrawingOn get() = draws > 0 && drewFromDeck

    /** The goals of this game that are sets of cards. One on offer that nobody picked is none of them. */
    private val KickbackState.setGoals get() = progress.flatMap { it.order }.filterTo(mutableSetOf()) { it.isSet }

    /** The sets that [goal] of [seat] is finished by, any one of them. Where nobody else is on a set, any will do for Kicker, or a game could be stuck. */
    private fun KickbackState.setsFor(goal: Goal, seat: Seat): Set<Goal> = when (val aim = progress[seat.index].aimOf(goal)) {
        Goal.KICKER -> (everyone - seat).mapNotNullTo(mutableSetOf()) { progress[it.index].set }.ifEmpty { setGoals }
        else -> setOf(aim)
    }

    private fun KickbackState.setsFor(seat: Seat): Set<Goal> = goalOf(seat)?.let { setsFor(it, seat) }.orEmpty()

    /** The goals that a set with all of [made] in it knocks [seat] back on: the one it is on, and by the house rule each that it then falls back to. */
    private fun KickbackState.lostBy(seat: Seat, made: Set<Goal>): List<Goal> =
        progress[seat.index].back(rules).takeWhile { goal -> setsFor(goal, seat).any { it in made } }.toList()

    /** What a set with all of [made] in it finishes. */
    private fun KickbackState.finishedBy(made: Set<Goal>): List<Goal> =
        progress[turn.index].next(rules).takeWhile { goal -> setsFor(goal, turn).any { it in made } }.toList()

    /** The sets, each a goal by itself, that a set with all of [made] in it finishes a goal by, or knocks someone back on. */
    private fun KickbackState.reachedBy(made: Set<Goal>): List<Goal> = (finishedBy(made).flatMap { setsFor(it, turn) } + others.flatMap { seat -> lostBy(seat, made).flatMap { setsFor(it, seat) } }).filter { it in made }

    /** Low to high, so that what is played lies in order. */
    private fun Table.inOrder(seat: Seat) = sorted(hand(seat)) { it.rank.ordinal }

    /** Any one on offer that [seat] may pick, until it has enough, or put back by touching it again. With enough, it may also keep them all. */
    private fun KickbackState.picks(seat: Seat): List<Choice<KickbackState>> = progress[seat.index].run {
        val touched = offered(seat).flatMap { (row, goals) ->
            goals.withIndex().filter { (_, goal) -> mayToggle(goal, rules.toFinish) }.map { (at, goal) -> Move.PointAt(row, at).then { going(seat, toggling(goal, rules)) } }
        }

        touched + listOf(keepPicks.then { going(seat, copy(isRepicking = false)) }).filter { isRepicking }
    }

    private fun KickbackState.ordering(seat: Seat): List<Choice<KickbackState>> = progress[seat.index].run {
        val swaps = order.indices.toList().choose(2).map { (one, other) -> Move.Swap(goals(seat), one, goals(seat), other).then { going(seat, swapped(one, other)) } }
        val again = changePicks.then { going(seat, copy(isRepicking = true)) }

        listOf(again).filter { offered(seat).isNotEmpty() } + swaps + listOf(Kickback.ready.then { readied(seat) }).filter { whyNotReady(rules) == null }
    }

    private fun KickbackState.going(seat: Seat, theirs: Progress) = copy(progress = progress.with(seat, theirs))

    private fun KickbackState.readied(seat: Seat) = copy(ready = ready + seat).run { if (isOrdering) this else copy(notice = Notice("starts", turn)) }

    /** Every set that is all of a goal it finishes, or knocks someone back on. */
    private fun KickbackState.sets(): List<Choice<KickbackState>> {
        val held = table[hand(turn)]
        val sure = (others.filterNot { progress[it.index].isSafe } + turn).flatMapTo(mutableSetOf()) { setsFor(it) }
        val further = reachedBy(setGoals).toSet() - sure

        // Only what may count for several goals is looked at a set at a time, as there may be thousands
        val worthwhile = (sure.flatMap { it.among(held, rules.long) } + further.flatMap { goal -> goal.among(held, rules.long).filter { goal in reachedBy(madeOf(it.map(held::get))) } }).distinct()

        return worthwhile.map { set -> Move.Play(hand(turn), set, lastSet, word = PLAY).then { playing(set) } }
    }

    private fun KickbackState.madeOf(cards: List<Card>) = setGoals.madeOf(cards, rules.long)

    /** What ends the turn, with as many cards in hand as there are between turns. After a set, that set is still the last move to see again. */
    private fun KickbackState.ending(): Choice<KickbackState> {
        val isPassing = effects != null

        return when {
            spare > 0 -> Move.Play(hand(turn), table[hand(turn)].indices.toList(), discard, most = spare, word = "Discard $spare & end turn", least = spare).then(isPassing = isPassing) { discarding(it.positions) }
            spare < 0 -> Move.Say("Draw ${-spare} & end turn").then(isPassing = isPassing) { refilling() }
            else -> endTurn.then(isPassing = isPassing) { ended() }
        }
    }

    private fun KickbackState.refusal(cards: List<Card>): String {
        val whole = Goal.entries.filter { it.isAllOf(cards, rules.long) }
        val ours = whole.filter { it in setGoals }
        val enough = reachedBy(madeOf(cards)).firstOrNull()
        val within = others.filter { seat -> setsFor(seat).any { it in ours } }
        val goal = within.firstOrNull()?.let { goalOf(it) }
        val on = within.filter { goalOf(it) == goal }

        return when {
            enough != null -> "Play just ${enough.says}, not ${ours.first().says}"
            goal != null -> "${on.named} ${if (on.size == 1) "is" else "are"} on ${goal.says}, but ${whySafe(on)}"
            ours.isNotEmpty() -> "Nobody is on ${ours.joinToString(" or ") { it.says }}"
            whole.isNotEmpty() -> "${whole.first().title} isn't a goal in this game"
            else -> (setsFor(turn) + setGoals).firstNotNullOfOrNull { it.whyNot(cards, rules.long) } ?: "That's not a set for any of the goals"
        }
    }

    /** Why nothing knocks any of [seats] back. */
    private fun KickbackState.whySafe(seats: List<Seat>): String {
        val isOne = seats.size == 1

        return when (seats.count { progress[it.index].finished == 0 }) {
            0 -> if (isOne) "their last goal is locked" else "their last goals are locked"
            seats.size -> if (isOne) "has no goal to lose" else "have no goals to lose"
            else -> "none of them can lose a goal"
        }
    }

    private fun KickbackState.drawing(from: PileId): KickbackState {
        val said = if (from == discard) "takes the ${table[from].last()}" else "draws a card"

        return copy(table = table.moveTop(from, 1, hand(turn)).inOrder(turn), draws = draws - 1, drewFromDeck = from == deck, effects = null, notice = Notice(said, turn))
    }

    private fun KickbackState.refilling(): KickbackState {
        val runsOut = table[deck].size < -spare
        val (drawn, next) = (if (runsOut) gathered() else table).drawn(-spare, deck, discard, hand(turn), seed)

        return copy(table = drawn.inOrder(turn), seed = next, notice = Notice("draws ${Count(-spare, "card", "cards")}${if (runsOut) ", with the deck shuffled anew" else ""}", turn)).ended()
    }

    private fun KickbackState.discarding(cards: List<Int>): KickbackState {
        val said = cards.singleOrNull()?.let { "the ${table[hand(turn)][it]}" } ?: "${cards.size} cards"

        return copy(table = table.move(hand(turn), cards, discard), notice = Notice("discards $said", turn)).ended()
    }

    private fun KickbackState.ended(): KickbackState {
        val next = everyone.inTurnAfter(turn).first()

        return copy(turn = next, draws = DRAWN + extra[next.index], extra = extra.with(next, 0), firstTurns = maxOf(0, firstTurns - 1), drewFromDeck = false)
    }

    private fun times(many: Int) = when (many) {
        1 -> ""
        2 -> " twice"
        else -> " $many times"
    }

    /** Whoever finishes their last goal has won, before that could knock anyone back. All that it comes to goes by the goals that everyone is on as it is played. */
    private fun KickbackState.playing(set: List<Int>): KickbackState {
        val cards = set.map(table[hand(turn)]::get)
        val made = madeOf(cards)
        val finishes = finishedBy(made)
        val isLast = progress[turn.index].run { finished + finishes.size == order.size }
        val lost = if (isLast) emptyList() else others.inTurnAfter(turn).flatMap { seat -> lostBy(seat, made).map { seat } }

        return copy(table = table.moveAll(lastSet, spent).move(hand(turn), set, lastSet))
            .telling(Effects(turn, reachedBy(made).first { it.isAllOf(cards, rules.long) }, goals = finishes.map { turn } + lost))
    }

    /** After the next of these [effects], which is [seat] finishing a goal or losing one. */
    private fun KickbackState.afterNext(effects: Effects, seat: Seat): KickbackState {
        val by = effects.by
        val isFirstLost = seat != by && effects.setBack.isEmpty()

        return going(seat, progress[seat.index].run { if (seat == by) finishing(rules[lockOption]) else knockedBack() })
            .copy(extra = if (isFirstLost) extra.with(by, extra[by.index] + BONUS) else extra)
            .telling(effects.copy(done = effects.done + 1))
    }

    /** With these [effects] of the last set, saying what it has come to so far. */
    private fun KickbackState.telling(effects: Effects): KickbackState {
        val (by, made, goals, done) = effects
        val finishes = progress[by.index].run { order.take(finished) }.takeLast(effects.moved(by))
        val hit = effects.setBack.map { (seat, many) -> seat.named + times(many) }.listed()
        val finished = finishes.map { it.says }.listed() + if (finishes.none { it.isSet }) " with ${made.says}" else ""

        val said = when {
            done == 0 -> Notice("plays ${made.says}", by)
            hit.isEmpty() -> Notice("finishes $finished", by, Sound.CHEER)
            finishes.isNotEmpty() -> Notice("finishes $finished and knocks back $hit!", by, Sound.BUST)
            else -> Notice("knocks back $hit with ${made.says}!", by, Sound.BUST)
        }

        return copy(effects = effects, notice = said.copy(isPassing = effects.next != null))
    }
}
