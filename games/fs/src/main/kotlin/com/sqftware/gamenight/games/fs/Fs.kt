package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.decksOption
import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Group
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

/** For the cards of [group] in the hand [from], another seat's or the dummy. */
@Serializable
data class Ask(val from: PileId, val group: Group) {
    val asked: Seat? get() = from.seat
}

/** What the seat whose turn it is has got to. */
@Serializable
sealed interface Step {
    /** It asks, and where there are several to ask, for a [group] it has settled on first. */
    @Serializable
    data class Asking(val group: Group? = null) : Step

    /** The seat it asked answers, which can call it only once, or for the dummy hand, the other player may call it before that does. */
    @Serializable
    data class Answering(val ask: Ask, val called: Boolean = false) : Step

    /** It was given the last so many cards of its hand, and takes that for all there were or calls it. */
    @Serializable
    data class Weighing(val ask: Ask, val given: Int) : Step

    /** It has fished [card], and says whether that is of the [group] it asked for. */
    @Serializable
    data class Telling(val group: Group, val card: Piece) : Step

    /** [seat] took the last of another's cards, and lays the so many [sets] of [group] that completed. Then the game is over. */
    @Serializable
    data class Closing(val seat: Seat, val group: Group, val sets: Int) : Step
}

/** What [seat] said of the [card] it fished: that it is of [group], or that it is not. */
@Serializable
data class Claim(val seat: Seat, val group: Group, val card: Piece, val caught: Boolean)

/** The [cards] that [seat] let the others glimpse as it drew them: the first to peek sees them, unless they are [hidden] by then. */
@Serializable
data class Exposed(val seat: Seat, val cards: List<Piece>, val hidden: Boolean = false, val seenBy: Seat? = null)

/** The [call] that [seat] has just made. */
@Serializable
data class Calling(val seat: Seat, val call: Move.Say)

/** What a call has [seat] do. */
@Serializable
sealed interface Due {
    val seat: Seat

    /** It gives [to] the cards at these [positions] of its hand. */
    @Serializable
    data class Giving(override val seat: Seat, val to: Seat, val positions: List<Int>) : Due

    @Serializable
    data class Drawing(override val seat: Seat, val count: Int) : Due
}

/** Cards of [group] that [seat] takes, of which it held so many [before]. */
@Serializable
data class Taking(val seat: Seat, val group: Group, val before: Int)

/** What a call has yet to come to: each of the [dues] in turn, and what comes of the cards that a seat is [taking] by it. */
@Serializable
data class Settling(val dues: List<Due>, val taking: Taking?)

@Serializable
data class FsState(
    val table: TableOf<Piece>,
    val players: Int,
    val turn: Seat,
    val step: Step,
    /** A call that everyone sees for a moment before what it comes to. */
    val calling: Calling?,
    /** What comes before the [step] goes on. */
    val settling: Settling?,
    /** The last word on a fished card, while it can be called. */
    val claim: Claim?,
    /** The cards that whoever draws them lets the others glimpse. */
    val slippery: Set<Piece>,
    val exposed: Exposed?,
    val lastAsks: Map<Seat, Ask>,
    /** The cards each seat was due once the deck had run out, at half a point each. */
    val undrawn: Map<Seat, Int>,
    val setsLaid: Int,
    /** How many cards of each seat's sets have gone back into the deck. */
    val returned: Map<Seat, Int>,
    val notice: Notice?,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
)

/**
 * FS: Go Fish with lies. A seat may ask for what it does not hold, keep back what it is asked for, and say what it likes of
 * the card it fishes. A lie that is called pays the caller, and the truth pays whoever told it.
 */
object Fs : DeckGame<FsState, Piece> {
    val properties = RuleOption.Switch("fs.properties", "Properties instead of cards", default = false)
    val setOption = RuleOption.Pick("fs.set", "Cards in a set", choices = listOf(2, 4), default = 4, onlyWith = { !it[properties] })
    val decks = decksOption("fs.decks").copy(before = Before.As(1))
    val fishingScores = RuleOption.Switch("fs.fishingScores", "Half a point to go fish with no deck", default = true)
    val hiding = RuleOption.Switch("fs.hiding", "Hide what you draw from the others", default = false)

