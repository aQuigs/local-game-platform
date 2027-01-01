package com.sqftware.gamenight.games.mao

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.decksFor
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Said
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

enum class Stage {
    PLAY,

    /** The winner of the round makes a secret rule, which everyone plays by from the next round on. */
    MAKING,
    OVER,
}

/** What [seat] has to say by the tick numbered [until], and how it reads once said. */
@Serializable
data class Due(val seat: Seat, val phrase: String, val until: Int, val words: String = phrase)

@Serializable
data class MaoState(
    val table: Table,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    /** Who dealt this round, and once it is won, who won it and deals the next. */
    val dealer: Seat,
    val turn: Seat,
    /** Rounds won. */
    val wins: Scores,
    /** Cards owed for what was done between rounds, by seat, which the next deal gives. */
    val owed: List<Int>,
    val made: List<SecretRule> = emptyList(),
    val stage: Stage = Stage.PLAY,
    val draft: Draft = Draft(),
    val clockwise: Boolean = true,
    /** Whether any card may go on the one on top. */
    val wild: Boolean = false,
    val due: List<Due> = emptyList(),
    /** What each seat said last, which shows by its name for a few ticks. */
    val said: List<Said> = emptyList(),
    /** Seconds of play, which a point of order stops. */
    val ticks: Int = 0,
    /** The tick at which the seat in turn came to be. */
    val turnSince: Int = 0,
    /** Whether a point of order has stopped play. */
    val inOrder: Boolean = false,
    /** The tick until which a remark costs nothing, as words that trail the end of a point of order do not. */
    val talkUntil: Int = 0,
    /** The tick until which each seat may thank the table for its last penalty, whether or not that called for thanks. */
    val thanksUntil: Map<Seat, Int> = emptyMap(),
    /** The first seat in turn to find no card to draw since one was last played, whose turn coming around again shows that the table is stuck. */
    val dry: Seat? = null,
    val notice: Notice? = null,
) {
    val everyone: List<Seat> get() = seats(wins.size)

    /** The seat that has played its last card, while it waits to see whether it said all it had to. */
    val out: Seat? get() = everyone.firstOrNull { table[Mao.hand(it)].isEmpty() }.takeIf { stage == Stage.PLAY }

    /** Whether [card] may go on the pile now. */
    fun fits(card: Card): Boolean {
        val top = table[Mao.pile].lastOrNull()

        return wild || top == null || card.rank == top.rank || card.suit == top.suit
    }
}

/**
 * Mao: be rid of every card, by rules that nobody may tell, and that grow with every round. Anyone may touch any card at any time, so
 * nothing on the table tells what is legal: a card that breaks a rule comes back with another, as does anything said or asked that should not be.
 */
object Mao : CardGame<MaoState> {
    val rounds = RuleOption.Pick("mao.rounds", "Rounds to win", choices = listOf(1, 3, 5), default = 3)

    override val name = "Mao"
    override val overview = "A card game whose rules nobody will tell you. Break one, and you get a penalty card and a hint, and the rest is up to you."
    override val traits = Traits(Length.MEDIUM, Difficulty.HARD)
    override val serializer = MaoState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(rounds)
    override val inPlay = MidGame(10)
    // Where nobody breaks a rule that How to play does not show too
    override val glimpse = MidGame(4)
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false
    override val isSortedBySuit = true
    override val movesStandAlone = true
    override val wire = 117

    const val NICE = "Have a nice day"
    const val VERY_NICE = "Have a very nice day"
    const val MAO = "Mao"
    const val NAME = "Name the card"
    const val ORDER = "Point of order"
    const val END_ORDER = "End point of order"
    const val THANKS = "Thank you"

    /** All there is to say, in the order of the board: what the rules call for among everyday table talk. */
    val phrases = listOf("All hail the Chairman", END_ORDER, "Good luck", NICE, VERY_NICE, "Hold on", "I like this game", MAO, NAME, "Nice one", "Oops", ORDER, "Skip", "Sorry", THANKS, "You're welcome")

