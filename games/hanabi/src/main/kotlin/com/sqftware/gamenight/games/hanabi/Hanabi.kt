package com.sqftware.gamenight.games.hanabi

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

@Serializable
data class HanabiState(
    val table: TableOf<ScannedCard>,
    val rules: Rules,
    /** What has been said of each card in each hand, in the order they lie there. */
    val told: Map<Seat, List<Told>>,
    val turn: Seat = Seat(0),
    /** How many clues can still be given. */
    val clues: Int = Hanabi.CLUES,
    /** How many cards were played that fit no firework. */
    val storms: Int = 0,
    /** Once the last card is drawn, how many turns there still are. */
    val turnsLeft: Int? = null,
    /** What the last turn was about, and where that lies. */
    val said: Notice? = null,
    val lit: Pair<PileId, Set<Int>>? = null,
)

/** Hanabi: everyone sees all hands but their own, and by the few clues they may give each other they put on one fireworks show together. */
object Hanabi : DeckGame<HanabiState, ScannedCard> {
    internal const val CLUES = 8

    internal const val OFF = 0
    internal const val SIXTH = 1
    internal const val ONE_OF_EACH = 2
    internal const val WILD = 3

    val multicolorOption = RuleOption.Pick("hanabi.multicolor", "Multicolor cards", choices = listOf(OFF, SIXTH, ONE_OF_EACH, WILD), default = OFF, words = mapOf(OFF to "Off", SIXTH to "Sixth color", ONE_OF_EACH to "One of each", WILD to "Wild"))
    val stormsOption = RuleOption.Pick("hanabi.storms", "Storm tokens", choices = listOf(3, 2, 1), default = 3)
    val pastCluesOption = RuleOption.Switch("hanabi.pastClues", "Show past clues", default = true)

    override val name = "Hanabi"
    override val overview = "Build a fireworks show together, playing cards in order. The catch: you hold your hand facing away from you, so only the others can see it."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = HanabiState.serializer()
    override val players = 2..5
    override val isNiche = true
    override val options = listOf(multicolorOption, stormsOption, pastCluesOption)
    override val playedWith = Deck.FIREWORKS
    override val hasHands = true
    override val inPlay = recorded
    // Its cards, its tokens and what is told of a card
    override val wire = 250

    override fun howToPlay(rules: Rules) = lessons(rules)

    val deck = PileId("deck")

    /** Where a card that is played lies until everyone has seen what it is. */
    val played = PileId("played")

    fun hand(seat: Seat) = PileId("hand", seat)
    fun firework(color: FireworkColor) = PileId("${color.word} firework")
    fun discards(color: FireworkColor) = PileId("${color.word} discards")

    fun play(seat: Seat, position: Int) = Move.PointAt(hand(seat), position, "Play")
    fun discard(seat: Seat, position: Int) = Move.PointAt(hand(seat), position, "Discard")
    internal fun clue(seat: Seat, position: Int, clue: Clue) = Move.PointAt(hand(seat), position, clue.word)

    /** The fireworks there are to be finished. */
    internal fun colors(rules: Rules) = FireworkColor.entries.filter { it != FireworkColor.MULTICOLOR || rules[multicolorOption] != OFF }

    internal fun pack(rules: Rules): List<ScannedCard> = colors(rules).flatMap { color ->
        val isSingle = color == FireworkColor.MULTICOLOR && rules[multicolorOption] == ONE_OF_EACH

        COPIES.flatMapIndexed { index, many -> List(if (isSingle) 1 else many) { HanabiCard(color, index + 1).piece } }
    }

    internal fun held(players: Int) = if (players > 3) 4 else 5

    override fun start(players: Int, rules: Rules, seed: Long): HanabiState {
        val stocked = TableOf(piles(players, pack(rules), rules)).shuffled(deck, seed).first

        return dealt(stocked.dealt(deck, seats(players).map(::hand), held(players)), rules)
    }

    /** A game with these [hands] and [fireworks] as high as this, where cards come from the end of [deck] first. */
    internal fun laidOut(hands: List<List<HanabiCard>>, deck: List<HanabiCard>, fireworks: Map<FireworkColor, Int> = emptyMap(), rules: Rules = Rules.DEFAULT): HanabiState {
        val lying = seats(hands.size).associate { hand(it) to hands[it.index] } + fireworks.map { (color, number) -> firework(color) to (1..number).map { HanabiCard(color, it) } }

        return dealt(TableOf(piles(hands.size, deck.map { it.piece }, rules).mapValues { (id, pile) -> lying[id]?.let { cards -> pile.copy(cards = cards.map { it.piece }) } ?: pile }), rules)
    }

    private fun piles(players: Int, cards: List<ScannedCard>, rules: Rules) = buildMap<PileId, PileOf<ScannedCard>> {
        val ground = Ground(players, colors(rules))

        for (seat in seats(players)) put(hand(seat), PileOf(emptyList(), Faces.OTHERS, "Hand", PileLayout.SPREAD))
        put(deck, PileOf(cards, Faces.DOWN, "Deck", place = ground.deck))
        put(played, PileOf(emptyList(), Faces.UP, "", place = ground.played))
        for (color in colors(rules)) {
            put(firework(color), PileOf(emptyList(), Faces.UP, color.title, place = ground.firework(color)))
            put(discards(color), PileOf(emptyList(), Faces.UP, "Discards", PileLayout.FAN, ground.discards(color)))
        }
    }

    private fun dealt(table: TableOf<ScannedCard>, rules: Rules) = HanabiState(table, rules, table.ids.mapNotNull { it.seat }.associateWith { seat -> table[hand(seat)].map { Told() } })

