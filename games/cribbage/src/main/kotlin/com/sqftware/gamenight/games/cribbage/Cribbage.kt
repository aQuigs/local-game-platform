package com.sqftware.gamenight.games.cribbage

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Peg
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** What the table is doing: cutting for the deal, waiting for it, laying cards away in the crib, cutting the starter, playing, or counting the hands. */
enum class Step { CUT, DEAL, LAY_AWAY, STARTER, PLAY, SHOW }

/** [points] that [seat] has scored and is yet to peg. In the show there may be none. */
data class Due(val seat: Seat, val points: Int)

data class CribbageState(
    val table: Table,
    val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** The holes that each side's two pegs are in, of which the farther is its score. */
    val pegs: Map<Set<Seat>, List<Int>>,
    val step: Step = Step.CUT,
    val dealer: Seat = Seat(0),
    /** The four cards each seat kept, which are counted once they have all been played. */
    val kept: Map<Seat, List<Card>> = emptyMap(),
    val turn: Seat = Seat(0),
    /** Who has said go in this count. */
    val gone: Set<Seat> = emptySet(),
    val due: Due? = null,
    /** The hands and the crib yet to be counted, of which the first lies face up. */
    val toCount: List<PileId> = emptyList(),
    val said: Notice? = null,
) {
    val seats: List<Seat> get() = pegs.keys.flatten().sortedBy { it.index }

    val scores: Scores get() = pegs.mapValues { it.value.max() }
}

/** Cribbage: cards are played to a count of 31, and then counted as hands, for points that each side pegs on a board. */
object Cribbage : CardGame<CribbageState> {
    val targetOption = RuleOption.Pick("cribbage.target", "Points that win the game", choices = listOf(61, 121), default = 121)

    override val name = "Cribbage"
    override val players = 2..4
    override val options = listOf(targetOption)
    override val inPlay = MidGame(25)
    override val hasHands = true

    private const val HAND = 4
    private const val MOST = 31

    /** A side this far short of the end is skunked. */
    private const val SKUNK = 30

    private val tracks = listOf("Red", "Blue", "Green")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to peg ${rules[targetOption]} points around the board. Four play as two sides, with partners across from each other.",
        "Cut for the deal: the lowest card deals first. Two players get six cards each and lay two away face down. Three or four get five and lay one away. " +
            "Those cards are the crib, an extra hand for the dealer. Then the deck is cut to turn up the starter. If it's a jack, the dealer pegs 2.",
        "Now take turns playing a card, adding up as you go. Face cards count 10 and aces 1. The count can't go over $MOST: if you can't play, say go. " +
            "When nobody can, whoever played last pegs 1, or 2 if they hit $MOST exactly, and the count starts over.",
        "Along the way, peg 2 for making the count 15, 2 for matching the last card, 6 for a third alike, 12 for a fourth, and 1 a card for three or more in a row, in any order.",
        "Once every card is played, count your hand along with the starter: 2 for each set of cards that adds up to 15, 2 for each pair, 1 a card for each run of three or more, " +
            "4 if your hand is all one suit, or 5 if the starter is too, and 1 for the jack of the starter's suit. The dealer counts last, and then counts the crib.",
        "The first to the end wins on the spot. Lose by more than $SKUNK and you've been skunked.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    /** The card a seat cut for the deal. */
    fun cut(seat: Seat) = PileId("drawn", seat)

    /** The dealer's. */
    val crib = PileId("crib")

    val deck = PileId("deck")
    val starter = PileId("turnedUp")

    /** The cards of this count, and those of the ones before it. */
    val played = PileId("played")
    val spent = PileId("spent")

    val board = PileId("board")

    val deal = Move.Say("Deal")
    val go = Move.Say("Go")
    val nothing = Move.Say("No points")

    fun peg(points: Int) = Move.Say("Peg $points", listOf(board))

