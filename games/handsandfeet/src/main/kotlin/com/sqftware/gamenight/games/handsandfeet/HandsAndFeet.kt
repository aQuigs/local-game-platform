package com.sqftware.gamenight.games.handsandfeet

import com.sqftware.gamenight.cards.Asked
import com.sqftware.gamenight.cards.Book
import com.sqftware.gamenight.cards.BookGame
import com.sqftware.gamenight.cards.BookState
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Laying
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.isWild
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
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
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.pairs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What the table is doing: flipping for who starts the first round, grabbing the cards for a round, playing it, or done with it. */
enum class Step { CUT, GRAB, PLAY, OVER }

@Serializable
data class HandsAndFeetState(
    override val table: Table,
    val rules: Rules,
    /** Feeds each shuffle and grab. */
    val seed: Long,
    override val scores: Scores,
    override val books: Map<Set<Seat>, List<PileId>>,
    val round: Int = 1,
    val step: Step = Step.PLAY,
    /** Who has yet to flip a card for the start. */
    val cutting: Set<Seat> = emptySet(),
    val starter: Seat = Seat(0),
    override val turn: Seat = starter,
    override val began: Laying = Laying(table, books, drew = false),
    override val drawn: Boolean = false,
    /** Whether it took back a pickup, and so draws. */
    val mustDraw: Boolean = false,
    override val asked: Asked? = null,
    /** In a turn that is over, or that took a seat into its foot. */
    override val laidDown: Set<Set<Seat>> = emptySet(),
    /** Who grabbed exactly 22 this round. */
    val exact: Set<Seat> = emptySet(),
    val wentOut: Seat? = null,
    override val notice: Notice? = null,
) : BookState

/** Hands and Feet: books of one rank, laid alone or with a partner from a hand and then a foot of 11 cards, over four rounds. */
object HandsAndFeet : BookGame<HandsAndFeetState>(words) {
    val partnersOption = RuleOption.Switch("handsandfeet.partners", "Partners", default = true)

    override val name = "Hands and Feet"
    override val overview = "A big, friendly cousin of canasta. Everyone has two sets of cards, a hand to play first and a foot waiting under it."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = HandsAndFeetState.serializer()
    override val wire = 60
    override val players = 2..6
    override val options = listOf(partnersOption, showMoves)
    override val inPlay = MidGame(90, deal = 3)

    internal const val GRABBED = 22
    internal const val TAKEN = 5
    internal const val NEEDED = 3
    internal const val OUT = 300
    internal const val EXACT = 100

    // A team never needs more in practice, and one that runs out simply starts no new book
    private const val PLACES_PER_TEAM = 24
    internal val minimums = listOf(50, 90, 120, 150)

    internal const val PICK_UP = "Pick up"
    private val grabbing = Notice("Grab about 22 cards")
    private const val TO_GO_OUT = "Close $NEEDED clean and $NEEDED dirty books to go out"

    fun foot(seat: Seat) = PileId("foot", seat)

    fun grab(seat: Seat) = PileId("grab", seat)

    fun drawn(seat: Seat) = PileId("drawn", seat)

    override fun howToPlay(rules: Rules) = lessons(rules)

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

