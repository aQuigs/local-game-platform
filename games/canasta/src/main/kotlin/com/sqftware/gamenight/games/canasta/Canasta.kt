package com.sqftware.gamenight.games.canasta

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
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.pairs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tieAt
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What turns on how many play: the cards in a hand, how many a turn draws, the canastas that let a team go out, and the packs. */
internal class Setup(val hand: Int, val draws: Int, val canastas: Int, val packs: Int)

@Serializable
data class CanastaState(
    override val table: Table,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    override val scores: Scores,
    override val books: Map<Set<Seat>, List<PileId>>,
    val dealer: Seat,
    override val turn: Seat,
    /** How many cards lay in each meld of the team in turn as its turn began. */
    val before: Map<PileId, Int> = emptyMap(),
    override val began: Laying = Laying(table, books, drew = false),
    override val drawn: Boolean = false,
    /** Whether the seat in turn has laid the top discard, and has yet to earn the rest of the pile. */
    val isTaking: Boolean = false,
    override val asked: Asked? = null,
    override val laidDown: Set<Set<Seat>> = emptySet(),
    /** Who has laid cards in a turn that is over, and so can't go out concealed. */
    val melded: Set<Seat> = emptySet(),
    val isOver: Boolean = false,
    val wentOut: Seat? = null,
    override val notice: Notice? = null,
) : BookState

/** Canasta, by the classic rules: melds of one rank, laid alone or with a partner, and a pile of discards that is taken whole. Seven cards are a canasta, without which nobody goes out. */
object Canasta : BookGame<CanastaState>(words) {
    val alwaysFrozen = RuleOption.Switch("canasta.alwaysFrozen", "Discard pile always frozen", default = false)
    val targetOption = RuleOption.Pick("canasta.target", "Points to win", choices = listOf(3_000, 5_000, 7_500), default = 5_000)

    override val name = "Canasta"
    override val overview = "Rummy for teams, with two packs and wild cards. Build sets of seven or more, called canastas, and scoop up the whole discard pile when you can."
    override val traits = Traits(Length.LONG, Difficulty.MODERATE)
    override val serializer = CanastaState.serializer()
    override val wire = 165
    override val players = 2..6
    override val options = listOf(targetOption, alwaysFrozen, showMoves)
    override val inPlay = MidGame(60)

    internal const val OUT = 100
    internal const val CONCEALED = 200
    internal const val RED_THREE = 100

    // One for each rank from 4 to ace, for black threes and for the next
    private const val PLACES_PER_TEAM = 13

    internal const val TAKE = "Take the pile"
    internal val endHand = Move.Say("End the hand")

    internal fun setup(players: Int) = when (players) {
        2 -> Setup(hand = 15, draws = 2, canastas = 2, packs = 2)
        3 -> Setup(hand = 13, draws = 2, canastas = 1, packs = 2)
        4 -> Setup(hand = 11, draws = 1, canastas = 1, packs = 2)
        else -> Setup(hand = 13, draws = 1, canastas = 2, packs = 3)
    }

    /** What the first melds of a team at this [score] have to come to, by the score that each is from. */
    internal val openings = mapOf(3_000 to 120, 1_500 to 90, 0 to 50, Int.MIN_VALUE to 15)

    private fun opening(score: Int) = openings.entries.first { score >= it.key }.value

    /** What so [many] red threes of so many [packs] come to: twice as much each once there are more than one a pack and one. */
    internal fun redThrees(many: Int, packs: Int) = many * RED_THREE * if (many > packs + 1) 2 else 1

