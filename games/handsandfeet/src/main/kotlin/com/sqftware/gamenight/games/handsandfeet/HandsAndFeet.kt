package com.sqftware.gamenight.games.handsandfeet

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import kotlin.random.Random

/** What the table is doing: flipping for who starts the first round, grabbing the cards for a round, playing it, or done with it. */
enum class Step { CUT, GRAB, PLAY, OVER }

/** Where "Can I go out?" stands this turn. */
enum class Asked { ASKING, YES, NO }

/** The table and each team's book places as the seat in turn began its plays, once it [drew] or before it picked up. Start over goes back to it. */
data class Laying(val table: Table, val books: Map<Set<Seat>, List<PileId>>, val drew: Boolean)

data class HandsAndFeetState(
    val table: Table,
    val rules: Rules,
    /** Feeds each shuffle and grab. */
    val seed: Long,
    /** Each team's, of one seat or partners. */
    val scores: Scores,
    /** Each team's book places, of which the last is empty for its next book. */
    val books: Map<Set<Seat>, List<PileId>>,
    val round: Int = 1,
    val step: Step = Step.PLAY,
    /** Who has yet to flip a card for the start. */
    val cutting: Set<Seat> = emptySet(),
    val starter: Seat = Seat(0),
    val turn: Seat = starter,
    val began: Laying = Laying(table, books, drew = false),
    /** Whether the seat in turn has drawn or picked up. */
    val drawn: Boolean = false,
    /** Whether it took back a pickup, and so draws. */
    val mustDraw: Boolean = false,
    val asked: Asked? = null,
    /** The teams whose books met this round's minimum in a turn that is over, or that took a seat into its foot. */
    val laidDown: Set<Set<Seat>> = emptySet(),
    /** Who grabbed exactly 22 this round. */
    val exact: Set<Seat> = emptySet(),
    val wentOut: Seat? = null,
    val notice: Notice? = null,
) {
    val teams: List<Set<Seat>> get() = scores.keys.toList()
}

/** Hands and Feet: books of one rank, laid alone or with a partner from a hand and then a foot of 11 cards, over four rounds. */
object HandsAndFeet : CardGame<HandsAndFeetState> {
    val partnersOption = RuleOption.Switch("handsandfeet.partners", "Partners", default = true)

    override val name = "Hands and Feet"
    override val wire = 60
    override val players = 2..6
    override val options = listOf(partnersOption, showMoves)
    override val inPlay = MidGame(90, deal = 3)
    override val hasHands = true

    private const val GRABBED = 22
    private const val TAKEN = 5
    private const val NEEDED = 3
    private const val OUT = 300
    private const val EXACT = 100

    // A team never needs more in practice, and one that runs out simply starts no new book
    private const val PLACES_PER_TEAM = 24
    private val minimums = listOf(50, 90, 120, 150)

    internal const val PICK_UP = "Pick up"
    private const val BOOK = "Book"
    private val grabbing = Notice("Grab about 22 cards")
    private const val TO_GO_OUT = "Close $NEEDED clean and $NEEDED dirty books to go out"

    internal val startOver = Move.Say("Start over")
    internal val canIGoOut = Move.Say("Can I go out?")
    internal val yes = Move.Say("Yes")
    internal val no = Move.Say("No")

    val deck = PileId("deck")
    val discard = PileId("discard")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun foot(seat: Seat) = PileId("foot", seat)

    fun grab(seat: Seat) = PileId("grab", seat)

    fun drawn(seat: Seat) = PileId("drawn", seat)