    private fun sides(players: Int, rules: Rules): List<Set<Seat>> =
        if (rules[partnersOption] && players in setOf(4, 6)) pairs(players) else seats(players).map(::setOf)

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
        val (bookPiles, places) = placed(teams, books, PLACES_PER_TEAM)
        val piles = buildMap {
            put(HandsAndFeet.deck, Pile(deck, Faces.DOWN, "Draw pile"))
            put(HandsAndFeet.discard, Pile(discard, Faces.UP, "Discard", PileLayout.ROW))
            for (seat in seats(hands.size)) {
                put(drawn(seat), Pile(emptyList(), Faces.UP, "", PileLayout.ROW, PilePlace.InMiddle))
                put(grab(seat), Pile(emptyList(), Faces.DOWN, ""))
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(foot(seat), Pile(feet[seat.index], Faces.DOWN, "Foot"))
            }
            putAll(bookPiles)
        }
        return HandsAndFeetState(Table(piles), rules, seed, teams.associateWith { 0 }, places, round, laidDown = places.filterValues { it.size > 1 }.keys)
    }

    override fun teams(players: Int, rules: Rules) = sides(players, rules).size.takeIf { it < players }?.let { teamsAcross(it, each = 2) }

    // By their seats, or everyone's would all be kept in view for that moment alone. Not in the state, as a paused game has to come out as it was
    override fun view(state: HandsAndFeetState, seat: Seat): TableView {
        val view = super.view(state, seat)

        return view.copy(piles = view.piles.map { if (it.place == PilePlace.InMiddle && it.id.seat != null) it.copy(place = PilePlace.AtSeat) else it })
    }

    override fun notice(state: HandsAndFeetState, seat: Seat): Notice? =
        outcome(state)?.lastWord() ?: state.takeIf { it.step == Step.PLAY && seat == it.turn }?.fault?.let(::Notice) ?: state.notice

    override fun facts(state: HandsAndFeetState, seat: Seat): List<Fact> = with(state) {
        listOf(Fact("Round", "$round of ${minimums.size}")) + scores.facts() + teams.flatMap { team ->
            val (clean, dirty) = tally(team)

            when {
                step == Step.OVER -> listOf(Fact("This round", "${points(team, wentOut)}", team))
                step != Step.PLAY -> emptyList()
                team in laidDown -> listOf(Fact("Clean", "$clean", team), Fact("Dirty", "$dirty", team))
                else -> listOf(Fact("Lay down", "${minimum(team)}", team))
            }
        }
    }

    override fun HandsAndFeetState.kept(seat: Seat) = when (step) {
        Step.CUT -> cutting.map(::drawn)
        Step.GRAB -> everyone.map(::grab)
        Step.PLAY -> listOf(discard, books.getValue(teamOf(seat)).last())
        Step.OVER -> emptyList()
    }

    override fun choices(state: HandsAndFeetState, seat: Seat): List<Choice<HandsAndFeetState>> = with(state) {
        when (step) {
            Step.CUT -> if (seat in cutting) listOf(Move.Flip(deck, drawn(seat), "Flip").then { flipping(seat) }) else emptyList()
            Step.GRAB -> if (table[grab(seat)].isEmpty()) listOf(Move.Flip(deck, grab(seat), "Grab").then { grabbed(seat) }) else emptyList()
            Step.OVER -> listOf(nextRound.together { dealtAgain() })
            Step.PLAY -> playing(seat)
        }
    }

    override fun tries(state: HandsAndFeetState, seat: Seat): List<Try> = if (state.step == Step.PLAY) state.trying(seat) else emptyList()

    override fun onward(state: HandsAndFeetState): HandsAndFeetState? = with(state) {
        when {
            step == Step.CUT && cutting.isEmpty() -> everyone.fold(table) { table, seat -> table.moveAll(drawn(seat), deck) }.shuffled(deck, seed).let { (table, seed) ->
                copy(table = table, seed = seed, step = Step.GRAB, notice = grabbing)
            }
            step == Step.GRAB && everyone.none { table[grab(it)].isEmpty() } -> passed()
            step == Step.PLAY && table[discard].lastOrNull()?.isWild == true ->
                copy(table = table.moveAllUnder(discard, deck), notice = Notice("The wild card sends the discards under the draw pile")).settled()
            else -> null
        }
    }

    override fun outcome(state: HandsAndFeetState): Outcome? = if (state.step == Step.OVER && state.round == minimums.size) state.scores.outcome() else null

    override val stats: Stats<HandsAndFeetState> = Stats(
        sum("Clean books") { seat -> if (isRoundOver) after.tally(after.teamOf(seat)).first else null },
        sum("Dirty books") { seat -> if (isRoundOver) after.tally(after.teamOf(seat)).second else null },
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

    override fun HandsAndFeetState.having(
        table: Table,
        books: Map<Set<Seat>, List<PileId>>,
        began: Laying,
        drawn: Boolean,
        asked: Asked?,
        laidDown: Set<Set<Seat>>,
        notice: Notice?,
    ) = copy(table = table, books = books, began = began, drawn = drawn, asked = asked, laidDown = laidDown, notice = notice)

    override fun bookOf(cards: List<Card>): Book = HandsAndFeetBook(cards)

    override fun HandsAndFeetState.minimum(team: Set<Seat>) = minimums[round - 1]

    private val HandsAndFeetState.taken get() = minOf(TAKEN, table[discard].size)

    private fun HandsAndFeetState.isInFoot(seat: Seat) = table[foot(seat)].isEmpty()

    /** How many clean and dirty books [team] has closed. */
    private fun HandsAndFeetState.tally(team: Set<Seat>): Pair<Int, Int> = closed(team).partition { it.isClean }.let { (clean, dirty) -> clean.size to dirty.size }

    /** One to discard, and in its foot two. */
    override fun HandsAndFeetState.fewest(seat: Seat) = if (isInFoot(seat)) 2 else 1

    /** It empties its hand only with its books right and the minimum met, and keeps two in its foot until it can go out. */
    override fun HandsAndFeetState.whyNotSoFew(seat: Seat): String? = when {
        !isInFoot(seat) -> fault
        table[hand(seat)].isEmpty() -> "Keep a card to discard"
        else -> fault ?: whyNotGoOut(seat)
    }

    private fun HandsAndFeetState.whyNotGoOut(seat: Seat): String? {
        val (clean, dirty) = tally(teamOf(seat))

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
            refusal(id, top) != null -> "Those go in a book of ${top.rank.plural}"
            else -> whyNotLeave(seat, held.size - 3 + taken) { pickedUp(seat, pair, id) }
        }
    }

    override fun HandsAndFeetState.whyNotDiscard(seat: Seat): String? = fault ?: whyNotLeave(seat, table[hand(seat)].size) { this }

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

    override fun HandsAndFeetState.draw(seat: Seat) = Move.Flip(deck, hand(seat), "Draw two").then { drawing(seat) }

    /** Two from the draw pile, once the discards but the newest five are turned under it, if it holds fewer. */
    private fun HandsAndFeetState.drawing(seat: Seat): HandsAndFeetState {
        val isShort = table[deck].size < 2
        val kept = (table[discard].size + table[deck].size - 2).coerceAtMost(TAKEN)
        val stocked = if (isShort) table.moveUnder(discard, (0 until table[discard].size - kept).toList(), deck) else table

        return copy(table = stocked.moveTop(deck, 2, hand(seat)), drawn = true, mustDraw = false, notice = Notice(if (isShort) "turns the discards over and draws two" else "draws two", seat)).settled()
    }

    override fun HandsAndFeetState.mayAsk(seat: Seat) = isInFoot(seat) && table[hand(seat)].size >= 2

    /** A pair of the top discard's rank to any book that may take it. */
    override fun HandsAndFeetState.pickups(seat: Seat): List<Choice<HandsAndFeetState>> {
        val top = table[discard].lastOrNull()?.takeUnless { it.isWild } ?: return emptyList()
        val pairs = table[hand(seat)].positionsOf(top.rank).choose(2)

        return books.getValue(teamOf(seat)).flatMap { id -> pairs.map { Move.Play(hand(seat), it, id, word = PICK_UP) } }
            .filter { whyNotPickUp(seat, it.positions, it.to) == null }
            .map { play -> play.then { pickingUp(seat, it) } }
    }

    override fun HandsAndFeetState.pickupTries(seat: Seat): List<Try> {
        if (table[discard].lastOrNull()?.isWild != false) return emptyList()

        return books.getValue(teamOf(seat)).map { id -> tryAny(hand(seat), table[hand(seat)].size, id, most = 2, word = PICK_UP, always = true) { whyNotPickUp(seat, it, id).orEmpty() } }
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

    override fun HandsAndFeetState.laid(seat: Seat) = wentIn(seat)

    /** Once [seat]'s hand is empty, it picks up its foot, from where its turn goes on or the next starts. */
    private fun HandsAndFeetState.wentIn(seat: Seat): HandsAndFeetState {
        if (table[hand(seat)].isNotEmpty() || isInFoot(seat)) return this

        return copy(table = table.moveAll(foot(seat), hand(seat)), notice = notice?.run { copy(text = "$text and picks up their foot") }).layingDown(seat).settled()
    }

    override fun HandsAndFeetState.startedOver() = copy(mustDraw = !drawn)

    override fun HandsAndFeetState.discarding(seat: Seat, at: Int): HandsAndFeetState {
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