    /** The red threes of a [team]. */
    fun threes(team: Set<Seat>) = PileId("kept${team.first().index}")

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun worths(rules: Rules) = listOf(
        worth("Joker", "50", Card(Rank.JOKER, Suit.SPADES)),
        worth("Ace or two", "20", Card(Rank.ACE, Suit.HEARTS), Card(Rank.TWO, Suit.CLUBS)),
        worth("8 to king", "10", Card(Rank.EIGHT, Suit.DIAMONDS), Card(Rank.KING, Suit.SPADES)),
        worth("4 to 7, black three", "5", Card(Rank.FOUR, Suit.CLUBS), Card(Rank.SEVEN, Suit.HEARTS), Card(Rank.THREE, Suit.SPADES)),
        worth("Red three", "$RED_THREE", Card(Rank.THREE, Suit.HEARTS)),
        worth("Four red threes, 2 to 4 players", "${redThrees(4, packs = 2)}"),
        worth("Five or six, 6 players", "${redThrees(5, packs = 3).grouped} or ${redThrees(6, packs = 3).grouped}"),
        worth("Natural canasta", "$NATURAL"),
        worth("Mixed canasta", "$MIXED"),
        worth("Going out", "$OUT"),
        worth("Going out concealed", "$CONCEALED"),
    ) + openings.entries.reversed().map { (from, points) -> worth(if (from < 0) "First melds below 0" else "First melds from ${from.grouped}", "$points") }

    /** Five can't pair up, so one of them sits out. */
    override fun teams(players: Int, rules: Rules) = if (players < 4) null else teamsAcross(players / 2, each = 2)

    override fun start(players: Int, rules: Rules, seed: Long) = dealt(players, rules, seed, dealer = Seat(0))

    private fun dealt(players: Int, rules: Rules, seed: Long, dealer: Seat): CanastaState {
        val random = Random(seed)
        val setup = setup(players)
        val squared = deal(List(players) { emptyList() }, deck = pack(setup.packs, jokers = true).shuffled(random), rules = rules, seed = random.nextLong(), dealer = dealer)
        val dealt = squared.table.dealt(deck, seats(players).inTurnAfter(dealer).map(::hand), setup.hand)
        val turnedUp = generateSequence(dealt.moveTop(deck, 1, discard)) { it.moveTop(deck, 1, discard) }.first { table -> table[discard].last().run { !isWild && !isRedThree } }

        return squared.copy(table = turnedUp, notice = Notice("starts", squared.turn)).settled()
    }

    /** A hand from cards as given, bottom card first, with the [melds] and [threes] of each team laid and the seat after the [dealer] to play, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        melds: List<List<List<Card>>> = emptyList(),
        threes: List<List<Card>> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
        dealer: Seat = Seat(hands.lastIndex),
    ): CanastaState {
        val everyone = seats(hands.size)
        val teams = if (hands.size < 4) everyone.map(::setOf) else pairs(hands.size)
        val (meldPiles, places) = placed(teams, melds, PLACES_PER_TEAM)
        val piles = mapOf(Canasta.deck to Pile(deck, Faces.DOWN, "Draw pile"), Canasta.discard to Pile(discard, Faces.UP, "Discards")) +
            everyone.associate { hand(it) to Pile(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } +
            teams.withIndex().associate { (index, team) -> threes(team) to Pile(threes.getOrElse(index) { emptyList() }, Faces.UP, "Red threes", PileLayout.ROW, PilePlace.Owned(team.first())) } +
            meldPiles
        return CanastaState(Table(piles), rules, seed, teams.associateWith { 0 }, places, dealer, turn = everyone.inTurnAfter(dealer).first(), laidDown = places.filterValues { it.size > 1 }.keys).run { copy(before = lying(teamOf(turn))) }
    }

    override fun notice(state: CanastaState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: with(state) {
        if (isOver) scores.tieAt(rules[targetOption], "hand") ?: notice else whatToMind(seat)?.let(::Notice) ?: notice
    }

    /** What [seat] is told in its turn: what is still wrong, or how it is without a card left to draw. */
    private fun CanastaState.whatToMind(seat: Seat): String? = when {
        seat != turn || asked == Asked.ASKING -> null
        drawn -> whyNotDiscard(seat)
        table[deck].isNotEmpty() -> null
        mustTake(seat) -> "The draw pile is out, and the top discard fits your melds, so take the pile"
        else -> "The draw pile is out, so take the discards or end the hand"
    }

