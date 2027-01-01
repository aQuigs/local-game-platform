package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.pieces
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The seconds in a game. */
private const val TIME = 15 * 60

/** How many cards of the deck a game is likely to come to. */
private const val DRAWN = 20

/**
 * We're Doomed!: the leaders of the world have fifteen minutes to build a rocket off it, by giving up what they have, and to gain the influence that a seat on it takes.
 * [Round.kt] has how a round goes, and [playing] what each event does.
 */
object WereDoomed : Stocked<DoomedState> {
    val inRoom = RuleOption.Switch("weredoomed.room", "Events played in the room", default = true)

    override val name = "We're Doomed!"
    override val formerName = "We’re Doomed!"
    override val players = 4..10
    override val serializer = DoomedState.serializer()
    override val overview = "The leaders of the world have 15 minutes to build a rocket off it. Its few seats go to whoever has the most influence, so steal, scheme and nuke your way on."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val category = GameCategory.SOCIAL
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false
    override val movesStandAlone = true
    override val wire = 266
    override val inPlay get() = recorded
    override val glimpse = MidGame(102, deal = 816)
    override val options = listOf(inRoom)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): DoomedState {
        val random = Random(seed)
        val events = Event.entries.filter { rules[inRoom] || !it.isInRoom }

        return DoomedState(rules, seed, TIME, List(players) { Civilization.entries[it % Civilization.entries.size] }.shuffled(random), events.drawn(events.size, random, had) { it.name })
    }

    /** The real deck is not shuffled between games, so the next goes on with what this one is not likely to have come to. */
    override fun drew(dealt: DoomedState) = dealt.deck.take(DRAWN).map { it.name }

    override fun view(state: DoomedState, seat: Seat): TableView = state.seenBy(seat)

    override fun choices(state: DoomedState, seat: Seat): List<Choice<DoomedState>> = when {
        state.stage is Stage.Over -> emptyList()
        state.stage == Stage.Flip -> listOf(flip.then(prompt = hourglass) { state.copy(coin = seat).saying("turned the hourglass first, and starts", seat, Sound.CLICK).nextRound() })
        // Someone has to be able to count down the only one left
        !state.isIn(seat) -> state.answers(seat) + state.hurrying(seat)
        seat in state.calling -> state.accusing(seat) + state.fingers(seat)
        else -> state.answers(seat).let { answers ->
            // A touch on what is asked about can only answer that
            val asked = answers.flatMap { it.move.pieces }.toSet()
            val others = if (state.left > 0) state.turn(seat) + state.fingers(seat) + state.anytime(seat).filter { it.move.pieces.none(asked::contains) } else emptyList()

            answers + others + state.hurrying(seat)
        }
    }

    /** Nobody is told who could play a card now, nor who of those that hide what they have can't contribute. */
    override fun waitingOn(state: DoomedState, able: Set<Seat>) =
        if (state.stage is Stage.Contribute && state.asks.isEmpty() && state.living.any { state.isHidden(it, Token.RESOURCE) }) emptySet() else state.awaited intersect able

    override fun isStudied(state: DoomedState) = true

    /** Only who is first to the hourglass, and to what is looted. */
    override fun isContested(state: DoomedState) = state.stage == Stage.Flip || (state.asks.lastOrNull() as? Ask.Tokens)?.way == Way.LOOT

    /** A token goes where it is put, but for Influence to whoever can't have any. What an action does, or a card played from the hand, only the host knows. */
    override fun showsAtOnce(move: Move, view: TableView) = move is Move.Play && view.pile(move.from)?.kind == PieceKind.TOKEN && !view.isCoveredUp(move.to)

    override fun timer(state: DoomedState) = 1.seconds.takeUnless { state.stage == Stage.Flip || state.stage is Stage.Over || state.stage is Stage.Board && state.asks.isEmpty() }

    override fun showsTimer(state: DoomedState) = false

    override fun isDeadline(state: DoomedState) = state.isLastSecond

    override fun timeUp(state: DoomedState) = state.ticked().goingOn().since(state)

    /** With a while for every finger to find its button again. */
    override fun resumed(state: DoomedState) = state.copy(laid = state.laid.map { if (it.hasButton) it.copy(held = false, grace = Laid.GRACE) else it })

    override fun onward(state: DoomedState) = if (state.stage is Stage.Board && state.asks.isEmpty()) state.boarding() else null

    override fun pause(state: DoomedState) = 1800.milliseconds

    override fun outcome(state: DoomedState): Outcome? = (state.stage as? Stage.Over)?.let { over -> state.everyone.size.let { wonBy(state.winners(over), it) ?: drawn(it) } }

    override val stats: Stats<DoomedState> = Stats(
        sum("Resources contributed") { seat -> if (before.stage is Stage.Contribute && after.stage is Stage.Contribute) after.given[seat.index] - before.given[seat.index] else 0 },
        count("Nukes launched") { seat -> starts { state -> state.asks.any { it is Ask.Falling && it.by == seat } } },
        count("Events drawn") { seat -> moveOf(seat) == draw },
        rounds = Rounds("round", label = "Influence", points = { state -> state.everyone.associate { setOf(it) to state[it].influence } }) { after.round > before.round },
    )

    val hourglass = PileId("hourglass")
    val project = PileId("project")

    /** What that lies in. */
    val box = PileId("box")
    val deck = PileId("deck")

    /** What lies face up for everyone. */
    val inForce = PileId("force")

    internal val flip = Move.Say("Turn the hourglass", at = listOf(hourglass))
    internal val draw = Move.Say("Draw an event", at = listOf(deck))
    internal val countDown = Move.Say("Count to ten")
    internal val finish = Move.Say("Done reading")
    internal val stop = Move.Say("Done")
    internal val neverMind = Move.Say("Never mind")
    internal val bailOut = Move.Say("Take 6 Resources")
    internal val doom = Move.Say("Take 8 Resources")

    fun sack(token: Token) = PileId("bag of ${token.word}")

    /** What is in that. */
    fun bag(token: Token) = PileId(token.word)
    fun action(action: Action) = PileId(action.does)
    fun civilization(seat: Seat) = PileId("civilization", seat)
    fun tokens(seat: Seat, token: Token) = PileId("tokens${token.ordinal}", seat)
    fun held(seat: Seat) = PileId("held", seat)
    fun before(seat: Seat) = PileId("laid", seat)

    /** The card whose button [seat] keeps a finger on, and that button. */
    fun mined(event: Event, seat: Seat) = PileId("laid${event.ordinal}", seat)
    fun button(event: Event) = PileId("button${event.ordinal}")

    /** The card of the Reptilians or the AI, and what lies beside it. */
    fun other(event: Event) = PileId("laid${event.ordinal}")
    fun otherTokens(event: Event, token: Token) = PileId("tokens${event.ordinal}${token.ordinal}")

    internal fun contributing(many: Int) = Move.Say("Contribute $many", bid = Bid(many))

    /** Out of the box, so as not to be taken for a contribution. */
    internal fun demanding(many: Int) = Move.PointAt(box, 0, word = "Remove $many")
}