    override fun table(state: HanabiState) = state.table

    override fun view(state: HanabiState, seat: Seat): TableView = super.view(state, seat).let {
        // Without a token left there is nothing to tell anyone
        it.copy(piles = state.arranged(it.piles, seat) + state.tokens, ask = if (state.clues > 0) "Tap anyone's card" else "Tap one of your cards")
    }

    override fun notice(state: HanabiState, seat: Seat): Notice? = state.said

    override fun choices(state: HanabiState, seat: Seat): List<Choice<HanabiState>> = if (seat != state.turn) emptyList() else buildList {
        val held = state.table[hand(seat)].indices

        if (state.clues < CLUES) held.mapTo(this) { discard(seat, it).then { _ -> state.discarded(it) } }
        held.mapTo(this) { play(seat, it).then { _ -> state.playing(it) } }
        if (state.clues > 0) for (other in state.seats - seat) state.table[hand(other)].forEachIndexed { position, piece ->
            cluesOn(piece.printed, state.hasWild).mapTo(this) { clue(other, position, it).then { _ -> state.clued(other, it) } }
        }
    }

    override fun onward(state: HanabiState): HanabiState? = with(state) { table[played].singleOrNull()?.printed?.let { settled(it) } ?: if (isToDraw) drawn() else null }

    override fun pause(state: HanabiState): Duration = if (state.isToDraw) 400.milliseconds else 1.seconds

    /** Nobody comes before anybody, however many points they have. */
    override fun outcome(state: HanabiState): Outcome? = if (state.isOver) drawn(state.players) else null

    override val stats: Stats<HanabiState> = Stats(
        count("Clues given") { seat -> isTurnOf(seat) && after.clues < before.clues },
        count("Cards played") { seat -> isTurnOf(seat) && after.table[played].isNotEmpty() },
        count("Cards that didn't fit") { seat -> before.turn == seat && after.storms > before.storms },
        count("Cards discarded") { seat -> isTurnOf(seat) && after.clues > before.clues },
    )

    private fun Change<HanabiState>.isTurnOf(seat: Seat) = moveOf(seat) != null

    private val HanabiState.hasWild get() = rules[multicolorOption] == WILD

    private fun HanabiState.clued(to: Seat, clue: Clue): HanabiState {
        val told = table[hand(to)].indices.filterTo(mutableSetOf()) { clue.fits(table[hand(to)][it].printed, hasWild) }
        val known = this.told.getValue(to).mapIndexed { position, known -> if (position in told) known + clue else known }

        return copy(clues = clues - 1, told = this.told + (to to known), said = Notice("tells ${to.named} ${clue.of(told.size)}", turn), lit = hand(to) to told).passed()
    }

    private fun HanabiState.discarded(position: Int): HanabiState {
        val card = table[hand(turn)][position].printed

        return copy(clues = clues + 1, said = Notice("discards the $card", turn)).laidAside(card, hand(turn), position).without(position).let { if (it.isToDraw) it else it.passed() }
    }

    /** Whether whoever has the turn has yet to take a card for one just discarded, which with both at once would not be seen to leave a hand whose player sees only backs. */
    private val HanabiState.isToDraw get() = table[deck].isNotEmpty() && table[played].isEmpty() && table[hand(turn)].size < held(players)

    private fun HanabiState.playing(position: Int): HanabiState =
        copy(table = table.move(hand(turn), listOf(position), played), said = Notice("plays the ${table[hand(turn)][position].printed}", turn), lit = null).without(position)

    private fun HanabiState.settled(card: HanabiCard): HanabiState {
        if (card.number != table[firework(card.color)].size + 1) return copy(storms = storms + 1, said = Notice("plays the $card, but it doesn't fit", turn, Sound.BUST)).laidAside(card, played, 0).drawn()
        val isDone = card.number == HIGHEST

        return copy(
            table = table.moveTop(played, 1, firework(card.color)),
            clues = if (isDone) minOf(clues + 1, CLUES) else clues,
            said = if (isDone) Notice("finishes the ${card.color.word} firework", turn, Sound.CHEER) else said,
            lit = firework(card.color) to setOf(card.number - 1),
        ).drawn()
    }

    /** The discards of a color lie in order, so that what is gone is plain to see. */
    private fun HanabiState.laidAside(card: HanabiCard, from: PileId, position: Int): HanabiState {
        val pile = discards(card.color)
        val laid = table.move(from, listOf(position), pile).sorted(pile) { it.printed.number }

        return copy(table = laid, lit = pile to setOf(laid[pile].lastIndexOf(card.piece)))
    }

    private fun HanabiState.without(position: Int) = copy(told = told + (turn to told.getValue(turn).filterIndexed { at, _ -> at != position }))

    /** Whoever put down a card takes another, if there is one, and their turn is over. */
    private fun HanabiState.drawn(): HanabiState {
        if (isOver || table[deck].isEmpty()) return passed()
        val held = table.moveTop(deck, 1, hand(turn))

        // One more for everyone, after this one
        return copy(table = held, told = told + (turn to told.getValue(turn) + Told()), turnsLeft = if (held[deck].isEmpty()) players + 1 else null).passed()
    }

    private fun HanabiState.passed(): HanabiState {
        val next = copy(turn = turn.after(players), turnsLeft = turnsLeft?.minus(1))
        if (!next.isOver) return next

        return next.copy(table = seats.fold(table) { table, seat -> table.turned(hand(seat), Faces.UP) }, said = Notice(next.verdict, sound = said?.sound))
    }
}
