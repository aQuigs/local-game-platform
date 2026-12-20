package com.sqftware.gamenight.games.candyland

import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

data class CandyLandState(
    /** Feeds the next shuffle, and moves on with it. */
    val seed: Long,
    val rules: Rules,
    val turn: Seat,
    val table: TableOf<PrintedCard>,
    /** The space each player is on: 0 at the start. */
    val spaces: List<Int>,
    /** Whether the card on top of the discards has yet to be followed. */
    val isDrawn: Boolean = false,
    /** How many spaces the pawn whose turn it is has still to go. */
    val left: Int = 0,
    /** How many points of a trail it has come by. */
    val passed: Int = 0,
    val said: Notice,
) {
    val seats get() = seats(spaces.size)

    internal val space get() = spaces[turn.index]
    internal val card get() = table[CandyLand.discards].last().print

    /** The color of the last card, unless it was a candy. */
    internal val hue get() = Hue.entries.firstOrNull { card == it.one || card == it.two }

    /** Whether the last card leaves the pawn whose turn it is stuck where it is. */
    internal val isHeld get() = space in STICKY && hue != HUES[space]
}

/** Candy Land: the colors on the cards take gingerbread pawns along a path through candy to Home Sweet Home. */
object CandyLand : Game<CandyLandState> {
    val back = RuleOption.Switch("candyland.back", "Candy cards can take you back", default = true)