    override fun facts(state: CanastaState, seat: Seat): List<Fact> = with(state) {
        scores.facts() + teams.flatMap { team ->
            when {
                isOver -> earned(team).let { parts -> listOf("This hand" to parts.sumOf { it.second }) + parts }.map { (label, points) -> Fact(label, "$points", team) }
                team in laidDown -> listOf(Fact("Canastas", "${closed(team).size}", team))
                else -> listOf(Fact("Lay down", "${minimum(team)}", team))
            }
        }
    }

    override fun CanastaState.kept(seat: Seat) = if (isOver) emptyList() else listOf(discard, books.getValue(teamOf(seat)).last())

    /** A card that freezes the pile lies crosswise, and the label says so once others cover it. */
    override fun view(state: CanastaState, seat: Seat): TableView = super.view(state, seat).run {
        copy(piles = piles.map { if (it.id == discard && state.isFrozen) it.copy(label = "Frozen", sideways = state.table[discard].run { indices.filter { at -> this[at].isWild || this[at].isRedThree }.toSet() }) else it })
    }

    override fun choices(state: CanastaState, seat: Seat): List<Choice<CanastaState>> = with(state) { if (isOver) listOf(nextHand.together { dealt(everyone.size, rules, seed, next(dealer)).copy(scores = scores) }) else playing(seat) }

    /** Whether to ask is a seat's to find too, once its team has the canastas to go out with. */
    override fun tries(state: CanastaState, seat: Seat): List<Try> = with(state) {
        if (isOver) return emptyList()

        trying(seat) + listOfNotNull(Try(canIGoOut) { if (canGoOut(seat)) "" else "You can't go out with these cards" }.takeIf { seat == turn && asked == null && partner(seat) != null && isToAsk })
    }

    override fun onward(state: CanastaState): CanastaState? = with(state) { if (!isOver && everyone.any { table.redThrees(hand(it)).isNotEmpty() }) layingThrees() else null }

    override fun outcome(state: CanastaState): Outcome? = if (state.isOver) state.scores.outcomeAt(state.rules[targetOption]) else null

    override val stats: Stats<CanastaState> = Stats(
        sum("Natural canastas") { seat -> if (isHandOver) after.closed(after.teamOf(seat)).count { it.isClean } else null },
        sum("Mixed canastas") { seat -> if (isHandOver) after.closed(after.teamOf(seat)).count { !it.isClean } else null },
        count("Went out") { seat -> isHandOver && after.wentOut == seat },
        sum("Piles taken") { seat ->
            when {
                moveOf(seat) is Move.Play && (!before.drawn || before.isTaking) && !after.isTaking -> 1
                // Starting over puts one back that left no way to end the turn
                moveOf(seat) == startOver && !before.began.drew && !before.isTaking -> -1
                else -> null
            }
        },
        mostScored("Best hand", CanastaState::scores),
        rounds = Rounds("hand", points = CanastaState::scores) { isHandOver },
    )

    private val Change<CanastaState>.isHandOver get() = starts { it.isOver }

    override fun CanastaState.having(
        table: Table,
        books: Map<Set<Seat>, List<PileId>>,
        began: Laying,
        drawn: Boolean,
        asked: Asked?,
        laidDown: Set<Set<Seat>>,
        notice: Notice?,
    ) = copy(table = table, books = books, began = began, drawn = drawn, asked = asked, laidDown = laidDown, notice = notice)

    override fun bookOf(cards: List<Card>): Book = Meld(cards)

    override fun CanastaState.minimum(team: Set<Seat>) = opening(scores.getValue(team))

    private val CanastaState.setup get() = setup(everyone.size)

    private val CanastaState.isFrozen get() = rules[alwaysFrozen] || table[discard].any { it.isWild || it.isRedThree }

    /** Where the red threes of [id] lie in it. */
    private fun Table.redThrees(id: PileId) = this[id].indices.filter { this[id][it].isRedThree }

    private fun CanastaState.melds(team: Set<Seat>) = books.getValue(team).filter { table[it].isNotEmpty() }.map { Meld(table[it]) }

    private fun CanastaState.lying(team: Set<Seat>): Map<PileId, Int> = books.getValue(team).associateWith { table[it].size }.filterValues { it > 0 }

    /** Going out leaves nothing, and any other turn a card, unless the rest of the pile is still to come. */
    override fun CanastaState.fewest(seat: Seat) = if (isTaking && table[discard].size > table.redThrees(discard).size) 0 else 1