    private const val DEALT = 7
    private const val ONE_DECK = 5
    private const val TOUCHING = "Touching cards"
    private const val OUT_OF_TURN = "Playing out of turn"

    /** Ticks to say what a card or a penalty calls for, a tick being a second or less from when it is counted. */
    internal const val WINDOW = 4

    /** Ticks that the seat in turn has to play or draw. */
    internal const val DELAY = 10

    /** Ticks that what a seat says shows by its name. */
    private const val SHOWN = 3

    val deck = PileId("deck")
    val pile = PileId("pile")

    fun hand(seat: Seat) = PileId("hand", seat)

    internal val draw = Move.Say("Draw", at = listOf(deck))
    private val chat = Move.Use(Feature.CHAT)
    private val guide = Move.Use(Feature.GUIDE)

    override fun howToPlay(rules: Rules) =
        paragraphs("The only rule I can tell you is this one: " + if (rules[rounds] == 1) "the first to win a round wins." else "the first to win ${rules[rounds]} rounds wins.")

    override fun start(players: Int, rules: Rules, seed: Long) = laidOut(List(players) { emptyList() }, deck = packFor(players), rules = rules, seed = seed).dealt(by = null)

    internal fun packFor(players: Int): List<Card> = pack(decksFor(players, ONE_DECK))

    /** Cards as given, bottom card first, for [start] and for tests that need to know every card, with seat 0 to play. */
    internal fun laidOut(hands: List<List<Card>>, deck: List<Card>, pile: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): MaoState {
        val everyone = seats(hands.size)

        return MaoState(tableOf(hands, deck, pile), rules, seed, dealer = everyone.last(), turn = everyone.first(), wins = everyone.associate { setOf(it) to 0 }, owed = everyone.map { 0 })
    }