    fun place(number: Int) = PileId("meld$number")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Score the most points over four rounds. Each round you get two stacks of 11 cards: your hand, which you play first, and then your foot.",
        if (rules[partnersOption]) "With 4 or 6 players, partners sit across from each other and share their books. With 2, 3 or 5, everyone plays alone." else "Everyone plays alone.",
        "To start a round, everyone grabs about 22 cards off the draw pile. Grab exactly 22 and your team scores $EXACT.",
        "Build books of 3 to 7 cards of one rank. Jokers and twos are wild, but a book needs at least two naturals, and its wilds can't outnumber them. Threes never go in books. " +
            "At 7 a book closes: clean with no wilds, dirty with any. It takes more naturals after that, but no more wilds.",
        "On your turn, draw two, play if you like, and discard one. Or, holding two naturals that match the top discard, pick up the top five and lay your pair and that card in one book. " +
            "A three on top blocks that, and a wild discard sends the whole pile under the draw pile.",
        "Your team's first play each round has to lay down at least ${minimums.dropLast(1).joinToString(", ")}, and ${minimums.last()} points in rounds 1 to 4, all in one turn. If you fall short, start over.",
        "Empty your hand with a play and you pick up your foot and play on. Empty it with a discard and you pick up your foot for your next turn. In your foot, keep a card to discard.",
        "To go out, your team needs $NEEDED clean and $NEEDED dirty books. " + (if (rules[partnersOption]) "If you have a partner, ask \"Can I go out?\" and wait for a yes. " else "") + "Then discard your last card.",
        "Clean books score $CLEAN, dirty ones $DIRTY, unfinished ones what their cards are worth, and going out $OUT. Cards left in your hand and foot count against you, and a red three costs 300.",
    )

    override fun worths(rules: Rules) = listOf(
        worth("Joker", "50", Card(Rank.JOKER, Suit.SPADES)),
        worth("Ace or two", "20", Card(Rank.ACE, Suit.HEARTS), Card(Rank.TWO, Suit.CLUBS)),
        worth("10 to king", "10", Card(Rank.TEN, Suit.DIAMONDS), Card(Rank.KING, Suit.SPADES)),
        worth("4 to 9", "5", Card(Rank.FOUR, Suit.CLUBS), Card(Rank.NINE, Suit.HEARTS)),
        worth("Black three left over", "-5", Card(Rank.THREE, Suit.SPADES)),
        worth("Red three left over", "-300", Card(Rank.THREE, Suit.HEARTS)),
        worth("Clean book", "$CLEAN"),
        worth("Dirty book", "$DIRTY"),
        worth("Going out", "$OUT"),
        worth("Grabbing exactly 22", "$EXACT"),
    ) + minimums.mapIndexed { index, points -> worth("To lay down in round ${index + 1}", "$points") }

    private fun worth(name: String, worth: String, vararg cards: Card) = Worth(name, worth, PieceKind.CARD, cards.asList())

    private fun sides(players: Int, rules: Rules): List<Set<Seat>> =
        if (rules[partnersOption] && players in setOf(4, 6)) (0 until players / 2).map { setOf(Seat(it), Seat(it + players / 2)) } else seats(players).map(::setOf)

    /** Two decks a team and one more, each with its jokers. */
    internal fun decks(players: Int, rules: Rules) = 2 * sides(players, rules).size + 1

    override fun start(players: Int, rules: Rules, seed: Long) =
        shuffled(players, rules, seed, round = 1).copy(step = Step.CUT, cutting = seats(players).toSet(), notice = Notice("Flip a card. The highest starts"))

    private fun shuffled(players: Int, rules: Rules, seed: Long, round: Int): HandsAndFeetState {
        val random = Random(seed)

        return deal(List(players) { emptyList() }, deck = pack(decks(players, rules), jokers = true).shuffled(random), round = round, rules = rules, seed = random.nextLong())
    }

    /** A round from cards as given, bottom card first, with each team's [books] laid and seat 0 to play, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        feet: List<List<Card>> = hands.map { emptyList() },
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        books: List<List<List<Card>>> = emptyList(),
        round: Int = 1,
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): HandsAndFeetState {
        val teams = sides(hands.size, rules)
        val laid = teams.flatMapIndexed { index, team -> (books.getOrElse(index) { emptyList() } + listOf(emptyList())).map { team to it } }
        val piles = buildMap {
            put(HandsAndFeet.deck, Pile(deck, Faces.DOWN, "Draw pile"))
            put(HandsAndFeet.discard, Pile(discard, Faces.UP, "Discard", PileLayout.ROW))
            for (seat in seats(hands.size)) {
                put(drawn(seat), Pile(emptyList(), Faces.UP, "", PileLayout.ROW, PilePlace.InMiddle))
                put(grab(seat), Pile(emptyList(), Faces.DOWN, ""))
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(foot(seat), Pile(feet[seat.index], Faces.DOWN, "Foot"))
            }
            for (number in 1..PLACES_PER_TEAM * teams.size) {
                val (team, cards) = laid.getOrNull(number - 1) ?: (null to emptyList())
                put(place(number), Pile(cards, Faces.UP, BOOK, PileLayout.ROW, team?.let { PilePlace.Owned(it.first()) } ?: PilePlace.AtSeat))
            }
        }
        val places = laid.mapIndexed { index, (team, _) -> team to place(index + 1) }.groupBy({ it.first }, { it.second })
        val laidDown = teams.filterIndexed { index, _ -> books.getOrElse(index) { emptyList() }.isNotEmpty() }.toSet()

        return HandsAndFeetState(Table(piles), rules, seed, teams.associateWith { 0 }, places, round, laidDown = laidDown)
    }

    override fun table(state: HandsAndFeetState) = state.table

    override fun teams(players: Int, rules: Rules) = sides(players, rules).size.takeIf { it < players }?.let { teamsAcross(it, each = 2) }

    override fun teams(state: HandsAndFeetState) = state.teams.filter { it.size > 1 }

    override fun notice(state: HandsAndFeetState, seat: Seat): Notice? =
        outcome(state)?.lastWord() ?: state.takeIf { it.step == Step.PLAY && seat == it.turn }?.fault?.let(::Notice) ?: state.notice

    override fun facts(state: HandsAndFeetState, seat: Seat): List<Fact> = with(state) {
        listOf(Fact("Round", "$round of ${minimums.size}")) + scores.facts() + teams.flatMap { team ->
            val (clean, dirty) = closed(team)

            when {
                step == Step.OVER -> listOf(Fact("This round", "${points(team, wentOut)}", team))
                step != Step.PLAY -> emptyList()
                team in laidDown -> listOf(Fact("Clean", "$clean", team), Fact("Dirty", "$dirty", team))
                else -> listOf(Fact("Lay down", "$minimum", team))
            }
        }
    }

    /** Only the piles that hold cards, or that a seat's next move goes to, and each closed book squared up. */
    override fun view(state: HandsAndFeetState, seat: Seat): TableView = with(state) {
        val kept = setOf(deck) + when (step) {
            Step.CUT -> cutting.map(::drawn)
            Step.GRAB -> everyone.map(::grab)
            Step.PLAY -> listOf(discard, books.getValue(teamOf(seat)).last())
            Step.OVER -> emptyList()
        }

        super.view(state, seat).run {
            copy(
                piles = piles.filter { it.pieces.isNotEmpty() || it.id in kept }.map { pile ->
                    val book = if (pile.label == BOOK) book(pile.id) else null
                    if (book?.isClosed == true) pile.copy(label = book.mark, layout = PileLayout.STACK) else pile
                },
            )
        }
    }

    override fun choices(state: HandsAndFeetState, seat: Seat): List<Choice<HandsAndFeetState>> = with(state) {
        when (step) {
            Step.CUT -> if (seat in cutting) listOf(Move.Flip(deck, drawn(seat), "Flip").then { flipping(seat) }) else emptyList()
            Step.GRAB -> if (table[grab(seat)].isEmpty()) listOf(Move.Flip(deck, grab(seat), "Grab").then { grabbed(seat) }) else emptyList()
            Step.OVER -> listOf(nextRound.together { dealtAgain() })
            Step.PLAY -> when {
                asked == Asked.ASKING -> if (seat == partner(turn)) listOf(yes.then { answered(Asked.YES) }, no.then { answered(Asked.NO) }) else emptyList()
                seat != turn -> emptyList()
                !drawn -> listOfNotNull(draw(seat), asking(seat)) + pickups(seat)
                else -> plays(seat) + listOfNotNull(asking(seat), startOver.then { startingOver() }.takeIf { table != began.table }) + discards(seat)
            }
        }
    }

    /** Where to pick up, which book to lay in and what to discard is the seat's to find. */
    override fun tries(state: HandsAndFeetState, seat: Seat): List<Try> = with(state) {
        if (step != Step.PLAY || seat != turn) return emptyList()

        val held = table[hand(seat)].size
        val places = books.getValue(teamOf(seat))

        if (!drawn) {
            val pickups = if (table[discard].lastOrNull()?.isWild != false) emptyList() else places.map { id -> tryAny(hand(seat), held, id, most = 2, word = PICK_UP) { whyNotPickUp(seat, it, id).orEmpty() } }

            return listOf(Try(draw(seat).move)) + pickups
        }

        places.map { id -> tryAny(hand(seat), held, id, most = held) { whyNotLay(seat, it, id).orEmpty() } } + tryAny(hand(seat), held, discard) { whyNotDiscard(seat).orEmpty() }
    }

    override fun onward(state: HandsAndFeetState): HandsAndFeetState? = with(state) {
        when {
            step == Step.CUT && cutting.isEmpty() -> Random(seed).let { random ->
                copy(table = everyone.fold(table) { table, seat -> table.moveAll(drawn(seat), deck) }.shuffle(deck, random), seed = random.nextLong(), step = Step.GRAB, notice = grabbing)
            }
            step == Step.GRAB && everyone.none { table[grab(it)].isEmpty() } -> passed()
            step == Step.PLAY && table[discard].lastOrNull()?.isWild == true ->
                copy(table = table.moveAllUnder(discard, deck), notice = Notice("The wild card sends the discards under the draw pile")).settled()
            else -> null
        }
    }

    override fun outcome(state: HandsAndFeetState): Outcome? = if (state.step == Step.OVER && state.round == minimums.size) state.scores.outcome() else null

    override val stats: Stats<HandsAndFeetState> = Stats(
        sum("Clean books") { seat -> if (isRoundOver) after.closed(after.teamOf(seat)).first else null },
        sum("Dirty books") { seat -> if (isRoundOver) after.closed(after.teamOf(seat)).second else null },
        count("Went out") { seat -> isRoundOver && after.wentOut == seat },
        sum("Piles picked up") { seat ->
            when {
                (moveOf(seat) as? Move.Play)?.word == PICK_UP -> 1
                // Starting over takes back a pickup
                moveOf(seat) == startOver && after.mustDraw -> -1
                else -> null
            }
        },
        count("11–11 bonuses") { seat -> starts { seat in it.exact } },
        rounds = Rounds("round", points = HandsAndFeetState::scores) { isRoundOver },
    )

    private val Change<HandsAndFeetState>.isRoundOver get() = starts { it.step == Step.OVER }

    private fun HandsAndFeetState.book(id: PileId) = Book(table[id])

    private val HandsAndFeetState.everyone get() = seats(teams.sumOf { it.size })

    private val HandsAndFeetState.minimum get() = minimums[round - 1]

    private val HandsAndFeetState.taken get() = minOf(TAKEN, table[discard].size)

    private fun HandsAndFeetState.next(seat: Seat) = seat.after(everyone.size)

    private fun HandsAndFeetState.teamOf(seat: Seat) = teams.first { seat in it }

    private fun HandsAndFeetState.partner(seat: Seat) = teamOf(seat).singleOrNull { it != seat }

    private fun HandsAndFeetState.isInFoot(seat: Seat) = table[foot(seat)].isEmpty()

    /** How many clean and dirty books [team] has closed. */
    private fun HandsAndFeetState.closed(team: Set<Seat>): Pair<Int, Int> =
        books.getValue(team).map { book(it) }.filter { it.isClosed }.partition { it.isClean }.let { (clean, dirty) -> clean.size to dirty.size }

    /** Why the seat in turn may not discard yet, if it may not: a book is wrong, or its team's first play is short of the minimum. */
    private val HandsAndFeetState.fault: String? get() {
        val team = teamOf(turn)
        val places = books.getValue(team)
        val played = places.sumOf { id -> table[id].sumOf { it.points } }

        return places.firstNotNullOfOrNull { book(it).fault(began.table[it]) } ?: "$played of the $minimum points to lay down".takeIf { team !in laidDown && played in 1 until minimum }
    }

    /** As few cards as [seat] may keep to discard from in any case: one, or in its foot two. */
    private fun HandsAndFeetState.fewest(seat: Seat) = if (isInFoot(seat)) 2 else 1

    /**
     * Why [seat] may not be left [left] cards to discard from, with the table as [after] leaves it, if it may not: it keeps one to discard, and in its
     * foot two until it can go out, and it empties its hand only with its books right and the minimum met.
     */
    private fun HandsAndFeetState.whyNotKeep(seat: Seat, left: Int, after: () -> HandsAndFeetState): String? = when {
        left >= fewest(seat) -> null
        !isInFoot(seat) -> after().fault
        left == 0 -> "Keep a card to discard"
        else -> after().run { fault ?: whyNotGoOut(seat) }
    }

    private fun HandsAndFeetState.whyNotGoOut(seat: Seat): String? {
        val (clean, dirty) = closed(teamOf(seat))

        return when {
            clean < NEEDED || dirty < NEEDED -> TO_GO_OUT
            partner(seat) == null || asked == Asked.YES -> null
            asked == Asked.NO -> "Your partner said no"
            else -> "Ask your partner if you can go out"
        }
    }

    private fun HandsAndFeetState.whyNotPickUp(seat: Seat, pair: List<Int>, id: PileId): String? {
        val top = table[discard].last()
        val held = table[hand(seat)]

        return when {
            top.isThree -> "A three blocks the discards"
            mustDraw -> "Draw two, now that you've started over"
            pair.size != 2 || pair.any { held[it].rank != top.rank } -> "Pick up with two natural ${top.rank.plural}"
            !book(id).takes(top) -> "Those go in a book of ${top.rank.plural}"
            else -> whyNotKeep(seat, held.size - 3 + taken) { pickedUp(seat, pair, id) }
        }
    }

    private fun HandsAndFeetState.whyNotLay(seat: Seat, positions: List<Int>, id: PileId): String? {
        val held = table[hand(seat)]
        val book = book(id)
        val misfit = positions.map(held::get).firstOrNull { !book.takes(it) }

        return when {
            misfit?.isThree == true -> "Threes never go in books"
            misfit?.isWild == true -> "A closed book takes no more wild cards"
            misfit != null -> "That book is ${checkNotNull(book.rank).plural}"
            else -> whyNotKeep(seat, held.size - positions.size) { laidIn(seat, positions, id) }
        }
    }

    private fun HandsAndFeetState.whyNotDiscard(seat: Seat): String? = fault ?: whyNotKeep(seat, table[hand(seat)].size) { this }

    /** Where Start over goes back to from here on. */
    private fun HandsAndFeetState.settled() = copy(began = Laying(table, books, drawn))

    /** With [seat]'s team laid down once its books hold cards, which a turn can leave them holding only with the minimum met. */
    private fun HandsAndFeetState.layingDown(seat: Seat) = teamOf(seat).let { team -> if (books.getValue(team).any { table[it].isNotEmpty() }) copy(laidDown = laidDown + listOf(team)) else this }

    private fun HandsAndFeetState.flipping(seat: Seat): HandsAndFeetState {
        val flipped = copy(table = table.moveTop(deck, 1, drawn(seat)), cutting = cutting - seat)
        if (flipped.cutting.isNotEmpty()) return flipped

        fun flips(seat: Seat) = flipped.table[drawn(seat)]
        val most = everyone.maxOf { flips(it).size }
        val last = everyone.filter { flips(it).size == most }
        val high = last.maxOf { flips(it).last().rank }
        val highest = last.filter { flips(it).last().rank == high }

        return highest.singleOrNull()?.let { flipped.copy(starter = it, notice = Notice("flips the highest card and starts", it)) }
            ?: flipped.copy(cutting = highest.toSet(), notice = Notice("It's a tie, so ${highest.named} flip again"))
    }

    private fun HandsAndFeetState.grabbed(seat: Seat): HandsAndFeetState {
        val random = Random(seed)
        // A guess at how near a hand comes: exactly 22 one time in five, and never more than 4 off
        val off = random.nextInt(5) + random.nextInt(5) - 4
        val told = when {
            off > 0 -> "grabs ${GRABBED + off} and puts $off back"
            off < 0 -> "grabs ${GRABBED + off} and takes ${-off} more"
            else -> "grabs exactly $GRABBED: $EXACT points"
        }

        return copy(table = table.moveTop(deck, GRABBED, grab(seat)), seed = random.nextLong(), exact = if (off == 0) exact + seat else exact, notice = Notice(told, seat))
    }

    /** Each seat's grab, split in two, goes to the seat on its left as a hand and a foot, and the first discard is turned up. */
    private fun HandsAndFeetState.passed(): HandsAndFeetState {
        val passed = everyone.fold(table) { table, seat -> table.moveTop(grab(seat), GRABBED / 2, hand(next(seat))).moveAll(grab(seat), foot(next(seat))) }

        return copy(table = passed.moveTop(deck, 1, discard), step = Step.PLAY, notice = Notice("starts", starter)).turnTo(starter)
    }

    private fun HandsAndFeetState.dealtAgain() =
        shuffled(everyone.size, rules, seed, round + 1).copy(scores = scores, step = Step.GRAB, starter = next(starter), turn = next(starter), notice = grabbing)

    private fun HandsAndFeetState.draw(seat: Seat) = Move.Flip(deck, hand(seat), "Draw two").then { drawing(seat) }

    /** Two from the draw pile, once the discards but the newest five are turned under it, if it holds fewer. */
    private fun HandsAndFeetState.drawing(seat: Seat): HandsAndFeetState {
        val isShort = table[deck].size < 2
        val kept = (table[discard].size + table[deck].size - 2).coerceAtMost(TAKEN)
        val stocked = if (isShort) table.moveUnder(discard, (0 until table[discard].size - kept).toList(), deck) else table

        return copy(table = stocked.moveTop(deck, 2, hand(seat)), drawn = true, mustDraw = false, notice = Notice(if (isShort) "turns the discards over and draws two" else "draws two", seat)).settled()
    }

    private fun HandsAndFeetState.asking(seat: Seat): Choice<HandsAndFeetState>? = canIGoOut.then { copy(asked = Asked.ASKING, notice = Notice("asks, \"Can I go out?\"", seat)) }
        .takeIf { partner(seat) != null && isInFoot(seat) && table[hand(seat)].size >= 2 && asked == null }

    private fun HandsAndFeetState.answered(answer: Asked) = copy(asked = answer, notice = Notice(if (answer == Asked.YES) "says yes" else "says no", partner(turn)))

    /** A pair of the top discard's rank to any book that may take it. */
    private fun HandsAndFeetState.pickups(seat: Seat): List<Choice<HandsAndFeetState>> {
        val top = table[discard].lastOrNull()?.takeUnless { it.isWild } ?: return emptyList()
        val pairs = table[hand(seat)].positionsOf(top.rank).choose(2)

        return books.getValue(teamOf(seat)).flatMap { id -> pairs.map { Move.Play(hand(seat), it, id, word = PICK_UP) } }
            .filter { whyNotPickUp(seat, it.positions, it.to) == null }
            .map { play -> play.then { pickingUp(seat, it) } }
    }

    /** [seat]'s [pair] and the top discard in book [id], and the rest of the discards it takes in its hand. */
    private fun HandsAndFeetState.pickedUp(seat: Seat, pair: List<Int>, id: PileId) =
        copy(table = table.move(hand(seat), pair, id).moveTop(discard, 1, id).moveTop(discard, taken - 1, hand(seat)), drawn = true).filled(seat, id)

    private fun HandsAndFeetState.pickingUp(seat: Seat, play: Move.Play): HandsAndFeetState {
        val told = Notice("picks up the discards with two ${table[discard].last().rank.plural}", seat)
        val picked = pickedUp(seat, play.positions, play.to).copy(notice = told).wentIn(seat)

        // Once its team has laid down, a pickup can't be wrong, so it is not taken back
        return if (teamOf(seat) in laidDown) picked.settled() else picked
    }

    /**
     * Any cards that may be part of each book, keeping [fewest], and the plays that keep fewer where that is allowed: every card of a hand, which takes
     * the seat into its foot, or all but the last of a foot, which it goes out with.
     */
    private fun HandsAndFeetState.plays(seat: Seat): List<Choice<HandsAndFeetState>> {
        val held = table[hand(seat)]
        val most = held.size - fewest(seat)
        val fewer = (if (isInFoot(seat)) held.indices.map { kept -> held.indices - kept } else listOf(held.indices.toList())).filter { it.isNotEmpty() }

        return books.getValue(teamOf(seat)).flatMap { id ->
            val fitting = held.indices.filter { book(id).takes(held[it]) }
            val some = Move.Play(hand(seat), fitting, id, minOf(most, fitting.size)).takeIf { fitting.isNotEmpty() && most >= 1 }
            val last = fewer.filter { fitting.containsAll(it) && Book(table[id] + it.map(held::get)).fault(began.table[id]) == null }
                .map { Move.Play(hand(seat), it, id) }
                .filter { whyNotLay(seat, it.positions, id) == null }

            (listOfNotNull(some) + last).map { play -> play.then { laying(seat, it) } }
        }
    }

    /** [seat]'s cards at [positions] in book [id]. */
    private fun HandsAndFeetState.laidIn(seat: Seat, positions: List<Int>, id: PileId) = copy(table = table.move(hand(seat), positions, id)).filled(seat, id)

    private fun HandsAndFeetState.laying(seat: Seat, play: Move.Play): HandsAndFeetState {
        val cards = play.positions.map(table[hand(seat)]::get)
        val laid = laidIn(seat, play.positions, play.to)
        val book = laid.book(play.to)
        val told = if (book.isClosed && !book(play.to).isClosed) "closes a ${if (book.isClean) "clean" else "dirty"} book of ${checkNotNull(book.rank).plural}" else "lays ${cards.joinToString()}"

        return laid.copy(notice = Notice(told, seat)).wentIn(seat)
    }

    /** Once cards go to book [id]: squared up if it is closed, and another place for the team's next book if it was the empty one. */
    private fun HandsAndFeetState.filled(seat: Seat, id: PileId): HandsAndFeetState {
        val team = teamOf(seat)
        val places = books.getValue(team)
        val free = place(books.values.sumOf { it.size } + 1).takeIf { id == places.last() && it in table.ids }
        val squared = book(id).toTop?.let { table.move(id, listOf(it), hand(seat)).moveTop(hand(seat), 1, id) } ?: table

        return if (free == null) copy(table = squared) else copy(table = squared.owned(free, team.first()), books = books + (team to places + free))
    }

    /** Once [seat]'s hand is empty, it picks up its foot, from where its turn goes on or the next starts. */
    private fun HandsAndFeetState.wentIn(seat: Seat): HandsAndFeetState {
        if (table[hand(seat)].isNotEmpty() || isInFoot(seat)) return this

        return copy(table = table.moveAll(foot(seat), hand(seat)), notice = notice?.run { copy(text = "$text and picks up their foot") }).layingDown(seat).settled()
    }

    private fun HandsAndFeetState.startingOver() = copy(table = began.table, books = began.books, drawn = began.drew, mustDraw = !began.drew, notice = Notice("starts over", turn))

    private fun HandsAndFeetState.discards(seat: Seat): List<Choice<HandsAndFeetState>> =
        if (whyNotDiscard(seat) != null) emptyList() else table[hand(seat)].indices.map { at -> Move.Play(hand(seat), listOf(at), discard).then { discarding(seat, at) } }

    private fun HandsAndFeetState.discarding(seat: Seat, at: Int): HandsAndFeetState {
        val discarded = copy(table = table.move(hand(seat), listOf(at), discard), notice = Notice("discards the ${table[hand(seat)][at]}", seat)).layingDown(seat)

        return if (discarded.table[hand(seat)].isEmpty() && isInFoot(seat)) discarded.over(out = seat) else discarded.wentIn(seat).turnTo(next(seat))
    }

    /** The round is over once nobody can draw two, even where a lone discard could be picked up, which a seat short of the minimum could never play on from. */
    private fun HandsAndFeetState.turnTo(seat: Seat): HandsAndFeetState {
        val next = copy(turn = seat, drawn = false, mustDraw = false, asked = null).settled()

        return if (table[deck].size + table[discard].size >= 2) next else next.over(out = null)
    }

    private fun HandsAndFeetState.over(out: Seat?): HandsAndFeetState {
        val shown = everyone.fold(table) { table, seat -> table.moveAll(foot(seat), hand(seat)).turned(hand(seat), Faces.UP, PileLayout.ROW) }
        val told = out?.let { Notice("goes out!", it, Sound.CHEER) } ?: Notice("Nobody can draw two, so the round is over")

        return copy(table = shown, step = Step.OVER, wentOut = out, scores = scores.adding { points(it, out) }, notice = told)
    }

    /** What [team] scores in a round that [out] ended. */
    private fun HandsAndFeetState.points(team: Set<Seat>, out: Seat?): Int {
        val held = team.sumOf { seat -> (table[hand(seat)] + table[foot(seat)]).sumOf { it.points } }

        return books.getValue(team).sumOf { book(it).points } + (if (out in team) OUT else 0) + EXACT * exact.count { it in team } - held
    }
}