    /** Whoever goes out in one turn, with nothing laid before, needs no minimum. */
    override fun CanastaState.whyNotSoFew(seat: Seat): String? = (if (isTaking) fault else bookFault) ?: when {
        closed(teamOf(seat)).size < setup.canastas -> "You need ${if (setup.canastas == 1) "a canasta" else "two canastas"} to go out"
        asked == Asked.NO -> "Your partner said no"
        else -> null
    }

    override fun CanastaState.whyNotDiscard(seat: Seat): String? {
        if (table[hand(seat)].size <= 1) return whyNotSoFew(seat)

        return fault?.let { if (whyNotSoFew(seat) == null) "$it, or go out" else it } ?: when {
            melds(teamOf(seat)).any { it.rank == Rank.THREE } -> "Black threes are only laid to go out"
            asked == Asked.YES -> "Your partner said yes, so go out"
            else -> null
        }
    }

    /** A team has one meld of a rank. */
    override fun CanastaState.whyNotThere(id: PileId, card: Card): String? =
        "Your ${card.rank.plural} all go in one meld".takeIf { !card.isWild && books.getValue(teamOf(turn)).any { other -> other != id && table[other].any { it.rank == card.rank } } }

    /** Whether the seat in turn may ask to go out, if it can: it has laid nothing since it drew or took the pile, and could play on after a no. */
    private val CanastaState.isToAsk get() = drawn && table == began.table && table[hand(turn)].size >= 2

    override fun CanastaState.mayAsk(seat: Seat) = isToAsk && canGoOut(seat)

    /** Whether [seat] could lay all that it holds, or all but one card to discard. */
    private fun CanastaState.canGoOut(seat: Seat): Boolean = table[hand(seat)].let { held -> canLay(seat, held) || held.distinct().any { canLay(seat, held - it) } }

    /** Whether [seat] could lay all these [cards], for its team to have the canastas to go out with. */
    private fun CanastaState.canLay(seat: Seat, cards: List<Card>): Boolean {
        val (wilds, naturals) = cards.partition { it.isWild }
        val own = naturals.groupBy { it.rank }
        val laid = melds(teamOf(seat))
        val (right, pairs) = (laid.map { it + own[it.rank].orEmpty() } + (own - laid.map { it.rank }.toSet()).values.map(::Meld)).partition { it.fault(emptyList()) == null }
        val spare = wilds.size - pairs.size
        if (spare < 0) return false

        // Once each pair has the wild card it needs, the rest go first where the fewest make a canasta
        val melds = right + pairs.map { it + wilds.take(1) }
        val finished = melds.filter { it.short in 1..it.room }.map { it.short }.sorted().runningReduce(Int::plus).count { it <= spare }

        return melds.all { it.fault(emptyList()) == null } && spare <= melds.sumOf { it.room } && melds.count { it.isClosed } + finished >= setup.canastas
    }

    override fun CanastaState.draw(seat: Seat): Choice<CanastaState>? = when {
        table[deck].isNotEmpty() -> Move.Flip(deck, hand(seat), if (setup.draws == 1) "Draw" else "Draw two").then { drawing(seat) }
        mustTake(seat) -> null
        else -> endHand.then { over(out = null, notice = Notice("ends the hand, with no cards left to draw", seat)) }
    }

    private fun CanastaState.drawing(seat: Seat): CanastaState {
        val count = minOf(setup.draws, table[deck].size)
        val drawn = copy(table = table.moveTop(deck, count, hand(seat)), drawn = true, notice = Notice(if (count == 1) "draws a card" else "draws two", seat))

        // Start over goes back to where any red three is down
        return if (drawn.table.redThrees(hand(seat)).isNotEmpty()) drawn else drawn.settled()
    }