    private fun tableOf(hands: List<List<Card>>, deck: List<Card>, pile: List<Card>) = Table(
        seats(hands.size).associate { hand(it) to Pile(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } +
            (Mao.deck to Pile(deck, Faces.DOWN, "Deck")) +
            (Mao.pile to Pile(pile, Faces.UP, "Pile", PileLayout.HEAP)),
    )

    override fun table(state: MaoState) = state.table

    override fun notice(state: MaoState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: MaoState, seat: Seat): List<Fact> = with(state) {
        listOfNotNull(Fact(ORDER).takeIf { inOrder }, Fact("Dealer", seats = setOf(dealer))) +
            wins.filterValues { it > 0 }.facts("Rounds won") +
            said.map { Fact("“${it.notice.text}”", seats = setOfNotNull(it.notice.seat)) }
    }

    /** Only its maker is asked what the rule is to be. */
    override fun view(state: MaoState, seat: Seat): TableView = super.view(state, seat).run { if (state.stage == Stage.MAKING && seat == state.dealer) copy(ask = state.asked) else this }

    /** Every card, every word and the draw, for every seat at every moment, so that what may be done tells nothing of the rules. */
    override fun choices(state: MaoState, seat: Seat): List<Choice<MaoState>> = with(state) {
        val features = listOf(chat.then { if (inOrder || ticks < talkUntil) this else penalized(seat, "Talking") }, guide.then { penalized(seat, "Asking about the rules") })
        // What is said answers whether a point of order is on, which changes what it does, and nothing else, so that one may follow another at once
        val spoken = phrases.map { phrase -> Move.Say(phrase).then(inOrder) { saying(seat, phrase) } }

        when {
            stage == Stage.OVER -> emptyList()
            stage == Stage.MAKING -> (if (seat == dealer) making() else emptyList()) + features
            // Nothing is played while a seat that has gone out waits for the last of what it had to say
            out != null -> spoken + features
            else -> table[hand(seat)].indices.map { at -> Move.Play(hand(seat), listOf(at), pile).then(prompt(seat)) { playing(seat, at) } } + spoken + draw.then(prompt(seat)) { drawing(seat) } + features
        }
    }

    /** Nobody is told whose turn it is, which is for its players to know. */
    override fun waitingOn(state: MaoState, able: Set<Seat>) = if (state.stage == Stage.MAKING) setOf(state.dealer) else emptySet()

    override fun isStudied(state: MaoState) = true

    /** Whoever touches a card first has touched it, wherever they are. */
    override fun isContested(state: MaoState) = false

    /** A card that should not have been played stays in its player's hand. */
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play

    /** The tick of the clock that everyone plays by, the end of which nobody is shown. */
    override fun timer(state: MaoState) = if (state.stage == Stage.PLAY) 1.seconds else null

    override fun showsTimer(state: MaoState) = false

    /** Only a tick at which a word comes due, talk stops, or a turn is delayed too long, which what is said or played just before it beats. */
    override fun isDeadline(state: MaoState) = with(state) { !inOrder && (ticks + 1).let { next -> due.any { it.until <= next } || next == talkUntil || next >= turnSince + if (out == null) DELAY else WINDOW } }

    override fun timeUp(state: MaoState): MaoState {
        if (state.inOrder) return state

        val now = state.ticks + 1
        val ticked = state.copy(ticks = now, said = state.said.filter { it.until > now })
        val late = ticked.due.filter { it.until <= now }
        // Every word that is late at once, so that none is said after it was due. Thanks not given call for no more thanks, or a seat gone quiet would pay for ever
        val unsaid = late.fold(ticked.copy(due = ticked.due - late.toSet())) { state, due -> state.penalized(due.seat, due.failure, thanks = due.phrase != THANKS) }

        return with(unsaid) {
            val gone = out

            when {
                gone != null -> if (ticks >= turnSince + WINDOW && due.none { it.seat == gone }) won(gone) else this
                ticks >= turnSince + DELAY -> penalized(turn, "Delay of game").passed(turn)
                else -> this
            }
        }
    }

    override fun outcome(state: MaoState): Outcome? = with(state) {
        if (stage != Stage.OVER) null else placedByHighest(everyone.size, Tiebreaker("fewest cards left") { -table[hand(it)].size }) { wins.getValue(setOf(it)) }
    }

    override val stats: Stats<MaoState> = Stats(
        sum("Penalties") { penalties(it) },
        rounds = Rounds("round", label = "Rounds won", points = MaoState::wins) { starts { it.stage != Stage.PLAY } },
    )

    /**
     * The cards that [seat] was given as penalties by this, or came to owe between rounds: all that it gained, but by a draw in turn, and
     * what a card played by the rules makes the next seat draw. A penalty with no card left anywhere to give goes uncounted.
     */
    private fun Change<MaoState>.penalties(seat: Seat): Int {
        val mover = this.seat
        val byTheRules = when (move) {
            is Move.Play -> added { it.table[hand(checkNotNull(mover))].size } < 0
            draw -> mover == before.turn && !before.inOrder
            else -> false
        }

        return when {
            before.stage != Stage.PLAY -> added { it.owed[seat.index] }.coerceAtLeast(0)
            byTheRules -> 0
            else -> added { it.table[hand(seat)].size }.coerceAtLeast(0)
        }
    }

    private fun MaoState.after(seat: Seat, steps: Int = 1) = seat.after(everyone.size, clockwise, steps)

    /** With the turn of the seat [steps] on from [seat], from now. */
    private fun MaoState.passed(seat: Seat, steps: Int = 1) = copy(turn = after(seat, steps), turnSince = ticks)

    /** What a card or the draw answers: what lies on the pile, by how many, the hand it comes from, and whether a point of order is on. */
    private fun MaoState.prompt(seat: Seat) = Triple(table[pile].size, table[hand(seat)], inOrder)

    /** Every card gathered and dealt again [by] the winner of the round, or by any seat for the first, with any cards owed on top. */
    private fun MaoState.dealt(by: Seat?): MaoState {
        val random = Random(seed)
        val dealer = by ?: everyone.random(random)
        // The card turned up comes before any that are owed, which may be all that is left
        val dealt = table.gathered(deck).shuffle(deck, random).dealt(deck, everyone.map(::hand), DEALT).moveTop(deck, 1, pile)
        val paid = everyone.fold(dealt) { table, seat -> table.moveTop(deck, minOf(owed[seat.index], table[deck].size), hand(seat)) }

        return MaoState(paid, rules, random.nextLong(), dealer, turn = dealer, wins = wins, owed = everyone.map { 0 }, made = made, ticks = ticks, notice = Notice("deals", dealer)).passed(dealer)
    }

    /** With [count] cards from the deck in [seat]'s hand, once all of the pile but its top card is shuffled into the deck if that runs out, or as many as there are. */
    private fun MaoState.drawn(seat: Seat, count: Int = 1) = table.drawn(count, deck, pile, hand(seat), seed).let { (table, seed) -> copy(table = table, seed = seed) }

    private fun MaoState.playing(seat: Seat, at: Int): MaoState {
        val card = table[hand(seat)][at]

        // A card that goes back was seen first
        return when {
            inOrder -> penalized(seat, TOUCHING)
            seat != turn -> penalized(seat, OUT_OF_TURN, shown = card)
            !fits(card) -> penalized(seat, "Bad card", shown = card)
            else -> played(seat, at, card)
        }
    }

    private fun MaoState.drawing(seat: Seat): MaoState = when {
        inOrder -> penalized(seat, TOUCHING)
        seat != turn -> penalized(seat, OUT_OF_TURN)
        else -> stocked(seat).drawn(seat).passed(seat)
    }

    /**
     * With a fresh deck once the table is stuck, as a group adds one: [seat] in turn again finds no card to draw, with none played since it last did, so that
     * a round ends even with a seat away that soaks up every card. Any sooner, a fresh deck would feed penalties and cards that make the next seat draw
     * until hands grew without end.
     */
    private fun MaoState.stocked(seat: Seat): MaoState {
        if (table[deck].isNotEmpty() || table[pile].size > 1) return copy(notice = null)
        if (dry != seat) return copy(dry = dry ?: seat, notice = null)

        val random = Random(seed)

        return copy(table = tableOf(everyone.map { table[hand(it)] }, pack().shuffled(random), table[pile]), seed = random.nextLong(), dry = null, notice = Notice("A fresh deck is shuffled in"))
    }

    /** [card] played by the rules, with what follows: what it calls for saying, whose turn it is next, and whatever the secret rules add. */
    private fun MaoState.played(seat: Seat, at: Int, card: Card): MaoState {
        val under = table[pile].lastOrNull()
        val ruled = made.filter { it.trigger.matches(card, under) }
        val thens = ruled.map { it.then } + listOfNotNull(Then.REVERSE.takeIf { card.rank == Rank.EIGHT }, Then.SKIP.takeIf { card.rank == Rank.ACE })
        val reversed = thens.count { it == Then.REVERSE } % 2 == 1
        val calls = listOfNotNull(
            (if (under?.rank == Rank.SEVEN) VERY_NICE else NICE).takeIf { card.rank == Rank.SEVEN },
            NAME.takeIf { card.suit == Suit.SPADES },
            MAO.takeIf { table[hand(seat)].size == 2 },
        ) + ruled.mapNotNull { it.phrase }
        val laid = copy(
            table = table.move(hand(seat), listOf(at), pile),
            clockwise = clockwise != reversed,
            wild = Then.WILD in thens,
            dry = null,
            due = due + calls.distinct().map { Due(seat, it, ticks + WINDOW, if (it == NAME) "${capitalized(card.rank.name)} of ${card.suit.name.lowercase()}" else it) },
            notice = null,
        )
        // With two, a reverse comes back around at once
        val next = if (Then.AGAIN in thens || reversed && everyone.size == 2) laid.copy(turnSince = ticks) else laid.passed(seat, 1 + thens.count { it == Then.SKIP })

        return next.drawn(laid.after(seat), thens.count { it == Then.DRAW })
    }

    /** [phrase] said by [seat]: what it had to say, or anything during a point of order, is nothing to penalize, but anything else is talking. */
    private fun MaoState.saying(seat: Seat, phrase: String): MaoState {
        val answered = due.firstOrNull { it.seat == seat && it.phrase == phrase }
        val heard = copy(said = said.filter { it.notice.seat != seat } + Said(Notice(answered?.words ?: phrase, seat), ticks + SHOWN))

        return when {
            phrase == END_ORDER && inOrder -> heard.copy(inOrder = false, talkUntil = ticks + WINDOW, notice = Notice("ends the point of order", seat))
            // One thanks covers every penalty, and is no remark just after one that called for none, as a failure to thank does
            answered != null || phrase == THANKS && ticks < (thanksUntil[seat] ?: 0) -> heard.copy(due = due.filterNot { it == answered || phrase == THANKS && it.seat == seat && it.phrase == THANKS })
            inOrder -> heard
            phrase == ORDER -> heard.copy(inOrder = true, notice = Notice("calls a point of order", seat))
            else -> heard.penalized(seat, "Talking")
        }
    }

    /**
     * With [seat] dealt a card for [offense], having [shown] a card that it played wrongly, which it then has to thank the table for where [thanks]
     * are called for, once for all it has yet to thank it for, and may in any case; or between rounds owing the card until the next deal. A seat that had gone out
     * is played to again, so the seat in turn has its time from then. Where there is no card left to give, there is nothing to thank anyone for.
     */
    private fun MaoState.penalized(seat: Seat, offense: String, shown: Card? = null, thanks: Boolean = true): MaoState {
        if (stage != Stage.PLAY) return copy(owed = owed.with(seat, owed[seat.index] + 1), notice = Notice("owes a card: $offense", seat, Sound.BUST))

        val given = drawn(seat).copy(notice = Notice(if (shown == null) "draws a card: $offense" else "plays the $shown: $offense", seat, Sound.BUST))
        if (given.table[hand(seat)].size == table[hand(seat)].size) return given
        val due = if (thanks) given.due.filterNot { it.seat == seat && it.phrase == THANKS } + Due(seat, THANKS, ticks + WINDOW) else given.due

        return given.copy(due = due, thanksUntil = thanksUntil + (seat to ticks + WINDOW), turnSince = if (out == seat) ticks else turnSince)
    }

    private fun MaoState.won(seat: Seat): MaoState {
        val won = copy(wins = wins.adding { if (seat in it) 1 else 0 }, dealer = seat, due = emptyList(), said = emptyList(), talkUntil = 0)

        return if (won.wins.getValue(setOf(seat)) >= rules[rounds]) won.copy(stage = Stage.OVER) else won.copy(stage = Stage.MAKING, notice = Notice("wins the round and is making a rule", seat, Sound.CHEER))
    }

    /** The next step of the winner's secret rule: which kind of card it is for, which of that, what follows and what is to be said. */
    private fun MaoState.making(): List<Choice<MaoState>> {
        val kind = draft.kind
        val trigger = draft.trigger

        return when {
            kind == null -> When.kinds.map { (word, which) -> Move.Say(word).then { copy(draft = Draft(word, which.values.singleOrNull())) } }
            trigger == null -> When.kinds.getValue(kind).map { (word, chosen) -> Move.Say(word).then { copy(draft = draft.copy(trigger = chosen)) } }
            !draft.says -> Then.entries.map { then -> Move.Say(then.word).then { if (then == Then.SAY) copy(draft = draft.copy(says = true)) else ruled(SecretRule(trigger, then)) } }
            else -> phrases.map { phrase -> Move.Say(phrase).then { ruled(SecretRule(trigger, Then.SAY, phrase)) } }
        }
    }

    private fun MaoState.ruled(rule: SecretRule) = copy(made = made + rule).dealt(dealer)

    private val MaoState.asked: String get() = when {
        draft.kind == null -> "Your secret rule: when the card played is…"
        draft.trigger == null -> "Which ${draft.kind?.substringAfter(' ')}?"
        !draft.says -> "Then…"
        else -> "Say what?"
    }

    private val Due.failure get() = if (phrase == NAME) "Failure to name the card" else "Failure to say “$phrase”"
}
