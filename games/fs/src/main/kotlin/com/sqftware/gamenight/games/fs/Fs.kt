package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Group
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

data class Ask(val asked: Seat, val group: Group)

/** What the seat whose turn it is has got to. */
sealed interface Step {
    /** It asks, and where there are several to ask, for a [group] it has settled on first. */
    data class Asking(val group: Group? = null) : Step

    /** The seat it asked answers, which can call it only once. */
    data class Answering(val ask: Ask, val called: Boolean = false) : Step

    /** It was given the last so many cards of its hand, and takes that for all there were or calls it. */
    data class Weighing(val ask: Ask, val given: Int) : Step

    /** It has fished [card], and says whether that is of the [group] it asked for. */
    data class Telling(val group: Group, val card: Piece) : Step

    /** [seat] took the last of another's cards, and lays the so many [sets] of [group] that completed. Then the game is over. */
    data class Closing(val seat: Seat, val group: Group, val sets: Int) : Step
}

/** What [seat] said of the [card] it fished: that it is of [group], or that it is not. */
data class Claim(val seat: Seat, val group: Group, val card: Piece, val caught: Boolean)

/** The [cards] that [seat] let the others glimpse as it drew them: the first to peek sees them, unless they are [hidden] by then. */
data class Exposed(val seat: Seat, val cards: List<Piece>, val hidden: Boolean = false, val seenBy: Seat? = null)

/** What a call has [seat] do. */
sealed interface Due {
    val seat: Seat

    /** It gives [to] the cards at these [positions] of its hand. */
    data class Giving(override val seat: Seat, val to: Seat, val positions: List<Int>) : Due

    data class Drawing(override val seat: Seat, val count: Int) : Due
}

/** Cards of [group] that [seat] takes, of which it held so many [before]. */
data class Taking(val seat: Seat, val group: Group, val before: Int)

/** What a call has yet to come to: each of the [dues] in turn, and what comes of the cards that a seat is [taking] by it. */
data class Settling(val dues: List<Due>, val taking: Taking?)

data class FsState(
    val table: TableOf<Piece>,
    val players: Int,
    val turn: Seat,
    val step: Step,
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
    val notice: Notice?,
    val rules: Rules,
)

/**
 * FS: Go Fish with lies. A seat may ask for what it does not hold, keep back what it is asked for, and say what it likes of
 * the card it fishes. A lie that is called pays the caller, and the truth pays whoever told it.
 */
object Fs : DeckGame<FsState, Piece> {
    val properties = RuleOption.Switch("fs.properties", "Properties instead of cards", default = false)
    val setOption = RuleOption.Pick("fs.set", "Cards in a set", choices = listOf(2, 4), default = 4, onlyWith = Chosen(properties) { !it })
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

    override val name = "FS"
    override val players = 2..5
    override val options = listOf(properties, setOption, fishingScores, hiding, buriedCards)
    override val inPlay = MidGame(50)
    override val hasHands = true
    override val takesTurns = false
    // The seat to act is told what it drew or is asked in place of the table's word, so a watcher's word would go blank once the others move on
    override val isWatched = false

    private const val PRIZE = 2
    private const val BURIED = 2

    private const val NONE = 0
    internal const val PLAYERS_CHOOSE = 1
    internal const val RANDOM = 2

    // A word for each, so that a call which comes too late is never taken for a call of something else
    private val callAsk = Move.Say("FS on the ask")
    private val callAnswer = Move.Say("FS on the answer")
    private val callDraw = Move.Say("FS on the draw")

    private val goFish = Move.Say("Go fish")
    private val keep = Move.Say("Keep")