    // So that two players never know all of each other's hand once the deck runs out
    val buriedCards = RuleOption.Pick(
        "fs.buried",
        "Buried cards",
        choices = listOf(NONE, PLAYERS_CHOOSE, RANDOM),
        default = NONE,
        words = mapOf(NONE to "Off", PLAYERS_CHOOSE to "Players choose", RANDOM to "Random"),
        most = mapOf(PLAYERS_CHOOSE to 2, RANDOM to 2),
    )

    // Each of these four keeps two players from a game with no end, in its own way, for their players to find the best
    val endsAfter = RuleOption.Pick("fs.endsAfter", "Ends after", choices = listOf(NONE, 3, 5, 10, 15), default = NONE, words = mapOf(NONE to "Empty hand", 3 to "3 sets", 5 to "5 sets", 10 to "10 sets", 15 to "15 sets"))
    val dummyHand = RuleOption.Pick("fs.dummy", "Dummy hand", choices = listOf(NONE, ONE), default = NONE, words = mapOf(NONE to "Off", ONE to "On"), most = mapOf(ONE to 2))
    val jokers = RuleOption.Switch("fs.jokers", "Jokers", default = false, onlyWith = { !it[properties] })
    val shortSets = RuleOption.Switch("fs.shortSets", "Short sets", default = false, onlyWith = { it[buriedCards] != NONE })

    override val name = "FS"
    override val overview = "Go Fish with lying. Say you don't have a card when you do, and hope that nobody calls you on it."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = FsState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 5
    override val options = listOf(properties, setOption, decks, fishingScores, hiding, buriedCards, shortSets, jokers, dummyHand, endsAfter)
    override val inPlay get() = recorded
    override val glimpse = MidGame(26, deal = 2)
    override val hasHands = true
    override val takesTurns = false

    internal const val PRIZE = 2
    internal const val BURIED = 2

    private const val NONE = 0
    internal const val ONE = 1
    internal const val PLAYERS_CHOOSE = 1
    internal const val RANDOM = 2

    // A word for each, so that a call which comes too late is never taken for a call of something else
    internal val callAsk = Move.Say("FS on the ask")
    internal val callAnswer = Move.Say("FS on the answer")
    internal val callDraw = Move.Say("FS on the draw")

    internal const val REST_BURIED = "The rest are buried"
    internal const val SWAP = "Swap for the joker"

    private val goFish = Move.Say("Go fish")
    private val keep = Move.Say("Keep")
    private val letItAnswer = Move.Say("Let it answer")

    override fun howToPlay(rules: Rules) = lessons(rules)

    fun hand(seat: Seat) = PileId("hand", seat)

    fun sets(seat: Seat) = PileId("laid", seat)

    /** What [seat] has buried, or with none, what was buried at random. */
    fun buried(seat: Seat? = null) = PileId("buried", seat)

    val deck = PileId("deck")

    /** Face down, for either of two players to ask, which never takes a turn. */
    val dummy = PileId("dummy")

    override fun start(players: Int, rules: Rules, seed: Long): FsState {
        val random = Random(seed)
        val pack = rules.pack
        val cards = rules.cards.shuffled(random)
        val each = pack.handSize(players) + if (rules[buriedCards] == PLAYERS_CHOOSE) BURIED else 0
        val slippery = cards.distinct().shuffled(random).take(if (rules[hiding]) pack.slippery else 0)
        val left = cards.drop(players * each)
        val asDummy = if (rules[dummyHand] == ONE) pack.handSize(players) else 0

        return deal(cards.chunked(each).take(players), left.drop(asDummy), rules, left.take(asDummy), random.nextLong()).copy(slippery = slippery.toSet())
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Piece>>, deck: List<Piece> = emptyList(), rules: Rules = Rules.DEFAULT, dummy: List<Piece> = emptyList(), seed: Long = 0): FsState {
        val everyone = seats(hands.size)
        val kind = rules.pack.kind
        // Heaped, so that every card of it shows once it is turned up
        val buriedPile = PileOf(emptyList<Piece>(), Faces.DOWN, "Buried", PileLayout.HEAP, kind = kind)
        val piles = buildMap {
            for (seat in everyone) {
                put(hand(seat), PileOf(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD, kind = kind))
                put(sets(seat), PileOf(emptyList<Piece>(), Faces.UP, "Laid", kind = kind))
                if (rules[buriedCards] == PLAYERS_CHOOSE) put(buried(seat), buriedPile)
            }
            put(Fs.deck, PileOf(deck, Faces.DOWN, "Deck", kind = kind))
            if (rules[buriedCards] == RANDOM) put(buried(), buriedPile)
            if (rules[dummyHand] == ONE) put(Fs.dummy, PileOf(dummy, Faces.DOWN, "Dummy", kind = kind))
        }

        return FsState(
            TableOf(piles), hands.size, everyone.first(), Step.Asking(), calling = null, settling = null, claim = null, slippery = emptySet(), exposed = null, lastAsks = emptyMap(), undrawn = emptyMap(),
            setsLaid = 0, returned = emptyMap(), notice = null, rules, seed,
        )
    }