    /** Every red three in a hand goes down, and another card is drawn for each. If a turn's draw comes to nothing else, the hand is over. */
    private fun CanastaState.layingThrees(): CanastaState {
        val holders = everyone.filter { table.redThrees(hand(it)).isNotEmpty() }
        val replaced = holders.fold(table) { table, seat ->
            val threes = table.redThrees(hand(seat))

            table.move(hand(seat), threes, threes(teamOf(seat))).run { moveTop(deck, minOf(threes.size, this[deck].size), hand(seat)) }
        }
        val laid = copy(table = replaced, notice = if (holders.size > 1) Notice("Red threes go down, and a new card is drawn for each") else Notice(threesTold(table.redThrees(hand(holders.single())).size), holders.single()))

        return when {
            replaced[deck].isEmpty() && drawn && replaced[hand(turn)].size == began.table[hand(turn)].size -> laid.over(out = null, notice = Notice("draws a red three as the last card, so the hand is over", turn))
            holders.any { replaced.redThrees(hand(it)).isNotEmpty() } -> laid
            else -> laid.settled()
        }
    }

    /** What is said of so [many] red threes that go down, with a card drawn for each while there are any. */
    private fun CanastaState.threesTold(many: Int): String {
        val laid = if (many == 1) "lays a red three" else "lays $many red threes"

        return when (val drawn = minOf(many, table[deck].size)) {
            0 -> laid
            1 -> "$laid and draws another card"
            else -> "$laid and draws $drawn more cards"
        }
    }

    /** The top discard onto a meld, or with two cards from the hand. */
    override fun CanastaState.pickups(seat: Seat): List<Choice<CanastaState>> {
        val top = table[discard].lastOrNull()?.takeUnless { it.isWild } ?: return emptyList()
        val held = table[hand(seat)]
        val naturals = held.positionsOf(top.rank)
        val ways = naturals.choose(2) + naturals.flatMap { natural -> held.indices.filter { held[it].isWild }.map { listOf(natural, it).sorted() } }

        return books.getValue(teamOf(seat)).flatMap { id -> listOf(alone(id)) + ways.map { Move.Play(hand(seat), it, id, word = TAKE) } }
            .filter { whyNotTake(seat, it) == null }
            .map { play -> play.then { taking(seat, it) } }
    }

    private fun CanastaState.alone(id: PileId) = Move.Play(discard, listOf(table[discard].lastIndex), id, word = TAKE)

    override fun CanastaState.pickupTries(seat: Seat): List<Try> = if (table[discard].isEmpty()) emptyList() else books.getValue(teamOf(seat)).flatMap { id ->
        listOf(
            Try(alone(id), always = true) { whyNotTake(seat, it as Move.Play).orEmpty() },
            tryAny(hand(seat), table[hand(seat)].size, id, most = 2, word = TAKE, always = true) { whyNotTake(seat, Move.Play(hand(seat), it, id)).orEmpty() },
        )
    }

    /** Whether [seat], with no card left to draw, has a meld that the top discard goes on, and so has no choice. */
    private fun CanastaState.mustTake(seat: Seat) = table[discard].isNotEmpty() && books.getValue(teamOf(seat)).any { whyNotTake(seat, alone(it)) == null }

    private fun CanastaState.whyNotTake(seat: Seat, play: Move.Play): String? {
        val pile = table[discard]
        val top = pile.last()
        val held = table[hand(seat)]
        val with = if (play.from == discard) emptyList() else play.positions.map(held::get)
        val isPair = with.size == 2 && with.all { it.rank == top.rank }
        val pair = "two natural ${top.rank.plural}"

        return when {
            top.isWild -> "A wild card can't be taken"
            top.rank == Rank.THREE -> "A black three blocks the pile"
            pile.size == 1 && held.size == 1 -> "With one card left, you can't take a pile of one"
            teamOf(seat) !in laidDown && !isPair -> "Until you lay down, take the pile with $pair"
            isFrozen && !isPair -> "The pile is frozen, so take it with $pair"
            with.isEmpty() && Meld(table[play.to]).rank != top.rank -> "Take the pile onto a meld of ${top.rank.plural}, or with cards from your hand"
            with.isNotEmpty() && !isPair && !(with.size == 2 && with.any { it.rank == top.rank } && with.any { it.isWild }) -> "Take the pile with two ${top.rank.plural}, or one and a wild card"
            else -> refusal(play.to, top) ?: Meld(table[play.to] + with + top).fault(table[play.to])
                ?: whyNotLeave(seat, held.size - with.size + pile.size - 1 - table.redThrees(discard).size) { laidTop(seat, play) }
        }
    }