    override val name = "Candy Land"
    override val players = 2..4
    override val options = listOf(back)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25, deal = 1)
    override val hasHands = false
    override val hasChoices = false

    // Some apps of version 86 have its first board, with the spaces elsewhere
    override val wire = 87

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to reach Home Sweet Home, past the end of the path.",
        "Draw a card on your turn, and your pawn goes ahead to the next space of its color. With two squares on the card, it goes to the second one.",
        "A card with candy on it takes you straight to the space with that candy" + if (rules[back]) ", even if that is behind you." else ". If that is behind you, you draw again instead.",
        "Stop at the start of the Rainbow Trail or the Mountain Pass, and you take it to its other end.",
        "Stop on a space with a black dot, and you're stuck there. Draw one card each turn until one has the color of your space, which takes you on.",
        "Any number of pawns can share a space. When no space of your color is left ahead, you're home.",
    )

    internal val pack = PileId("pack")
    internal val discards = PileId("discards")
    internal val draw = Move.Flip(pack, discards)

    /** Those of the edition of 1978: two of each double, one of each candy, and these many singles. */
    internal val cards = Hue.entries.flatMap { hue -> List(if (hue == Hue.RED || hue == Hue.YELLOW || hue == Hue.PURPLE) 8 else 7) { hue.one } + List(2) { hue.two } }.plus(SIGHTS.keys).map(::PrintedCard)

    override fun start(players: Int, rules: Rules, seed: Long): CandyLandState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return deal(cards.shuffled(random), List(players) { 0 }, first, rules, random.nextLong())
    }

    /** A game from a pack as given, whose last card is drawn first, for [start] and for tests that need to know every card. */
    internal fun deal(cards: List<PrintedCard>, spaces: List<Int>, first: Seat, rules: Rules = Rules.DEFAULT, seed: Long = 0): CandyLandState {
        val piles = mapOf(
            pack to PileOf(cards, Faces.DOWN, "Pack", place = bare(3, 121, 22, 30)),
            discards to PileOf(emptyList<PrintedCard>(), Faces.UP, "Discards", place = bare(28, 121, 22, 30)),
        )

        return CandyLandState(seed, rules, first, TableOf(piles), spaces, said = Notice("goes first", first))
    }

    override fun choices(state: CandyLandState, seat: Seat): List<Choice<CandyLandState>> = if (seat == state.turn) listOf(draw.then { state.drew() }) else emptyList()

    override fun premoves(state: CandyLandState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(draw))

    override fun waitingOn(state: CandyLandState, able: Set<Seat>) = if (onward(state) == null) able else setOf(state.turn)

    override fun onward(state: CandyLandState) = when {
        HOME in state.spaces -> null
        state.isDrawn -> state.followed()
        state.left > 0 -> state.stepped()
        state.space in TRAILS -> state.wentBy(state.passed + 1)
        state.table[pack].isEmpty() -> state.reshuffled()
        else -> null
    }

    /** A card is seen before it is followed. A pawn goes quickly, but is seen to stop before it takes a trail. */
    override fun pause(state: CandyLandState) = (if (state.left == 0 && state.passed == 0) 900 else 260).milliseconds

    override fun outcome(state: CandyLandState) = if (HOME in state.spaces) placedByHighest(state.spaces.size) { state.spaces[it.index] } else null

    override val stats: Stats<CandyLandState> = Stats(
        count("Candy drawn") { seat -> moveOf(seat) == draw && after.card in SIGHTS },
        count("Trails taken") { seat -> before.turn == seat && before.left == 0 && before.passed == 0 && before.space in TRAILS },
        count("Turns stuck") { seat -> moveOf(seat) == draw && after.isHeld },
        most("Farthest sent back") { seat -> (-added { it.spaces[seat.index] }).takeIf { it > 0 } },
    )

    private fun CandyLandState.drew() = copy(table = table.moveTop(pack, 1, discards), isDrawn = true).let { it.copy(said = Notice("draws ${it.card.told}", turn)) }

    private val Print.told get() = if (this in SIGHTS) "the ${word.lowercase()}" else word.lowercase()

    private fun CandyLandState.followed(): CandyLandState {
        val sight = SIGHTS[card]

        return when {
            isHeld -> next(Notice("draws ${card.told}, but ${stuckOn(space)}", turn))
            sight == null -> copy(isDrawn = false, left = ahead(checkNotNull(hue)) - space)
            sight.space == space -> next(Notice("draws ${card.told}, and is there already", turn))
            sight.space > space || rules[back] -> copy(spaces = spaces.with(turn, sight.space)).next(Notice("goes ${if (sight.space > space) "straight" else "back"} to ${sight.place}", turn))
            else -> copy(isDrawn = false, said = Notice("has passed ${sight.place}, so they draw again", turn))
        }
    }

    private fun stuckOn(space: Int) = "is stuck in the ${STICKY[space]} until ${HUES.getValue(space).word} comes"

    /** Where a card of [hue] takes the pawn whose turn it is. */
    private fun CandyLandState.ahead(hue: Hue) = (space + 1..SPACES.size).filter { HUES[it] == hue }.getOrElse(if (card == hue.two) 1 else 0) { HOME }

    private fun CandyLandState.stepped(): CandyLandState {
        val there = copy(spaces = spaces.with(turn, space + 1), left = left - 1)

        return when {
            there.left > 0 -> there
            there.space in TRAILS -> there.copy(said = Notice("takes the ${TRAILS.getValue(there.space).name}", turn))
            there.space == HOME -> there.next(Notice("makes it home!", turn))
            there.space in STICKY -> there.next(Notice(stuckOn(there.space), turn))
            else -> there.next(said)
        }
    }

    private fun CandyLandState.wentBy(points: Int): CandyLandState {
        val trail = TRAILS.getValue(space)

        return if (points <= trail.by.size) copy(passed = points) else copy(spaces = spaces.with(turn, trail.to)).next(said)
    }

    private fun CandyLandState.next(said: Notice) = copy(turn = seats.inTurnAfter(turn).first(), isDrawn = false, passed = 0, said = said)

    private fun CandyLandState.reshuffled(): CandyLandState {
        val random = Random(seed)

        return copy(table = table.moveAll(discards, pack).shuffle(pack, random), seed = random.nextLong(), said = Notice("The cards are shuffled again"))
    }

    override fun view(state: CandyLandState, seat: Seat) = TableView(
        state.table.viewFor(seat) + PAWNS.piles(state.feet()) { state.label(it) },
        state.said,
        PAWNS.facts(state.seats),
        holdsTaps = false,
        deck = Deck.CANDY,
        board = PrintedBoard.CANDYLAND,
    )

    private fun CandyLandState.label(seat: Seat) = when (val space = spaces[seat.index]) {
        0 -> "start"
        HOME -> "Home Sweet Home"
        else -> "space $space"
    }

    internal fun CandyLandState.feet() = seats.map { seat ->
        val space = spaces[seat.index]

        when {
            seat == turn && passed > 0 -> TRAILS.getValue(space).by[passed - 1].foot
            space == 0 -> 62.0 + seat.index * 15 to 142.0
            space == HOME -> DOOR.foot
            else -> SPACES[space - 1].foot
        }
    }
}