    override fun howToPlay(rules: Rules): List<Lesson> {
        val pack = rules.pack
        val group = pack.group

        return paragraphs(
            "It's Go Fish, but you can lie. Score the most points by collecting sets: a set is ${pack.set}, and each card in it is a point. " +
                "At any time on your turn, even just after you go fish, you can lay a set down: pick its cards, then tap Lay down or your laid pile.",
            when (rules[buriedCards]) {
                PLAYERS_CHOOSE -> "With two players, you're dealt $BURIED extra cards. Before anyone asks, bury $BURIED of your cards face down: pick them, then tap Bury. " +
                    "Nobody sees what was buried, even their own, until the game is over, so a set may never be complete."
                RANDOM -> "With two players, ${pack.buried} random cards from the deck are buried face down before anyone asks. Nobody sees them until the game is over, so a set may never be complete."
                else -> null
            },
            "On your turn, ask another player for a $group, even one you don't have: choose the $group, then tap the player. You can't ask the same player for the same $group twice in a row.",
            "If you're asked, give all, some or none of your cards of that $group. Or call FS if you think they have none themselves. " +
                "If you're right, you draw two cards and their turn is over. If you're wrong, they draw two and you still have to answer.",
            "If you think you weren't given everything, call FS. If you're right, you get the rest, draw a card for each one, and go again. " +
                "If you're wrong, you give back what you got, they draw two cards, and your turn is over.",
            "If you were given any cards, you go again. If not, go fish: draw a card, then say whether it's what you asked for. If you say it is, you go again.",
            "Anyone else can call FS on that until the next player asks or, if you go again, until you're answered. If you said it was and it wasn't, the caller draws two cards and your turn is over. " +
                "If you said it wasn't and it was, the caller takes it. If you told the truth, you draw two.",
            "${pack.glimpse}, hide it before anyone peeks, or the first who does sees it. If someone peeks after you've hidden it, you draw another card.".takeIf { rules[hiding] },
            "Once the deck runs out, each card you would have drawn is half a bonus point instead${if (rules[fishingScores]) "" else ", except when you go fish"}. " +
                "The game is over when any player's hand is empty. Any set you haven't laid down scores nothing, except one you complete by taking a player's last card: you lay that down first.",
        )
    }

    fun hand(seat: Seat) = PileId("hand", seat)

    fun sets(seat: Seat) = PileId("laid", seat)

    /** What [seat] has buried, or with none, what was buried at random. */
    fun buried(seat: Seat? = null) = PileId("buried", seat)

    val deck = PileId("deck")

    override fun start(players: Int, rules: Rules, seed: Long): FsState {
        val random = Random(seed)
        val played = rules.fitted(options, players)
        val pack = played.pack
        val cards = pack.cards.shuffled(random)
        val each = pack.handSize(players) + if (played[buriedCards] == PLAYERS_CHOOSE) BURIED else 0
        val slippery = cards.shuffled(random).take(if (played[hiding]) pack.slippery else 0)

        return deal(cards.chunked(each).take(players), cards.drop(players * each), played).copy(slippery = slippery.toSet())
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Piece>>, deck: List<Piece> = emptyList(), rules: Rules = Rules.DEFAULT): FsState {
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
        }

