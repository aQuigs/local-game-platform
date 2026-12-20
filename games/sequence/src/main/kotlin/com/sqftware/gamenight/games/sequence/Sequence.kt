package com.sqftware.gamenight.games.sequence

import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.playedBy
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** Whoever plays with chips of one color. */
enum class Side(val dye: Dye, val sign: String) {
    BLUE(Dye.BLUE, "🔵"),
    GREEN(Dye.GREEN, "🟢"),
    RED(Dye.RED, "🔴"),
}

/** Five chips that nobody can take off again, where a corner may stand for one. */
data class Five(val side: Side, val squares: Set<Square>)

/** What the turn waits for: its seat, a card for the dead one it turned in, or the card that ends it. */
enum class Step { PLAY, REPLACE, DRAW }

data class SequenceState(
    val table: Table,
    /** Of each seat in turn. */
    val teams: List<Side>,
    /** For the next time the discards are shuffled. */
    val seed: Long,
    /** How many turns there have been, counted as if the first seat had gone first. */
    val turns: Int = 0,
    val step: Step = Step.PLAY,
    val hasTurnedIn: Boolean = false,
    val chips: Map<Square, Side> = emptyMap(),
    val fives: List<Five> = emptyList(),
    val last: Square? = null,
    val notice: Notice? = null,
) {
    /** In the order they go, which is that they sit in. */
    private val order get() = teams.distinct()

    val sides get() = order.size

    val side get() = order[turns % sides]

    /** Sides take turns, and so do the seats of each, for a side that is one short to play as often as the other. */
    val turn get() = seatsOf(side).let { it[turns / sides % it.size] }

    /** How many fives win. */
    val needed get() = if (sides == 2) 2 else 1

    fun sideOf(seat: Seat) = teams[seat.index]

    fun seatsOf(side: Side) = seats(teams.size).filter { sideOf(it) == side }

    fun fivesOf(side: Side) = fives.filter { it.side == side }

    fun isOpen(square: Square) = square !in chips

    fun isLocked(square: Square) = fives.any { square in it.squares }
}

/** Sequence: each card played puts a chip on one of the two spaces that show it, for a side to make sequences of five. */
object Sequence : Game<SequenceState> {
    val threeSides = RuleOption.Switch("sequence.threeSides", "Three teams, with 6 or 12 players", default = false)