    override fun table(state: FsState) = if (state.isOver) state.revealed else state.table

    /** Every card that nobody could play, face up for everyone once the game is over. */
    private val FsState.revealed get() = table.ids.filter { it != deck && table.faces(it) == Faces.DOWN }
        .fold(table) { shown, id -> if (id.seat == null) shown.turned(id, Faces.UP, PileLayout.ROW) else shown.turned(id, Faces.UP) }

    override fun notice(state: FsState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: state.toldOnly(seat) ?: state.notice

    /** Told what the others are while the seat to act is asked, or told what it drew. */
    override fun watched(state: FsState, alike: TableView): TableView = alike.copy(notice = outcome(state)?.lastWord() ?: state.notice)

    override fun facts(state: FsState, seat: Seat) = listOfNotNull(Fact("Sets", "${state.setsLaid} of ${state.rules[endsAfter]}").takeIf { state.setsGoBack }) + seats(state.players).flatMap { owner ->
        val sum = "${inPoints(state.laid(owner))} + ${inPoints(state.bonus(owner))} bonus"
        val seen = state.exposed?.takeIf { it.seat == owner && it.seenBy == seat }?.cards.orEmpty().filter { it in state.table[hand(owner)] }

        listOfNotNull(
            Fact("Points", inPoints(state.halves(owner)), setOf(owner)),
            Fact(sum, seats = setOf(owner)).takeIf { state.bonus(owner) > 0 },
            state.wilds(owner).values.distinct().takeIf { it.isNotEmpty() }?.let { wild -> Fact("Jokers for", wild.joinToString { it.plural }, setOf(owner)) },
        ) + seen.map { Fact("You saw", "$it", setOf(owner)) }
    }

    override fun choices(state: FsState, seat: Seat): List<Choice<FsState>> {
        if (state.isBurying) return state.burials(seat)
        // Whoever hid or peeked just before they saw the call has not lost that race by it
        if (state.calling != null) return listOfNotNull(state.hidingOrPeeking(seat))

        val ofTurn = if (seat == state.toAct) state.settling?.let { listOf(state.settles(it)) } ?: state.ofTurn() else emptyList()
        // To be made before anyone else does, and before it is too late to, but not while another call or a wrong word has yet to be paid for
        val call = state.claim?.takeIf { it.seat != seat && state.settling == null && state.step !is Step.Closing }?.let { callDraw.then(prompt = it) { call -> state.called(seat, call) } }

        return ofTurn + listOfNotNull(call, state.hidingOrPeeking(seat))
    }

    // Cards given or buried end face down, even for whoever moved them, where cards said to be all that are left go turns on cards nobody sees, and a joker comes back for the card swapped in
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.word !in setOf("Give", "Bury", REST_BURIED, SWAP)

    override fun onward(state: FsState): FsState? = with(state) { calling?.let { comingOf(it) } ?: buryingOne() ?: if (setsGoBack && !isOver) returningSets() ?: drawingAnew() else null }

    /** The cards buried at random go one at a time, for everyone to see that they do. */
    private fun FsState.buryingOne(): FsState? {
        val count = rules.pack.buried
        if (rules[buriedCards] != RANDOM || table[buried()].size == count) return null

        return copy(table = table.moveTop(deck, 1, buried()), notice = Notice("$count random cards are buried"))
    }

    /** What was just laid, once it has been seen, goes back into the deck. */
    private fun FsState.returningSets(): FsState? {
        val seat = seats(players).firstOrNull { table[sets(it)].isNotEmpty() } ?: return null
        val (shuffled, next) = table.moveAll(sets(seat), deck).shuffled(deck, seed)

        return copy(table = shuffled, returned = returned + (seat to laid(seat) / 2), seed = next)
    }

    /** Whoever has run out draws a new hand, but not while what they gave or kept back can be called. */
    private fun FsState.drawingAnew(): FsState? {
        if (settling != null || step is Step.Weighing || table[deck].isEmpty()) return null

        val seat = seats(players).firstOrNull { isOut(it) } ?: return null

        return copy(table = table.moveTop(deck, minOf(rules.pack.handSize(players), table[deck].size), hand(seat))).noting(Notice("ran out and draws a new hand", seat))
    }

    override fun pause(state: FsState) = if (state.buryingOne() != null) 400.milliseconds else 1200.milliseconds

    override fun canBeStopped(state: FsState) = state.calling != null

    override fun waitingOn(state: FsState, able: Set<Seat>) = when {
        state.isBurying -> able
        state.calling != null -> emptySet()
        else -> able intersect setOf(state.toAct)
    }

    override fun isStudied(state: FsState) = true

    override fun outcome(state: FsState): Outcome? = if (state.isOver) placedByHighest(state.players) { state.halves(it) } else null

    override val stats: Stats<FsState> = Stats(
        count("Sets laid") { seat -> added { it.table[sets(seat)].size } > 0 },
        count("Lies told") { seat -> this.seat == seat && isLie },
        count("Times caught") { seat -> call?.let { it.liar == seat && it.isRight } },
        count("FS called right") { seat -> this.seat == seat && call?.isRight == true },
        count("FS called wrong") { seat -> this.seat == seat && call?.isRight == false },
    )

    private val Change<FsState>.isLie: Boolean get() {
        val (was, now) = before.step to after.step

        return when {
            was !is Step.Answering && now is Step.Answering -> !before.holdsAny(now.ask.group)
            was is Step.Answering && now is Step.Weighing -> after.keptBackAny(now.ask)
            was is Step.Telling && now !is Step.Telling -> after.claim?.isLie == true
            else -> false
        }
    }

    /** That [liar] lied, as whoever calls it says. */
    private class Call(val liar: Seat?, val isRight: Boolean)

    private val Change<FsState>.call: Call? get() {
        val step = before.step

        return when {
            move == callDraw -> before.claim?.let { Call(it.seat, it.isLie) }
            move == callAsk && step is Step.Answering -> Call(before.turn, !before.holdsAny(step.ask.group))
            move == callAnswer && step is Step.Weighing -> Call(step.ask.asked, before.keptBackAny(step.ask))
            else -> null
        }
    }

    private val Claim.isLie get() = caught != (card.group == group)

    /** Whether the seat in turn has any of what it asks for. */
    private fun FsState.holdsAny(group: Group) = held(turn, group) > 0

    private fun FsState.keptBackAny(ask: Ask) = table[ask.from].positionsOf(ask.group).isNotEmpty()

    /** A seat that has just given its last cards may yet get them back. */
    private val FsState.isOver get() = settling == null && step !is Step.Weighing && step !is Step.Closing && (isRunOut || setsGoBack && setsLaid >= rules[endsAfter])

    /** Whether someone has run out for good, which nobody does while a new hand can be drawn. */
    private val FsState.isRunOut get() = seats(players).any { isOut(it) } && !(setsGoBack && (table[deck].isNotEmpty() || seats(players).any { table[sets(it)].isNotEmpty() }))

    /** Nobody can ask for a joker, so whoever has nothing else is as good as out of cards. */
    private fun FsState.isOut(seat: Seat) = table[hand(seat)].all { it.group == Rank.JOKER }

    private val FsState.setsGoBack get() = rules[endsAfter] != NONE

    private val FsState.toAct get() = settling?.dues?.first()?.seat ?: when (step) {
        is Step.Answering -> step.ask.asked ?: next
        is Step.Closing -> step.seat
        is Step.Asking, is Step.Weighing, is Step.Telling -> turn
    }

    /** Scores are counted in half points. */
    private fun FsState.halves(seat: Seat) = laid(seat) + bonus(seat)

    private fun FsState.laid(seat: Seat) = 2 * (table[sets(seat)].size + (returned[seat] ?: 0))

    private fun FsState.bonus(seat: Seat) = undrawn[seat] ?: 0

    private fun inPoints(halves: Int) = "${if (halves == 1) "" else halves / 2}${if (halves % 2 == 1) "½" else ""}"

    private fun FsState.ofTurn(): List<Choice<FsState>> = when (step) {
        is Step.Asking -> asks(step.group) + laysAny(turn)
        is Step.Answering -> answers(step)
        is Step.Weighing -> {
            val accepting = if (step.given > 0) listOf(keep) else listOfNotNull(Move.Flip(deck, hand(turn)).takeIf { table[deck].isNotEmpty() }, goFish)

            listOfNotNull(callAnswer.then { called(turn, it) }.takeIf { step.ask.asked != null }) + accepting.map { it.then { accepted(step) } }
        }
        is Step.Telling -> {
            // A caller wins a card that was denied, so it must still be in the hand
            val deniable = step.card.group != step.group || step.card in table[hand(turn)]
            val claim = Move.Say("I drew ${step.group.counted(1)}").then { told(step, caught = true) }
            val denial = Move.Say("I didn't").then { told(step, caught = false) }

            laysAny(turn) + listOfNotNull(claim, denial.takeIf { deniable })
        }
        is Step.Closing -> lays(step.seat, listOf(step.group))
    }

    /** Whether [seat] has yet to bury its cards, which every seat does at once before anyone asks. */
    private fun FsState.buries(seat: Seat) = rules[buriedCards] == PLAYERS_CHOOSE && table[buried(seat)].isEmpty()

    private val FsState.isBurying get() = seats(players).any { buries(it) }

    private fun FsState.burials(seat: Seat): List<Choice<FsState>> =
        if (!buries(seat)) emptyList() else table[hand(seat)].indices.toList().choose(BURIED).map { Move.Play(hand(seat), it, buried(seat), word = "Bury").then { bury -> copy(table = table.move(bury.from, bury.positions, bury.to)) } }

    /** What [seat] races the others to do about the last draw: its own, to hide it, or another's, to peek at it. Nobody else can tell that it is hidden. */
    private fun FsState.hidingOrPeeking(seat: Seat): Choice<FsState>? {
        val drawn = exposed?.takeIf { drawn -> drawn.seenBy == null && step !is Step.Closing && drawn.cards.any { it in table[hand(drawn.seat)] } } ?: return null
        // Another word for the two that a call wins, so that a peek at the one fished before them is never taken for a peek at those
        val it = if (drawn.cards.size == 1) "it" else "them"

        return when {
            seat != drawn.seat -> Move.Say("Peek at $it").then(prompt = drawn.cards) { peeked(drawn, by = seat) }
            drawn.hidden -> null
            else -> Move.Say("Hide $it").then(prompt = drawn.cards) { copy(exposed = drawn.copy(hidden = true)) }
        }
    }

    private fun FsState.peeked(drawn: Exposed, by: Seat): FsState {
        if (!drawn.hidden) {
            return copy(exposed = drawn.copy(seenBy = by)).noting(Notice("peeks at what was drawn", by))
        }

        val paid = "hid it in time and ${if (table[deck].isEmpty()) "scores half a point" else "draws one"}"
        // What the same seat said of the draw stays on show while it can be called
        val said = if (claim == null || calling != null) paid else "${notice?.text}, $paid"

        return drawing(drawn.seat, 1).copy(exposed = null, notice = if (step is Step.Answering) notice else Notice(said, drawn.seat))
    }

    /** All that is left of the last draw once it is too late to peek. */
    private val FsState.seen get() = exposed?.takeIf { it.seenBy != null }

    /** An ask stays on show until it is answered, and what was said of a draw while it can be called. */
    private fun FsState.noting(notice: Notice) = if (claim != null || step is Step.Answering) this else copy(notice = notice)

    private fun List<Piece>.positionsOf(group: Group) = indices.filter { this[it].group == group }

    private fun FsState.asks(settled: Group?): List<Choice<FsState>> {
        val asks = askable.flatMap { from -> rules.pack.groups.map { Ask(from, it) } } - setOfNotNull(lastAsks[turn])
        val others = asks.map { it.group }.distinct() - setOfNotNull(settled)

        return asks.filter { it.group == settled }.map { ask -> Move.Take(ask.from, hand(turn), "Ask the dummy".takeIf { ask.from == dummy }).then { asking(ask) } } +
            others.map { group -> Move.Say(group.plural).then { settlingOn(group) } }
    }

    /** Everyone else's hand, and the dummy's while it has cards. */
    private val FsState.askable get() = (seats(players) - turn).map(::hand) + listOf(dummy).filter { it in table.ids && table[it].isNotEmpty() }

    private fun FsState.answers(step: Step.Answering): List<Choice<FsState>> {
        val from = step.ask.from
        val held = table[from].positionsOf(step.ask.group)
        val tooLateToCall = copy(claim = null)

        val call = callAsk.then { tooLateToCall.called(toAct, it) }
        // It never lies, so the other player can only let it answer
        if (from == dummy) return listOfNotNull(call.takeIf { !step.called }, letItAnswer.then { tooLateToCall.answered(step.ask, held) })

        val give = Move.Play(from, held, hand(turn), held.size, "Give").then { tooLateToCall.answered(step.ask, it.positions) }
        val refuse = goFish.then { tooLateToCall.answered(step.ask, emptyList()) }

        return listOfNotNull(give.takeIf { held.isNotEmpty() }, call.takeIf { !step.called }, refuse)
    }

    private fun FsState.lays(seat: Seat, of: List<Group> = rules.pack.groups): List<Choice<FsState>> =
        of.flatMap { setsOf(seat, it) }.map { set -> Move.Play(hand(seat), set, sets(seat), word = "Lay down").then { laying(seat, set) } }

    /** Where every set of [group] that [seat] could lay down lies in its hand: jokers for any of it, but for one card. */
    private fun FsState.setsOf(seat: Seat, group: Group): List<List<Int>> {
        val size = rules.pack.setSize(group)
        val (real, wild) = listOf(group, Rank.JOKER).map { table[hand(seat)].positionsOf(it) }

        return (maxOf(1, size - wild.size)..size).flatMap { count -> real.choose(count).flatMap { cards -> wild.choose(size - count).map { (cards + it).sorted() } } }
    }

    /** What each joker in [seat]'s laid sets stands for, by its position: the real card of its set that it lies under. */
    private fun FsState.wilds(seat: Seat): Map<Int, Group> {
        val laid = table[sets(seat)]

        return laid.positionsOf(Rank.JOKER).associateWith { at -> laid.drop(at).first { it.group != Rank.JOKER }.group }
    }

    /** All that [seat] could lay or swap in on its turn. */
    private fun FsState.laysAny(seat: Seat) = lays(seat) + claims(seat) + swaps(seat)

    /** The real card for a joker in anyone's laid set, which [seat] takes, but not from one about to go back into the deck. */
    private fun FsState.swaps(seat: Seat): List<Choice<FsState>> {
        if (setsGoBack) return emptyList()

        return seats(players).flatMap { owner ->
            wilds(owner).entries.distinctBy { it.value }.flatMap { (at, group) ->
                table[hand(seat)].positionsOf(group).map { card -> Move.Play(hand(seat), listOf(card), sets(owner), word = SWAP).then { swapping(seat, card, owner, at) } }
            }
        }
    }

    private fun FsState.swapping(seat: Seat, card: Int, owner: Seat, at: Int) =
        copy(table = table.swap(Move.Swap(hand(seat), card, sets(owner), at))).noting(Notice("swaps in ${table[hand(seat)][card]} for a joker", seat))

    /** All that [seat] holds of a group short of a set, for its word that the rest are buried: only buried cards leave a set short for good. One that a joker stands for is swapped in instead. */
    private fun FsState.claims(seat: Seat): List<Choice<FsState>> {
        if (rules[buriedCards] == NONE || !rules[shortSets]) return emptyList()

        return (rules.pack.groups - seats(players).flatMap { wilds(it).values }.toSet()).mapNotNull { group -> table[hand(seat)].positionsOf(group).takeIf { it.size in 1 until rules.pack.setSize(group) } }
            .map { positions -> Move.Play(hand(seat), positions, sets(seat), word = REST_BURIED).then { claiming(seat, positions) } }
    }

    /** Right, the cards are laid as a set, and wrong, [seat] gives them to the other of the two players. */
    private fun FsState.claiming(seat: Seat, positions: List<Int>): FsState {
        val group = table[hand(seat)][positions.first()].group
        val before = held(next, group)
        val hidden = table[deck] + if (dummy in table.ids) table[dummy] else emptyList()

        if (before == 0 && hidden.none { it.group == group }) return laying(seat, positions, "lays down ${group.counted(positions.size)}: the rest are buried")

        return noting(Notice("was wrong that the other ${group.plural} are buried", seat)).settling(listOf(Due.Giving(seat, next, positions)), Taking(next, group, before))
    }

    private fun FsState.laying(seat: Seat, set: List<Int>, said: String? = null): FsState {
        val cards = table[hand(seat)]
        val (wild, real) = set.partition { cards[it].group == Rank.JOKER }
        // Nobody is to know a card again that comes back from the deck
        val known = exposed?.copy(cards = exposed.cards - set.map { cards[it] }.toSet())
        val laid = copy(table = table.move(hand(seat), wild + real, sets(seat)), exposed = known, setsLaid = setsLaid + 1)
        val next = if (step is Step.Closing) step.copy(sets = step.sets - 1).takeIf { it.sets > 0 && laid.setsOf(seat, it.group).isNotEmpty() } ?: Step.Asking() else step

        return laid.copy(step = next).noting(Notice(said ?: "lays down a set of ${cards[real.first()].group.plural}", seat))
    }

    /** Once its seat has the cards. */
    private fun FsState.taken(taking: Taking): FsState {
        val (seat, group, before) = taking
        val completed = setsIn(seat, group, held(seat, group)) - setsIn(seat, group, before)

        return if (isRunOut && completed > 0) copy(step = Step.Closing(seat, group, completed)) else this
    }

    /** How many sets so many [real] cards of [group] make with the jokers that [seat] holds. */
    private fun FsState.setsIn(seat: Seat, group: Group, real: Int) = minOf(real, (real + held(seat, Rank.JOKER)) / rules.pack.setSize(group))

    /** What [seat] alone is told, of its own part in the turn. */
    private fun FsState.toldOnly(seat: Seat): Notice? = when {
        isBurying -> Notice("Bury $BURIED of your cards").takeIf { buries(seat) }
        seat != toAct || calling != null || settling != null -> null
        step is Step.Asking && step.group != null -> Notice("Tap the player${if (dummy in table.ids) " or the dummy hand" else ""} to ask for ${step.group.plural}")
        step is Step.Answering && !step.called -> askSaid(step.ask, "you".takeIf { step.ask.asked != null })
        step is Step.Telling -> Notice("drew ${step.card}${if (step.card in seen?.cards.orEmpty()) ", and someone peeked" else ""}", turn)
        step is Step.Closing -> Notice("Lay down your ${step.group.plural}${if (setsGoBack) "" else " to end the game"}")
        else -> null
    }

    private fun FsState.settlingOn(group: Group) = if (askable.size > 1) copy(step = Step.Asking(group)) else asking(Ask(askable.single(), group))

    /** What is said of an [ask] of [whom], or else of the dummy hand. */
    private fun FsState.askSaid(ask: Ask, whom: String?) = Notice("asks ${whom ?: "the dummy hand"} for ${ask.group.plural}", turn)

    /** A seat that goes again cannot outrun a call by asking fast: its draw can be called until it is answered. */
    private fun FsState.asking(ask: Ask): FsState {
        val callable = claim?.takeIf { it.seat == turn }

        return copy(claim = callable, exposed = seen, step = Step.Answering(ask), lastAsks = lastAsks + (turn to ask), notice = askSaid(ask, ask.asked?.named))
    }

    private fun FsState.answered(ask: Ask, positions: List<Int>): FsState {
        val does = if (positions.isEmpty()) "has ${ask.group.counted(0)}: go fish!" else "gives ${ask.group.counted(positions.size)}"
        val said = if (ask.from == dummy) "The dummy hand $does" else does

        // Whoever saw one of its cards is not to know whether that is among those it gives
        val remembered = seen?.takeIf { positions.isEmpty() || it.seat != ask.asked }

        return copy(table = table.move(ask.from, positions, hand(turn)), exposed = remembered, step = Step.Weighing(ask, positions.size), notice = Notice(said, ask.asked))
    }

    private fun FsState.accepted(step: Step.Weighing): FsState = when {
        step.given > 0 -> turnTo(turn).taken(Taking(turn, step.ask.group, before = held(turn, step.ask.group) - step.given))
        table[deck].isNotEmpty() -> drawing(turn, 1).copy(step = Step.Telling(step.ask.group, table[deck].last()), notice = Notice("goes fishing", turn))
        else -> drawing(turn, if (rules[fishingScores]) 1 else 0).copy(notice = Notice("has no deck to fish in", turn)).turnTo(next)
    }

    private fun FsState.told(step: Step.Telling, caught: Boolean): FsState {
        val said = "says they ${if (caught) "drew" else "didn't draw"} ${step.group.counted(1)}"

        return copy(claim = Claim(turn, step.group, step.card, caught), notice = Notice(said, turn)).turnTo(if (caught) turn else next)
    }

    private fun FsState.called(seat: Seat, call: Move.Say) = copy(calling = Calling(seat, call), notice = Notice("calls ${call.word}", seat))

    private fun FsState.comingOf(made: Calling): FsState = with(copy(calling = null)) {
        when {
            made.call == callDraw -> drawCalled(caller = made.seat)
            step is Step.Answering -> askCalled(step)
            else -> answerCalled(step as Step.Weighing)
        }
    }

    private fun FsState.askCalled(step: Step.Answering): FsState {
        val group = step.ask.group
        val caller = toAct

        return if (holdsAny(group)) {
            copy(step = step.copy(called = true), notice = Notice("does have ${group.plural}, ${prize()} and still asks for them", turn)).settling(listOf(Due.Drawing(turn, PRIZE)))
        } else {
            copy(notice = Notice("is right to call FS on ${group.plural} and ${prize()}", caller)).turnTo(next).settling(listOf(Due.Drawing(caller, PRIZE)))
        }
    }

    private fun FsState.answerCalled(step: Step.Weighing): FsState {
        val group = step.ask.group
        val asked = checkNotNull(step.ask.asked)
        val kept = table[hand(asked)].positionsOf(group)

        return if (kept.isEmpty()) {
            val back = Due.Giving(turn, asked, table[hand(turn)].indices.toList().takeLast(step.given)).takeIf { step.given > 0 }

            copy(notice = Notice("kept back no ${group.plural} and ${prize()}", asked)).turnTo(next).settling(listOfNotNull(back, Due.Drawing(asked, PRIZE)))
        } else {
            copy(notice = Notice("is caught keeping back ${group.counted(kept.size)}", asked)).turnTo(turn)
                .settling(listOf(Due.Giving(asked, turn, kept), Due.Drawing(turn, kept.size)), Taking(turn, group, before = held(turn, group) - step.given))
        }
    }

    private fun FsState.drawCalled(caller: Seat): FsState {
        val claim = checkNotNull(claim)
        val (seat, group, card, caught) = claim
        val called = copy(claim = null)

        return when {
            !claim.isLie -> called.copy(notice = Notice("told the truth and ${prize()}", seat)).settling(listOf(Due.Drawing(seat, PRIZE)))
            caught -> called.copy(notice = Notice("is caught: it wasn't ${group.counted(1)}", seat)).turnTo(next).settling(listOf(Due.Drawing(caller, PRIZE)))
            else -> called.copy(notice = Notice("is caught and loses $card", seat))
                .settling(listOf(Due.Giving(seat, caller, listOf(table[hand(seat)].indexOf(card)))), Taking(caller, group, before = held(caller, group)))
        }
    }

    /** With these [dues] to be done, but for a draw once there is no deck, whose points come by themselves. */
    private fun FsState.settling(dues: List<Due>, taking: Taking? = null): FsState {
        val due = dues.firstOrNull()

        return when {
            due == null -> copy(settling = null).run { if (taking == null) this else taken(taking) }
            due is Due.Drawing && table[deck].isEmpty() -> drawing(due.seat, due.count).settling(dues.drop(1), taking)
            else -> copy(settling = Settling(dues, taking))
        }
    }

    private fun FsState.settles(settling: Settling): Choice<FsState> {
        val (dues, taking) = settling
        val left = dues.drop(1)

        return when (val due = dues.first()) {
            is Due.Giving -> {
                val cards = table[hand(due.seat)][due.positions.first()].group.counted(due.positions.size)

                Move.Say("Give $cards").then { copy(table = table.move(hand(due.seat), due.positions, hand(due.to))).settling(left, taking) }
            }
            is Due.Drawing -> Move.Say("Draw ${Count(due.count, "card", "cards")}", at = listOf(deck)).then { drawing(due.seat, due.count).settling(left, taking) }
        }
    }

    private fun FsState.drawing(seat: Seat, count: Int): FsState {
        val drawn = table[deck].takeLast(count)
        val glimpsed = drawn.filter { it in slippery }
        val shown = if (glimpsed.isEmpty()) seen else Exposed(seat, glimpsed)

        return copy(table = table.moveTop(deck, drawn.size, hand(seat)), exposed = shown, undrawn = undrawn + (seat to bonus(seat) + count - drawn.size))
    }

    /** What a seat is about to do that is paid for a call. */
    private fun FsState.prize() = if (table[deck].isEmpty()) "scores a point" else "draws two"

    private fun FsState.held(seat: Seat, group: Group) = table[hand(seat)].positionsOf(group).size

    private fun FsState.turnTo(seat: Seat) = copy(turn = seat, step = Step.Asking())

    private val FsState.next get() = seats(players).inTurnAfter(turn).first()
}