        return FsState(TableOf(piles), hands.size, everyone.first(), Step.Asking(), settling = null, claim = null, slippery = emptySet(), exposed = null, lastAsks = emptyMap(), undrawn = emptyMap(), notice = null, rules)
    }

    override fun table(state: FsState) = if (state.isOver) state.revealed else state.table

    /** Every card that nobody could play, face up for everyone once the game is over. */
    private val FsState.revealed get() = when (rules[buriedCards]) {
        PLAYERS_CHOOSE -> seats(players).fold(table) { table, seat -> table.turned(buried(seat), Faces.UP) }
        RANDOM -> table.turned(buried(), Faces.UP, PileLayout.ROW)
        else -> table
    }

    override fun notice(state: FsState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: state.toldOnly(seat) ?: state.notice

    override fun facts(state: FsState, seat: Seat) = seats(state.players).flatMap { owner ->
        val sum = "${inPoints(state.laid(owner))} + ${inPoints(state.bonus(owner))} bonus"
        val seen = state.exposed?.takeIf { it.seat == owner && it.seenBy == seat }?.cards.orEmpty().filter { it in state.table[hand(owner)] }

        listOfNotNull(
            Fact("Points", inPoints(state.halves(owner)), setOf(owner)),
            Fact(sum, seats = setOf(owner)).takeIf { state.bonus(owner) > 0 },
        ) + seen.map { Fact("You saw", "$it", setOf(owner)) }
    }

    override fun choices(state: FsState, seat: Seat): List<Choice<FsState>> {
        if (state.isBurying) return state.burials(seat)

        val ofTurn = if (seat == state.toAct) state.settling?.let { listOf(state.settles(it)) } ?: state.ofTurn() else emptyList()
        // To be made before anyone else does, and before it is too late to
        val call = state.claim?.takeIf { it.seat != seat }?.let { callDraw.then(prompt = it) { state.drawCalled(caller = seat) } }

        return ofTurn + listOfNotNull(call, state.hidingOrPeeking(seat))
    }

    // Cards given or buried end face down, even for whoever moved them
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.word !in setOf("Give", "Bury")

    /** The cards buried at random go one at a time, for everyone to see that they do. */
    override fun onward(state: FsState): FsState? = with(state) {
        val count = rules.pack.buried
        if (rules[buriedCards] != RANDOM || table[buried()].size == count) return null

        copy(table = table.moveTop(deck, 1, buried()), notice = Notice("$count random cards are buried"))
    }

    override fun pause(state: FsState) = 400.milliseconds

    override fun waitingOn(state: FsState, able: Set<Seat>) = if (state.isBurying) able else able intersect setOf(state.toAct)

    override fun outcome(state: FsState): Outcome? = if (state.isOver) placedByHighest(state.players) { state.halves(it) } else null

    override val stats: Stats<FsState> = Stats(
        count("Sets laid") { seat -> (moveOf(seat) as? Move.Play)?.to == sets(seat) },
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
    private class Call(val liar: Seat, val isRight: Boolean)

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

    private fun FsState.keptBackAny(ask: Ask) = held(ask.asked, ask.group) > 0

    /** A seat that has just given its last cards may yet get them back. */
    private val FsState.isOver get() = settling == null && step !is Step.Weighing && step !is Step.Closing && anyHandIsEmpty

    private val FsState.anyHandIsEmpty get() = seats(players).any { table[hand(it)].isEmpty() }

    private val FsState.toAct get() = settling?.dues?.first()?.seat ?: when (step) {
        is Step.Answering -> step.ask.asked
        is Step.Closing -> step.seat
        is Step.Asking, is Step.Weighing, is Step.Telling -> turn
    }

    /** Scores are counted in half points. */
    private fun FsState.halves(seat: Seat) = laid(seat) + bonus(seat)

    private fun FsState.laid(seat: Seat) = 2 * table[sets(seat)].size

    private fun FsState.bonus(seat: Seat) = undrawn[seat] ?: 0

    private fun inPoints(halves: Int) = "${if (halves == 1) "" else halves / 2}${if (halves % 2 == 1) "½" else ""}"

    private fun FsState.ofTurn(): List<Choice<FsState>> = when (step) {
        is Step.Asking -> asks(step.group) + lays(turn)
        is Step.Answering -> answers(step)
        is Step.Weighing -> {
            val accepting = if (step.given > 0) listOf(keep) else listOfNotNull(Move.Flip(deck, hand(turn)).takeIf { table[deck].isNotEmpty() }, goFish)

            accepting.map { it.then { accepted(step) } } + callAnswer.then { answerCalled(step) }
        }
        is Step.Telling -> {
            // A caller wins a card that was denied, so it must still be in the hand
            val deniable = step.card.group != step.group || step.card in table[hand(turn)]
            val claim = Move.Say("I drew ${step.group.counted(1)}").then { told(step, caught = true) }
            val denial = Move.Say("I didn't").then { told(step, caught = false) }

            lays(turn) + listOfNotNull(claim, denial.takeIf { deniable })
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
        val said = if (claim == null) paid else "${notice?.text}, $paid"

        return drawing(drawn.seat, 1).copy(exposed = null, notice = if (step is Step.Answering) notice else Notice(said, drawn.seat))
    }

    /** All that is left of the last draw once it is too late to peek. */
    private val FsState.seen get() = exposed?.takeIf { it.seenBy != null }

    /** An ask stays on show until it is answered, and what was said of a draw while it can be called. */
    private fun FsState.noting(notice: Notice) = if (claim != null || step is Step.Answering) this else copy(notice = notice)

    private val FsState.groups: List<Group> get() = rules.pack.cards.map { it.group }.distinct()

    private fun List<Piece>.positionsOf(group: Group) = indices.filter { this[it].group == group }

    private fun FsState.asks(settled: Group?): List<Choice<FsState>> {
        val asks = (seats(players) - turn).flatMap { other -> groups.map { Ask(other, it) } } - setOfNotNull(lastAsks[turn])
        val others = asks.map { it.group }.distinct() - setOfNotNull(settled)

        return asks.filter { it.group == settled }.map { ask -> Move.Take(hand(ask.asked), hand(turn)).then { asking(ask) } } +
            others.map { group -> Move.Say(group.plural).then { settlingOn(group) } }
    }

    private fun FsState.answers(step: Step.Answering): List<Choice<FsState>> {
        val (asked, group) = step.ask
        val held = table[hand(asked)].positionsOf(group)
        val tooLateToCall = copy(claim = null)

        val give = Move.Play(hand(asked), held, hand(turn), held.size, "Give").then { tooLateToCall.answered(step.ask, it.positions) }
        val refuse = goFish.then { tooLateToCall.answered(step.ask, emptyList()) }
        val call = callAsk.then { tooLateToCall.askCalled(step) }

        return listOfNotNull(give.takeIf { held.isNotEmpty() }, refuse, call.takeIf { !step.called })
    }

    private fun FsState.lays(seat: Seat, of: List<Group> = groups): List<Choice<FsState>> =
        of.flatMap { table[hand(seat)].positionsOf(it).choose(rules.pack.setSize(it)) }.map { set -> Move.Play(hand(seat), set, sets(seat), word = "Lay down").then { laying(seat, set) } }

    private fun FsState.laying(seat: Seat, set: List<Int>): FsState {
        val said = Notice("lays down a set of ${table[hand(seat)][set.first()].group.plural}", seat)
        val next = if (step is Step.Closing) step.copy(sets = step.sets - 1).takeIf { it.sets > 0 } ?: Step.Asking() else step

        return copy(table = table.move(hand(seat), set, sets(seat)), step = next).noting(said)
    }

    /** Once its seat has the cards. */
    private fun FsState.taken(taking: Taking): FsState {
        val (seat, group, before) = taking
        val size = rules.pack.setSize(group)
        val completed = held(seat, group) / size - before / size

        return if (anyHandIsEmpty && completed > 0) copy(step = Step.Closing(seat, group, completed)) else this
    }

    /** What [seat] alone is told, of its own part in the turn. */
    private fun FsState.toldOnly(seat: Seat): Notice? = when {
        isBurying -> Notice("Bury $BURIED of your cards").takeIf { buries(seat) }
        seat != toAct || settling != null -> null
        step is Step.Asking && step.group != null -> Notice("Tap the player to ask for ${step.group.plural}")
        step is Step.Answering && !step.called -> Notice("asks you for ${step.ask.group.plural}", turn)
        step is Step.Telling -> Notice("drew ${step.card}${if (step.card in seen?.cards.orEmpty()) ", and someone peeked" else ""}", turn)
        step is Step.Closing -> Notice("Lay down your ${step.group.plural} to end the game")
        else -> null
    }

    private fun FsState.settlingOn(group: Group): FsState {
        val other = (seats(players) - turn).singleOrNull()

        return if (other == null) copy(step = Step.Asking(group)) else asking(Ask(other, group))
    }

    /** A seat that goes again cannot outrun a call by asking fast: its draw can be called until it is answered. */
    private fun FsState.asking(ask: Ask): FsState {
        val callable = claim?.takeIf { it.seat == turn }

        return copy(claim = callable, exposed = seen, step = Step.Answering(ask), lastAsks = lastAsks + (turn to ask), notice = Notice("asks for ${ask.group.plural}", turn))
    }

    private fun FsState.answered(ask: Ask, positions: List<Int>): FsState {
        val said = if (positions.isEmpty()) "has ${ask.group.counted(0)}: go fish!" else "gives ${ask.group.counted(positions.size)}"

        // Whoever saw one of its cards is not to know whether that is among those it gives
        val remembered = seen?.takeIf { positions.isEmpty() || it.seat != ask.asked }

        return copy(table = table.move(hand(ask.asked), positions, hand(turn)), exposed = remembered, step = Step.Weighing(ask, positions.size), notice = Notice(said, ask.asked))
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

    private fun FsState.askCalled(step: Step.Answering): FsState {
        val (asked, group) = step.ask

        return if (holdsAny(group)) {
            copy(step = step.copy(called = true), notice = Notice("does have ${group.plural}, ${prize()} and still asks for them", turn)).settling(listOf(Due.Drawing(turn, PRIZE)))
        } else {
            copy(notice = Notice("is right to call FS on ${group.plural} and ${prize()}", asked)).turnTo(next).settling(listOf(Due.Drawing(asked, PRIZE)))
        }
    }

    private fun FsState.answerCalled(step: Step.Weighing): FsState {
        val (asked, group) = step.ask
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