    override fun start(players: Int, rules: Rules, seed: Long): CribbageState {
        val random = Random(seed)
        val sides = if (players == 4) partners else seats(players).map { setOf(it) }
        val piles = buildMap {
            for (seat in seats(players)) {
                put(hand(seat), Pile(emptyList(), Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(cut(seat), Pile(emptyList(), Faces.UP, "Cut", PileLayout.ROW, PilePlace.InMiddle))
            }
            put(crib, Pile(emptyList(), Faces.DOWN, "Crib"))
            put(deck, Pile(standardDeck().shuffled(random), Faces.DOWN, "Deck"))
            put(starter, Pile(emptyList(), Faces.UP, "Starter"))
            put(spent, Pile(emptyList(), Faces.DOWN, "Played"))
            put(played, Pile(emptyList(), Faces.UP, "Count", PileLayout.ROW, PilePlace.InMiddle))
        }

        return CribbageState(Table(piles), rules, random.nextLong(), pegs = sides.associateWith { listOf(-1, 0) })
    }

    override fun table(state: CribbageState) = state.table

    override fun teams(players: Int, rules: Rules) = if (players == 4) teamsAcross(2, each = 2) else null

    override fun teams(state: CribbageState) = state.pegs.keys.filter { it.size > 1 }

    override fun hasLowAces(state: CribbageState) = true

    // The crib lies face down
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.to != crib

    /** The piles that hold nothing are left out, but for those cards are about to go to or have just left. */
    override fun view(state: CribbageState, seat: Seat): TableView {
        val whole = super.view(state, seat)
        val kept = listOf(played) + when (state.step) {
            Step.CUT -> listOf(cut(seat))
            Step.LAY_AWAY -> listOf(crib)
            Step.STARTER -> listOf(starter)
            Step.PLAY -> state.seats.map(::hand)
            Step.DEAL, Step.SHOW -> emptyList()
        }
        val piles = whole.piles.filter { it.pieces.isNotEmpty() || it.id in kept }.map { if (it.id == played && state.count > 0) it.copy(tally = "${state.count}") else it }
        val pegs = state.pegs.values.flatMapIndexed { track, holes -> holes.map { Peg(track, it) } }

        return whole.copy(piles = piles + PileView(board, "Board", PileLayout.ROW, pegs, kind = PieceKind.PEG))
    }

    override fun notice(state: CribbageState, seat: Seat): Notice? = outcome(state)?.let { state.lastWord(it) } ?: state.said ?: when (state.step) {
        Step.CUT -> Notice("Cut for the deal: low card deals")
        Step.LAY_AWAY -> Notice("Lay ${if (state.seats.size == 2) "two cards" else "a card"} away in the crib")
        else -> null
    }

    override fun facts(state: CribbageState, seat: Seat): List<Fact> = buildList {
        state.scores.entries.forEachIndexed { track, (side, score) -> add(Fact(tracks[track], "$score", side)) }
        if (state.step != Step.CUT) {
            add(Fact("Dealer", seats = setOf(state.dealer)))
        }
    }

    override fun choices(state: CribbageState, seat: Seat): List<Choice<CribbageState>> = when {
        state.due != null -> if (seat == state.due.seat) listOf((if (state.due.points == 0) nothing else peg(state.due.points)).then { state.pegged() }) else emptyList()
        state.step == Step.CUT -> if (state.table[cut(seat)].isEmpty()) listOf(Move.Flip(deck, cut(seat), "Cut").then { state.cutting(seat) }) else emptyList()
        state.step == Step.DEAL -> if (seat == state.dealer) listOf(deal.then { state.dealt() }) else emptyList()
        state.step == Step.LAY_AWAY -> state.layings(seat)
        seat != state.turn -> emptyList()
        state.step == Step.STARTER -> listOf(Move.Flip(deck, starter, "Cut").then { state.started() })
        else -> state.plays(seat)
    }

    /** Any card of its hand for the count, which is dropped if by then it would take that past 31. The turn is the next seat's while the last one pegs. */
    override fun premoves(state: CribbageState, seat: Seat): List<Premove> =
        if (state.step != Step.PLAY || seat == (state.due?.seat ?: state.turn)) emptyList() else state.table[hand(seat)].indices.map { Premove(Move.Play(hand(seat), listOf(it), played)) }

    /** Those who cut alike cut again. */
    override fun onward(state: CribbageState): CribbageState? = if (state.step == Step.CUT && state.haveAllCut) state.shuffled().copy(said = null) else null

    override fun outcome(state: CribbageState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    override val stats: Stats<CribbageState> = Stats(
        sum("Pegged in play") { seat -> scored(seat) { it.step == Step.PLAY } },
        sum("Points in hands") { seat -> scored(seat) { it.toCount.firstOrNull() == hand(seat) } },
        sum("Points in cribs") { seat -> scored(seat) { it.toCount.firstOrNull() == crib } },
        most("Best hand") { seat -> scored(seat) { it.toCount.firstOrNull() == hand(seat) } },
        fewest("Worst hand") { seat -> scored(seat) { it.toCount.firstOrNull() == hand(seat) } },
        count("Times said go") { seat -> moveOf(seat) == go },
        rounds = Rounds("hand", points = CribbageState::scores) { before.step != Step.CUT && starts { it.step == Step.DEAL || outcome(it) != null } },
    )

    /** The points that [seat] pegs by this, if they are for what [isFor] says. */
    private fun Change<CribbageState>.scored(seat: Seat, isFor: (CribbageState) -> Boolean): Int? = before.due?.points?.takeIf { this.seat == seat && isFor(before) }

    private fun CribbageState.lastWord(outcome: Outcome): Notice {
        val word = outcome.lastWord()
        val isSkunk = scores.values.sortedDescending()[1] < rules[targetOption] - SKUNK

        return if (isSkunk) word.copy(text = "${word.text} with a skunk") else word
    }

    private val CribbageState.haveAllCut get() = seats.all { table[cut(it)].isNotEmpty() }

    private val CribbageState.count get() = table[played].sumOf { it.worth }

    private fun CribbageState.shuffled(): CribbageState {
        val random = Random(seed)

        return copy(table = table.gathered(deck).shuffle(deck, random), seed = random.nextLong())
    }

    private fun CribbageState.cutting(seat: Seat): CribbageState {
        val after = copy(table = table.moveTop(deck, 1, cut(seat)))
        if (!after.haveAllCut) {
            return after
        }

        val lowest = placedByLowest(seats.size) { after.table[cut(it)].single().rank.aceLow }.places.first()
        val dealer = lowest.singleOrNull() ?: return after.copy(said = Notice("It's a tie, so cut again"))

        return after.copy(step = Step.DEAL, dealer = dealer, said = Notice("cut the lowest card and deals", dealer))
    }

    private fun CribbageState.dealt(): CribbageState {
        val fresh = shuffled()
        val each = if (seats.size == 2) HAND + 2 else HAND + 1
        val laid = fresh.table.turned(crib, Faces.DOWN, PileLayout.STACK).owned(crib, dealer)
        val turned = seats.fold(laid) { table, seat -> table.turned(hand(seat), Faces.OWNER, PileLayout.SPREAD) }
        val dealt = turned.dealt(deck, seats.inTurnAfter(dealer).map(::hand), each)

        return fresh.copy(
            // Three would lay away too few
            table = if (seats.size == 3) dealt.moveTop(deck, 1, crib) else dealt,
            step = Step.LAY_AWAY,
            turn = seats.inTurnAfter(dealer).first(),
            said = null,
        )
    }

    private fun CribbageState.layings(seat: Seat): List<Choice<CribbageState>> {
        val over = table[hand(seat)].size - HAND

        return if (over == 0) emptyList() else table[hand(seat)].indices.toList().choose(over).map { Move.Play(hand(seat), it, crib, word = "Lay away").then { lay -> laidAway(lay) } }
    }

    private fun CribbageState.laidAway(lay: Move.Play): CribbageState {
        val laid = copy(table = table.move(lay.from, lay.positions, lay.to))

        return if (seats.all { laid.table[hand(it)].size == HAND }) laid.copy(step = Step.STARTER, kept = seats.associateWith { laid.table[hand(it)] }) else laid
    }

    private fun CribbageState.started(): CribbageState {
        val turned = copy(table = table.moveTop(deck, 1, starter), step = Step.PLAY)
        val heels = if (turned.table[starter].single().rank == Rank.JACK) listOf(Points("a jack", 2)) else emptyList()

        return turned.scoring(dealer, heels)
    }

    private fun CribbageState.canPlay(card: Card) = count + card.worth <= MOST

    private fun CribbageState.plays(seat: Seat): List<Choice<CribbageState>> {
        val held = table[hand(seat)]

        return held.indices.filter { canPlay(held[it]) }.map { Move.Play(hand(seat), listOf(it), played).then { play -> playing(seat, play) } }
            .ifEmpty { listOf(go.then { saidGo(seat) }) }
    }

    private fun CribbageState.playing(seat: Seat, play: Move.Play): CribbageState {
        val laid = copy(table = table.move(play.from, play.positions, play.to), said = null)
        val forLast = if (laid.isCountOver && laid.count < MOST) listOf(lastCard) else emptyList()

        return laid.copy(turn = laid.nextAfter(seat) ?: seat).scoring(seat, pegged(laid.table[played]) + forLast)
    }

    private fun CribbageState.saidGo(seat: Seat): CribbageState {
        val said = copy(gone = gone + seat, said = Notice("says go", seat))
        val next = said.nextAfter(seat)

        return if (next == null) said.scoring(checkNotNull(last), listOf(lastCard)) else said.copy(turn = next)
    }

    private val lastCard = Points("the last card", 1)

    /** Who played the last card of this count. */
    private val CribbageState.last: Seat? get() = table[played].lastOrNull()?.let { card -> seats.first { card in kept.getValue(it) } }

    /** Whether nobody can add to this count, so that it starts over once its last points are pegged. */
    private val CribbageState.isCountOver: Boolean get() = last?.let { nextAfter(it) == null } ?: false

    /** Who plays or says go next, until the count is over: whoever played last has no need to say go. */
    private fun CribbageState.nextAfter(seat: Seat): Seat? =
        seats.inTurnAfter(seat).firstOrNull { it !in gone && table[hand(it)].isNotEmpty() }?.takeUnless { count == MOST || it == last && table[hand(it)].none { card -> canPlay(card) } }

    private fun CribbageState.scoring(seat: Seat, points: List<Points>): CribbageState {
        val what = points.joinToString(", ") { "${it.points} for ${it.of}" }

        return if (points.isEmpty()) this else copy(due = Due(seat, points.sumOf { it.points }), said = Notice("gets $what", seat))
    }

    /** The peg behind jumps over the one ahead. */
    private fun CribbageState.pegged(): CribbageState {
        val (seat, points) = checkNotNull(due)
        val side = pegs.keys.first { seat in it }
        val holes = pegs.getValue(side)
        val ahead = minOf(holes.max() + points, rules[targetOption])
        val moved = if (points == 0) holes else holes.map { if (it == holes.min()) ahead else it }
        val pegged = copy(pegs = pegs + (side to moved), due = null)

        return when {
            outcome(pegged) != null -> pegged
            step == Step.SHOW -> pegged.copy(toCount = toCount.drop(1)).counting()
            isCountOver -> pegged.startingOver()
            else -> pegged
        }
    }

    private fun CribbageState.startingOver(): CribbageState {
        val over = copy(table = table.moveAll(played, spent), gone = emptySet())
        val next = seats.inTurnAfter(checkNotNull(last)).firstOrNull { table[hand(it)].isNotEmpty() }

        return if (next != null) over.copy(turn = next) else over.showing()
    }

    /** Everyone takes back the cards they played. */
    private fun CribbageState.showing(): CribbageState {
        val inTurn = seats.inTurnAfter(dealer)
        val taken = inTurn.fold(table) { table, seat -> table.move(spent, table[spent].indices.filter { table[spent][it] in kept.getValue(seat) }, hand(seat)) }

        return copy(table = taken, step = Step.SHOW, toCount = inTurn.map(::hand) + crib).counting()
    }

    private fun CribbageState.counting(): CribbageState {
        val pile = toCount.firstOrNull() ?: return copy(step = Step.DEAL, dealer = seats.inTurnAfter(dealer).first())
        val seat = pile.seat ?: dealer
        val points = counted(table[pile], table[starter].single(), isCrib = pile == crib)

        // As a player counts out loud, each with what it all comes to so far
        val sums = points.map { it.points }.runningReduce(Int::plus)
        val what = points.zip(sums) { each, sum -> "${each.of} $sum" }.ifEmpty { listOf("no points") }.joinToString(", ")

        return copy(
            table = table.turned(pile, Faces.UP, PileLayout.ROW),
            due = Due(seat, points.sumOf { it.points }),
            said = Notice("counts ${if (pile == crib) "the crib: " else ""}$what", seat),
        )
    }
}