    /** With the top discard laid, and the cards that [play] lays with it. */
    private fun CanastaState.laidTop(seat: Seat, play: Move.Play): CanastaState {
        val laid = if (play.from == discard) table else table.move(play.from, play.positions, play.to)

        return copy(table = laid.moveTop(discard, 1, play.to), drawn = true, isTaking = true).filled(seat, play.to)
    }

    private fun CanastaState.taking(seat: Seat, play: Move.Play) = laidTop(seat, play).copy(notice = Notice("takes the pile for its ${table[discard].last()}", seat)).laid(seat)

    override fun CanastaState.laid(seat: Seat) = taken(seat).run { if (table[hand(seat)].isEmpty() && !isTaking) over(out = seat) else this }

    /** The rest of the pile comes to [seat] once its team's melds are right and meet the minimum, and then can't go back, unless it couldn't end its turn. */
    private fun CanastaState.taken(seat: Seat): CanastaState {
        if (!isTaking || fault != null) return this

        val taken = copy(table = table.move(discard, table.redThrees(discard), threes(teamOf(seat))).moveAll(discard, hand(seat)), isTaking = false)

        return if (taken.whyNotDiscard(seat) == null) taken.layingDown(seat).settled() else taken
    }

    override fun CanastaState.startedOver() = copy(isTaking = false)

    override fun CanastaState.discarding(seat: Seat, at: Int): CanastaState {
        val card = table[hand(seat)][at]
        val told = Notice("discards the $card" + if (card.isWild && !isFrozen) " and freezes the pile" else "", seat)
        val discarded = copy(table = table.move(hand(seat), listOf(at), discard), notice = told).layingDown(seat)

        return if (discarded.table[hand(seat)].isEmpty()) discarded.over(out = seat) else discarded.turnTo(next(seat))
    }

    /** With no card left to draw, the hand is over once a seat can't take the pile either. */
    private fun CanastaState.turnTo(seat: Seat): CanastaState {
        val next = copy(turn = seat, before = lying(teamOf(seat)), drawn = false, asked = null, melded = if (lying(teamOf(turn)) == before) melded else melded + turn).settled()

        return if (table[deck].isEmpty() && next.pickups(seat).isEmpty()) next.over(out = null, notice = Notice("No cards are left to draw, so the hand is over")) else next
    }

    private fun CanastaState.over(out: Seat?, notice: Notice? = null): CanastaState {
        val shown = everyone.fold(table) { table, seat -> table.turned(hand(seat), Faces.UP, PileLayout.ROW) }
        val over = copy(table = shown, isOver = true, wentOut = out)

        return over.copy(scores = scores.adding { team -> over.earned(team).sumOf { it.second } }, notice = notice ?: Notice(if (over.isConcealed) "goes out concealed!" else "goes out!", out, Sound.CHEER))
    }

    /** Whether whoever went out laid all of it in one turn, with a canasta in it and nothing on what a partner had laid. */
    private val CanastaState.isConcealed get() = wentOut != null && wentOut !in melded && before.all { (id, count) -> table[id].size == count } && books.getValue(teamOf(wentOut)).any { it !in before && book(it).isClosed }

    /** What [team] scores for a hand that is over, by what it is for. */
    private fun CanastaState.earned(team: Set<Seat>): List<Pair<String, Int>> {
        val melds = melds(team)
        val threes = redThrees(table[threes(team)].size, setup.packs)

        return listOf(
            "Canastas" to melds.sumOf { it.points - it.cardPoints },
            "Cards laid" to melds.sumOf { it.cardPoints },
            "Red threes" to if (melds.isEmpty()) -threes else threes,
            "Going out" to if (wentOut !in team) 0 else if (isConcealed) CONCEALED else OUT,
            "Cards left" to -team.sumOf { seat -> table[hand(seat)].sumOf { it.points } },
        ).filter { it.second != 0 }
    }
}