    override val name = "Sequence"
    override val players = 2..12
    override val options = listOf(threeSides)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25, deal = 1)
    override val hasHands = true
    override val deals = true
    // The first with chips on a printed board of cards
    override val wire = 74

    private const val ACROSS = 10
    private const val LINE = 5

    /** How many in a row are two fives, which share the middle one. */
    private const val TWO_LINES = 9

    /** How many cells of the printed board a space takes up, after the one around them all, and a pile beside them. */
    private const val WIDE = 10
    private const val TALL = 15
    private const val PILE_WIDE = 16
    private const val PILE_TALL = 23

    private val board = SquareBoard(ACROSS)

    private val named = pack().associateBy { "${it.rank.symbol}${it.suit.name.first()}" }

    /** What is printed on each space but the corners. */
    internal val spaces: Map<Square, Card> = """
        --  6D  7D  8D  9D  10D QD  KD  AD  --
        5D  3H  2H  2S  3S  4S  5S  6S  7S  AC
        4D  4H  KD  AD  AC  KC  QC  10C 8S  KC
        3D  5H  QD  QH  10H 9H  8H  9C  9S  QC
        2D  6H  10D KH  3H  2H  7H  8C  10S 10C
        AS  7H  9D  AH  4H  5H  6H  7C  QS  9C
        KS  8H  8D  2C  3C  4C  5C  6C  KS  8C
        QS  9H  7D  6D  5D  4D  3D  2D  AS  7C
        10S 10H QH  KH  AH  2C  3C  4C  5C  6C
        --  9S  8S  7S  6S  5S  4S  3S  2S  --
    """.trimIndent().lines().flatMapIndexed { row, cards ->
        cards.split(Regex(" +")).mapIndexedNotNull { column, name -> named[name]?.let { Square(column, ACROSS - 1 - row) to it } }
    }.toMap()
    private val twins = spaces.keys.groupBy { spaces.getValue(it) }

    internal val deck = PileId("deck")
    internal val discards = PileId("discard")
    internal val pass = Move.Say("Pass")

    internal fun hand(seat: Seat) = PileId("hand", seat)

    private val Card.isJack get() = rank == Rank.JACK

    /** Whether it is a jack seen from the side, which takes a chip off. */
    private val Card.isOneEyed get() = isJack && (suit == Suit.HEARTS || suit == Suit.SPADES)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Make sequences: five chips of your color in a row, across, up and down, or diagonally. With two sides, the first to make two wins. With three, one is enough.",
        "With four or more players you are in teams, and your teammates are those with your color. " +
            if (rules[threeSides]) "Six, nine or twelve players make three teams." else "Nine players make three teams, and any other number two.",
        "On your turn, play a card and put a chip on one of the two spaces that show it. Then you get a new card.",
        "Jacks aren't on the board. J♣ and J♦ are wild: put a chip on any open space. J♥ and J♠ take an opponent's chip off, unless it's part of a sequence.",
        "The four corners count as everyone's color. Your second sequence may share one space with your first.",
        "If both spaces for a card are covered, it's dead. Once a turn you can put one on the discard pile, get another card and then play.",
        "If the board fills up, whoever has the most sequences wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): SequenceState {
        val random = Random(seed)
        val each = when (players) {
            2 -> 7
            in 3..5 -> 6
            in 6..7 -> 5
            in 8..9 -> 4
            else -> 3
        }
        val cards = pack(decks = 2).shuffled(random)

        return deal(cards.chunked(each).take(players), cards.drop(each * players), sides(players, rules), random.nextLong()).copy(turns = random.nextInt(players)).opened()
    }

    private fun sides(players: Int, rules: Rules) = if (players % 3 == 0 && (players % 2 == 1 || rules[threeSides])) 3 else 2

    override fun teams(players: Int, rules: Rules) =
        sides(players, rules).takeIf { it < players }?.let { sides -> Teams(Side.entries.take(sides).map { it.dye.title }, most = (players + sides - 1) / sides, across = true) }

    override fun teamed(state: SequenceState, teams: List<Int>) = state.copy(teams = teams.map(Side.entries::get)).opened()

    private fun SequenceState.opened() = copy(notice = Notice("goes first", turn))

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card>, sides: Int = 2, seed: Long = 0, discarded: List<Card> = emptyList()): SequenceState {
        val middle = mapOf(
            Sequence.deck to PileOf(deck, Faces.DOWN, "Deck", place = beside(row = 45)),
            discards to PileOf(discarded, Faces.UP, "Discard", place = beside(row = 84)),
        )
        val held = seats(hands.size).associate { hand(it) to PileOf(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) }

        return SequenceState(TableOf(middle + held), hands.indices.map { Side.entries[it % sides] }, seed)
    }

    /** On the table, to the right of what is printed. */
    private fun beside(row: Int) = bare(ACROSS * WIDE + 3, row, PILE_WIDE, PILE_TALL)

    override fun choices(state: SequenceState, seat: Seat): List<Choice<SequenceState>> = with(state) {
        if (seat != turn) return emptyList()

        val places = table[hand(seat)].map { placesFor(it) }
        val plays = places.flatMapIndexed { at, squares -> squares.map { square -> Move.Play(hand(seat), listOf(at), square.pile).then { played(at, square) } } }
        val dead = places.indices.filter { !hasTurnedIn && places[it].isEmpty() }.map { at -> Move.Play(hand(seat), listOf(at), discards).then { turnedIn(at) } }

        (plays + dead).ifEmpty { listOf(pass.then { ended().copy(notice = Notice("can't play, and passes", turn)) }) }
    }

    override fun waitingOn(state: SequenceState, able: Set<Seat>) = if (outcome(state) == null) setOf(state.turn) else able

    /** A new card is drawn, from the discards once the deck has run out. */
    override fun onward(state: SequenceState): SequenceState? = with(state) {
        when {
            step == Step.PLAY -> null
            table[deck].isEmpty() -> reshuffled()
            else -> (if (step == Step.DRAW) ended() else this).copy(table = table.moveTop(deck, 1, hand(turn)), step = Step.PLAY)
        }
    }

    override fun outcome(state: SequenceState): Outcome? = with(state) {
        if (Side.entries.any { fivesOf(it).size >= needed } || chips.size == spaces.size) Side.entries.take(sides).associate { seatsOf(it).toSet() to fivesOf(it).size }.outcome() else null
    }

    override val stats: Stats<SequenceState> = Stats(
        sum("Sequences made") { seat -> if (this.seat == seat) after.fives.size - before.fives.size else 0 },
        count("Chips taken off") { seat -> this.seat == seat && after.chips.size < before.chips.size },
        count("Wild jacks played") { seat -> playedBy(seat, SequenceState::table).any { it.isJack && !it.isOneEyed } },
        count("Dead cards") { seat -> (moveOf(seat) as? Move.Play)?.to == discards },
    )

    // A card played for a square goes to the discards, and a chip to the square
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || move.to == discards

    override fun view(state: SequenceState, seat: Seat): TableView = with(state) {
        // Short, for as many as twelve names to fit, and all that there is to tell of who is with whom
        val colors = seats(teams.size).map { Fact(sideOf(it).sign, seats = setOf(it)) }
        val scores = if (needed == 1) emptyList() else Side.entries.take(sides).map { Fact("${it.sign} ${it.dye.title}", "${fivesOf(it).size} of $needed") }

        TableView(
            // The others hold as many cards as it does, so their hands would only take room from the board
            table.viewFor(seat).filter { it.id.seat == null || it.id.seat == seat } + spaces.keys.map { space(it) },
            outcome(state)?.let { lastWord(it) } ?: notice,
            colors + scores,
            partners = seatsOf(sideOf(seat)).toSet() - seat,
            board = PrintedBoard.CARDMAT,
        )
    }

    private fun SequenceState.space(square: Square): PileView {
        val glow = if (isLocked(square)) Glow.WON else Glow.MOVED.takeIf { square == last }
        val place = bare(1 + square.column * WIDE, 1 + (ACROSS - 1 - square.row) * TALL, WIDE, TALL)

        return square.holding(chips[square]?.let { Orb(it.dye) }, PieceKind.CHIP, place, glow).copy(label = "${spaces.getValue(square)}")
    }

    private fun SequenceState.lastWord(outcome: Outcome): Notice {
        val winners = outcome.places.first()

        return when {
            winners.distinctBy { sideOf(it) }.size > 1 -> Notice("The board is full. It's a tie")
            winners.size == 1 -> Notice("wins the game", winners.single(), Sound.CHEER)
            else -> Notice("${sideOf(winners.first()).dye.title} wins the game", sound = Sound.CHEER)
        }
    }

    /** Where [card] could put a chip, or for a jack that does so, take one off. */
    private fun SequenceState.placesFor(card: Card): List<Square> = when {
        card.isOneEyed -> chips.filter { (square, side) -> side != this.side && !isLocked(square) }.keys.toList()
        card.isJack -> spaces.keys.filter(::isOpen)
        else -> twins.getValue(card).filter(::isOpen)
    }

    private fun SequenceState.ended() = copy(turns = turns + 1, hasTurnedIn = false)

    private fun SequenceState.turnedIn(at: Int) =
        copy(table = table.move(hand(turn), listOf(at), discards), step = Step.REPLACE, hasTurnedIn = true, notice = Notice("turns in a dead card", turn))

    private fun SequenceState.played(at: Int, square: Square): SequenceState {
        val card = table[hand(turn)][at]
        val after = copy(table = table.move(hand(turn), listOf(at), discards), step = Step.DRAW, last = square)
        if (!isOpen(square)) return after.copy(chips = chips - square, notice = Notice("takes a chip off ${spaces[square]}", turn))

        val made = after.copy(chips = chips + (square to side)).run { copy(fives = fivesWith(square)) }
        val said = when (made.fives.size - fives.size) {
            0 -> Notice(if (card.isJack) "plays a jack anywhere" else "plays $card", turn)
            1 -> Notice("makes a sequence!", turn, Sound.CHEER)
            else -> Notice("makes two sequences at once!", turn, Sound.CHEER)
        }

        return made.copy(notice = said)
    }

    /** All fives now that its side has a chip on [square]. Those in one row share a space at most, so nine are two of them, whichever of it made five first. */
    private fun SequenceState.fivesWith(square: Square): List<Five> =
        square.lines { it in board && (it !in spaces || chips[it] == side) }.fold(fives) { fives, row ->
            val before = fives.filter { row.containsAll(it.squares) }

            when {
                row.size >= TWO_LINES -> fives - before.toSet() + listOf(row.take(LINE), row.takeLast(LINE)).map { Five(side, it.toSet()) }
                before.isNotEmpty() -> fives
                else -> fives + row.windowed(LINE).filter { square in it }.take(1).map { Five(side, it.toSet()) }
            }
        }

    private fun SequenceState.reshuffled(): SequenceState {
        val random = Random(seed)

        return copy(table = table.moveAll(discards, deck).shuffle(deck, random), seed = random.nextLong(), notice = Notice("The discards are shuffled into a new deck"))
    }
}
