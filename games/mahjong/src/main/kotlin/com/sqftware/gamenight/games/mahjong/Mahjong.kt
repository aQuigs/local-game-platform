package com.sqftware.gamenight.games.mahjong

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MahjongSuit
import com.sqftware.gamenight.table.MahjongTile
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.handsWon
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.views
import com.sqftware.gamenight.table.without
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A set on the table. Of one that [isHidden], which was never called for, the ends lie face down. */
data class Laid(val tiles: List<MahjongTile>, val isHidden: Boolean = false)

/** What a tile is called for, where the last goes before the others. */
enum class Claim(val word: String) { CHOW("Chow"), PUNG("Pung"), KONG("Kong"), MAHJONG("Mahjong") }

/** A [claim] to a tile, with the tiles in hand that make a set of it. */
data class Call(val claim: Claim, val own: List<MahjongTile> = emptyList())

sealed interface Stage {
    /** Each seat draws its wind, and east deals first. */
    data class Seating(val drawn: Set<Seat> = emptySet()) : Stage

    data class Building(val built: Set<Seat> = emptySet()) : Stage

    /** The dealer is to throw dice for where the wall is broken. */
    data object Breaking : Stage

    data object Dealing : Stage

    /** It is for [seat] to discard, having drawn a tile unless it called for one. */
    data class Playing(val seat: Seat, val hasDrawn: Boolean) : Stage

    /**
     * [tile] has been discarded, or made a kong, by [by], and is there to be called for any of the [claims] until [drawer] draws. Whoever has answered has called or, with null, reached for the wall.
     * However soon that is, it [isFresh] for so long that everyone has had a chance, whether or not anyone can call it, as how long it takes would tell.
     */
    data class Thrown(val tile: MahjongTile, val by: Seat, val drawer: Seat, val claims: Set<Claim>, val isFresh: Boolean, val answers: Map<Seat, Call?> = emptyMap()) : Stage {
        val isKong: Boolean get() = drawer == by

        /** The best that it has been called for. */
        val called: Claim? get() = answers.values.mapNotNull { it?.claim }.maxOrNull()
    }

    /** Nobody may have won, or someone with these [sets] from their hand. */
    data class Over(val winner: Seat?, val faan: List<Faan> = emptyList(), val sets: List<List<MahjongTile>> = emptyList()) : Stage
}

data class MahjongState(
    val stage: Stage,
    /** What is left of it, in the order it is drawn in. */
    val wall: List<MahjongTile>,
    /** How many have been drawn from the front of it. */
    val taken: Int,
    /** The stack that starts from, counted around the table. */
    val broken: Int,
    val dice: List<Int>,
    val hands: Map<Seat, List<MahjongTile>>,
    val laid: Map<Seat, List<Laid>>,
    val flowers: Map<Seat, List<MahjongTile>>,
    val discards: List<MahjongTile>,
    val dealer: Seat,
    /** Who dealt the first hand, whose turn it is again in the next [round]. */
    val first: Seat,
    val round: Int,
    val scores: Scores,
    val notice: Notice?,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
)

/** Mahjong as it is played in Hong Kong: four sets and a pair, from a wall and what others discard. */
object Mahjong : Game<MahjongState> {
    val leastOption = RuleOption.Pick("mahjong.least", "Faan needed to win", choices = listOf(0, 1, 3), default = 0)
    val roundsOption = RuleOption.Pick("mahjong.rounds", "Rounds", choices = listOf(1, 4), default = 1)
    val flowersOption = RuleOption.Switch("mahjong.flowers", "Flowers", default = true)
    val staysOption = RuleOption.Switch("mahjong.stays", "Dealer deals again after a win or a draw", default = true)

    override val name = "Mahjong"
    override val wire = 56
    override val players = 4..4
    override val options = listOf(leastOption, roundsOption, flowersOption, staysOption)
    override val category = GameCategory.TILES
    override val inPlay = MidGame(90)
    override val hasHands = true
    override val deals = true
    override val takesTurns = false

    private const val DEALT = 13
    private const val DICE = 3

    /** How long a tile can be called before anyone may draw, and how long a later call waits for a better one. */
    private val FRESH = 4.seconds
    private val CALLED = 3.seconds

    private val everyone = seats(players.last)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to collect four sets and a pair. A set is a chow, three in a row of one suit, or a pung, three of a kind, or a kong, four of a kind.",
        "Build the wall, and take $DEALT tiles each. On your turn, draw a tile from the wall and discard one, which you can drag to the middle of the table.",
        "When someone discards a tile you need, call it: Pung or Kong if it makes one, whoever's turn it is, or Chow if you're next. Lay the set face up, and discard. Mahjong, to win, goes before a pung, and a pung before a chow.",
        "A kong counts as three tiles, so draw another. If someone adds a fourth tile to a pung and you could win with it, you can call it.",
        if (rules[flowersOption]) "Flowers are a bonus. Lay yours in front of you, and new tiles replace them." else "There are no flowers.",
        "A hand is worth faan for what it has, as listed above. Only the winner is paid, and more faan pay more, from ${POINTS.first()} point to ${POINTS.last()}. Whoever discarded the winning tile pays double. If you drew it yourself, everyone does.",
        if (rules[leastOption] == 0) "Any hand can win." else "Your hand needs ${rules[leastOption]} faan to win.",
        "The dealer is East. " + (if (rules[staysOption]) "They deal again if they win, or nobody does. Otherwise the" else "After every hand, the") + " next player deals. " +
            if (rules[roundsOption] == 1) "Once everyone has been East, the game is over." else "The game is over once everyone has been East ${rules[roundsOption]} times: the rounds of East, South, West and North.",
    )

    override fun worths(rules: Rules) = (Faan.entries - if (rules[flowersOption]) emptySet() else setOf(Faan.OWN_FLOWER, Faan.NO_FLOWERS)).map { Worth(it.title, "${it.worth} faan", PieceKind.MAHJONG_TILE, tiles(it.example)) }

    internal val build = Move.Say("Build your wall", listOf(middlePile))
    internal val layFlowers = Move.Say("Lay flowers")
    internal val mahjong = Move.Say(Claim.MAHJONG.word)

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long): MahjongState {
        val random = Random(seed)
        val east = everyone.random(random)

        return deal(List(players) { emptyList() }, rules = rules, seed = random.nextLong()).copy(stage = Stage.Seating(), dealer = east, first = east, notice = Notice("Draw a tile. East deals first"))
    }

    /** A hand from tiles as given, for [start] and for tests that need to know every one. */
    internal fun deal(hands: List<List<MahjongTile>>, wall: List<MahjongTile> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): MahjongState {
        val dealer = everyone.first()

        return MahjongState(
            Stage.Playing(dealer, hasDrawn = true), wall, taken = 0, broken = 0, List(DICE) { 1 }, everyone.associateWith { hands[it.index] }, everyone.associateWith { emptyList() }, everyone.associateWith { emptyList() },
            discards = emptyList(), dealer, first = dealer, round = 1, everyone.associate { setOf(it) to 0 }, notice = null, rules, seed,
        )
    }

    private fun set(rules: Rules) = MahjongSuit.entries.flatMap { suit ->
        val each = (1..suit.size).map { MahjongTile(suit, it) }

        if (suit != MahjongSuit.FLOWERS) List(4) { each }.flatten() else each.takeIf { rules[flowersOption] }.orEmpty()
    }

    override fun choices(state: MahjongState, seat: Seat): List<Choice<MahjongState>> = when (val stage = state.stage) {
        is Stage.Seating -> if (seat in stage.drawn) emptyList() else listOf(Move.Say("Draw a tile", listOf(middlePile)).then { state.copy(stage = Stage.Seating(stage.drawn + seat)) })
        is Stage.Building -> if (seat in stage.built) emptyList() else listOf(build.then { state.building(stage.built + seat) })
        Stage.Breaking -> if (seat == state.dealer) listOf(Move.Roll(dicePile).then { state.breaking() }) else emptyList()
        Stage.Dealing -> state.dealing(seat)
        is Stage.Playing -> if (seat == stage.seat) state.playing(stage) else emptyList()
        is Stage.Thrown -> state.answers(seat, stage)
        is Stage.Over -> listOf(nextHand.together { state.next(stage) })
    }

    /** Never on whoever could call, as that would tell. */
    override fun waitingOn(state: MahjongState, able: Set<Seat>) = (state.stage as? Stage.Thrown)?.let { if (state.wall.isEmpty() || it.called != null) emptySet() else able intersect setOf(it.drawer) } ?: able

    /** Until it is settled who has a tile, it does not matter who was first. */
    override fun isContested(state: MahjongState) = (state.stage as? Stage.Thrown)?.run { !isFresh && called == null } ?: false

    override fun timer(state: MahjongState): Duration? = (state.stage as? Stage.Thrown)?.run { if (isFresh) FRESH else if (called == null) null else CALLED }

    override fun showsTimer(state: MahjongState) = false

    override fun timeUp(state: MahjongState): MahjongState = (state.stage as? Stage.Thrown)?.let { stage ->
        if (stage.answers.isEmpty() && state.wall.isNotEmpty()) state.copy(stage = stage.copy(isFresh = false)) else state.settled(stage)
    } ?: state

    override fun onward(state: MahjongState) = if ((state.stage as? Stage.Seating)?.drawn?.size == everyone.size) state.mixed(Notice("is East, and deals first", state.dealer)) else null

    override fun pause(state: MahjongState) = 2.seconds

    override fun outcome(state: MahjongState): Outcome? = (state.stage as? Stage.Over)?.let { if (state.passed(it).round > state.rules[roundsOption]) state.scores.outcome() else null }

    override val stats: Stats<MahjongState> = Stats(
        handsWon(MahjongState::scores),
        count("Self-drawn wins") { seat -> before.stage is Stage.Playing && winner == seat },
        count("Fed the winner") { seat -> winner != null && (before.stage as? Stage.Thrown)?.by == seat },
        most("Most faan") { seat -> if (winner == seat) (after.stage as Stage.Over).faan.total else null },
        count("Sets called") { seat -> after.laid.getValue(seat).run { size > before.laid.getValue(seat).size && !last().isHidden } },
        rounds = Rounds("hand", points = MahjongState::scores) { starts { it.stage is Stage.Over } },
    )

    /** Who wins a hand by this. */
    private val Change<MahjongState>.winner: Seat? get() = if (before.stage is Stage.Over) null else (after.stage as? Stage.Over)?.winner

    // A discard lies apart from the others until nobody claims it
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.to != middlePile

    override fun view(state: MahjongState, seat: Seat): TableView = with(state) {
        val table = TableLayout(side, seat)
        val won = (stage as? Stage.Over)?.sets.orEmpty()

        fun pile(id: PileId, label: String, tiles: List<MahjongTile?>, place: PilePlace = PilePlace.AtSeat, layout: PileLayout = PileLayout.SPREAD, gaps: Set<Int> = emptySet()) =
            PileView(id, label, layout, tiles, place, gaps, kind = PieceKind.MAHJONG_TILE)

        val walls = (0 until side * everyone.size).map { pile(wallPile(it), "Wall", List(heightOf(it)) { null }, table.wall(owner(it), it % side), PileLayout.STACK) }
        val atSeats = everyone.flatMap { owner ->
            val wind = WINDS[windOf(owner) - 1]
            val sets = table.inPlace(owner, laid.getValue(owner).map { it.shown })

            listOfNotNull(
                pile(setsPile(owner), "$wind's sets", sets.flatten(), table.sets(owner), gaps = table.gaps(owner, sets)),
                pile(flowersPile(owner), "$wind's flowers", flowers.getValue(owner), table.flowers(owner), gaps = table.gaps(owner, listOf(flowers.getValue(owner)))).takeIf { rules[flowersOption] },
            )
        }
        val inMiddle = when (stage) {
            is Stage.Seating -> List(everyone.size - stage.drawn.size) { null }
            is Stage.Building -> List(set(rules).size - stage.built.size * side * 2) { null }
            else -> discards
        }
        val drawn = (stage as? Stage.Seating)?.drawn.orEmpty().map { owner -> pile(PileId("drawn", owner), "", listOf(MahjongTile(MahjongSuit.WINDS, windOf(owner))), layout = PileLayout.STACK) }
        val thrown = if (stage == Stage.Breaking || stage == Stage.Dealing) {
            PileView(dicePile, "Dice", PileLayout.SPREAD, dice.map(::Die), table.thrown, kind = PieceKind.DIE, rolls = dice.map { if (stage == Stage.Breaking) 0 else 1 })
        } else {
            pile(thrownPile, "Discard", listOfNotNull((stage as? Stage.Thrown)?.takeUnless { it.isKong }?.tile), table.thrown, PileLayout.STACK)
        }
        val middle = pile(middlePile, "Discards", inMiddle, table.middle, gaps = if (stage is Stage.Seating) emptySet() else (inMiddle.size until ROOM).toSet())

        TableView(
            hands.views(PieceKind.MAHJONG_TILE, seat, isOver = false) + drawn + walls + atSeats +
                if (won.isEmpty()) listOf(thrown, middle) else won.mapIndexed { index, set -> pile(PileId("won$index"), "Winning hand", set, table.won(index, won.size), gaps = (set.size until SET - 1).toSet()) },
            notice,
            everyone.map { Fact(WINDS[windOf(it) - 1], seats = setOf(it)) }.takeIf { stage !is Stage.Seating }.orEmpty() + scores.facts() +
                (stage as? Stage.Over)?.faan.orEmpty().groupBy { it.title }.map { (title, faan) -> Fact(title, "${faan.total} faan") }.ifEmpty { listOf(Fact("${WINDS[round - 1]} round")) },
        )
    }

    private val Laid.shown get() = if (isHidden) tiles.mapIndexed { index, tile -> tile.takeIf { index in 1..2 } } else tiles

    private val MahjongTile.isFlower get() = suit == MahjongSuit.FLOWERS

    private val Seat.next get() = everyone.inTurnAfter(this).first()

    /** How many stacks are in each side of the wall. */
    private val MahjongState.side get() = if (rules[flowersOption]) 18 else 17

    /** The wall goes around the table against the turns. */
    private fun MahjongState.owner(stack: Int) = everyone[everyone.lastIndex - stack / side]

    private fun MahjongState.heightOf(stack: Int): Int = when (stage) {
        is Stage.Seating -> 0
        is Stage.Building -> if (owner(stack) in stage.built) 2 else 0
        else -> (stack - broken).mod(side * everyone.size).let { listOf(it * 2, it * 2 + 1) }.count { it in taken until taken + wall.size }
    }

    /** Which stack has the tile so many from the front of the wall. */
    private fun MahjongState.stackOf(tile: Int) = wallPile((broken + (taken + tile) / 2) % (side * everyone.size))

    /** Counted from east, which is 1. */
    private fun MahjongState.windOf(seat: Seat) = (seat.index - dealer.index).mod(everyone.size) + 1

    private fun MahjongState.mixed(told: Notice?): MahjongState {
        val random = Random(seed)

        return copy(
            stage = Stage.Building(), wall = set(rules).shuffled(random), taken = 0, hands = hands.mapValues { emptyList() }, laid = laid.mapValues { emptyList() }, flowers = flowers.mapValues { emptyList() },
            discards = emptyList(), notice = told, seed = random.nextLong(),
        )
    }

    private fun MahjongState.building(built: Set<Seat>) = if (built.size < everyone.size) copy(stage = Stage.Building(built)) else copy(stage = Stage.Breaking, notice = Notice("rolls to break the wall", dealer))

    private fun MahjongState.breaking(): MahjongState {
        val random = Random(seed)
        val thrown = List(DICE) { Die.faces.random(random) }
        val wall = everyone[(dealer.index + thrown.sum() - 1) % everyone.size]

        return copy(stage = Stage.Dealing, dice = thrown, broken = (everyone.lastIndex - wall.index) * side + thrown.sum(), notice = Notice("rolls ${thrown.sum()}, and the wall is broken there", dealer), seed = random.nextLong())
    }

    private fun MahjongState.dealing(seat: Seat): List<Choice<MahjongState>> {
        val count = DEALT + if (seat == dealer) 1 else 0
        val hand = hands.getValue(seat)

        return when {
            hand.isEmpty() -> listOf(Move.Say("Take $count tiles").then { taking(seat, count).begun() })
            hand.any { it.isFlower } -> listOf(layFlowers.then { layingFlowers(seat).begun() })
            else -> emptyList()
        }
    }

    private fun MahjongState.taking(seat: Seat, count: Int = 1, fromBack: Boolean = false): MahjongState {
        val (drawn, left) = if (fromBack) wall.takeLast(count) to wall.dropLast(count) else wall.take(count) to wall.drop(count)

        return copy(hands = hands + (seat to hands.getValue(seat) + drawn), wall = left, taken = if (fromBack) taken else taken + count)
    }

    private fun MahjongState.begun() = if (hands.values.any { hand -> hand.isEmpty() || hand.any { it.isFlower } }) this else copy(stage = Stage.Playing(dealer, hasDrawn = true), notice = Notice("starts", dealer))

    /** The tiles that replace them are from the back of the wall. */
    private fun MahjongState.layingFlowers(seat: Seat): MahjongState {
        val (laid, kept) = hands.getValue(seat).partition { it.isFlower }

        val now = copy(hands = hands + (seat to kept), flowers = flowers + (seat to flowers.getValue(seat) + laid), notice = Notice("lays the ${laid.joinToString(" and the ")}", seat))

        return if (laid.size > wall.size) now.drawnOut() else now.taking(seat, laid.size, fromBack = true)
    }

    private fun MahjongState.playing(stage: Stage.Playing): List<Choice<MahjongState>> {
        val seat = stage.seat
        val hand = hands.getValue(seat)
        if (hand.any { it.isFlower }) return listOf(layFlowers.then { layingFlowers(seat) })

        val win = mahjong.then { won(seat, by = null) }.takeIf { stage.hasDrawn && canWin(seat, tile = null) }
        val fours = if (stage.hasDrawn && wall.isNotEmpty()) hand.distinct().filter { tile -> hand.count { it == tile } == SET || laid.getValue(seat).any { it.isPungOf(tile) } } else emptyList()
        val kongs = fours.map { tile -> Move.Say(if (fours.size == 1) Claim.KONG.word else "${Claim.KONG.word} $tile").then { kong(seat, tile) } }

        return listOfNotNull(win) + kongs + hand.indices.map { at -> Move.Play(hand(seat), listOf(at), middlePile, word = "Discard").then { discarding(seat, at) } }
    }

    private fun Laid.isPungOf(tile: MahjongTile) = tiles.isPung && tiles.first() == tile

    /** One that was a pung already can be called by whoever wins with it. */
    private fun MahjongState.kong(seat: Seat, tile: MahjongTile): MahjongState {
        val sets = laid.getValue(seat)
        val isAdded = sets.any { it.isPungOf(tile) }
        val now = if (isAdded) sets.map { if (it.isPungOf(tile)) Laid(it.tiles + tile) else it } else sets + Laid(List(SET) { tile }, isHidden = true)

        return copy(hands = hands + (seat to hands.getValue(seat) - setOf(tile)), laid = laid + (seat to now)).konged(seat, tile, if (isAdded) setOf(Claim.MAHJONG) else emptySet())
    }

    private fun MahjongState.konged(seat: Seat, tile: MahjongTile, claims: Set<Claim>) = copy(stage = Stage.Thrown(tile, seat, drawer = seat, claims, isFresh = claims.isNotEmpty()), notice = Notice("lays a kong", seat))

    private fun MahjongState.discarding(seat: Seat, at: Int): MahjongState {
        val hand = hands.getValue(seat)
        // With nothing to draw, a tile that makes a set has none to follow it
        val claims = if (wall.isEmpty()) setOf(Claim.MAHJONG) else Claim.entries.toSet()

        return copy(hands = hands + (seat to hand.filterIndexed { index, _ -> index != at }), stage = Stage.Thrown(hand[at], seat, seat.next, claims, isFresh = true), notice = Notice("discards the ${hand[at]}", seat))
    }

    private fun MahjongState.answers(seat: Seat, stage: Stage.Thrown): List<Choice<MahjongState>> {
        if (seat in stage.answers) return emptyList()

        val calls = calls(seat, stage).groupBy { it.claim }.flatMap { (claim, ways) ->
            ways.map { call -> Move.Say(if (ways.size == 1) claim.word else "${claim.word} ${(call.own + stage.tile).map { it.number }.sorted().joinToString("-")}").then(prompt = stage.tile) { called(seat, stage, call) } }
        }
        val draw = Move.Say("Draw", listOf(stackOf(if (stage.isKong) wall.lastIndex else 0))).then(prompt = stage.tile) { reached(seat, stage) }

        return calls + listOfNotNull(draw.takeIf { seat == stage.drawer && wall.isNotEmpty() && stage.called == null })
    }

    /** Everything [seat] may call the tile for, better than what it has been called for already. */
    private fun MahjongState.calls(seat: Seat, stage: Stage.Thrown): List<Call> {
        if (seat == stage.by) return emptyList()

        val hand = hands.getValue(seat)
        val alike = hand.filter { it == stage.tile }
        val chows = if (seat == stage.drawer) listOf(listOf(-2, -1), listOf(-1, 1), listOf(1, 2)).map { it.mapNotNull(stage.tile::next) }.filter { it.size == 2 && hand.holds(it) } else emptyList()

        return listOfNotNull(
            Call(Claim.MAHJONG).takeIf { canWin(seat, stage.tile) },
            Call(Claim.KONG, alike).takeIf { alike.size == 3 },
            Call(Claim.PUNG, alike.take(2)).takeIf { alike.size >= 2 },
        ).plus(chows.map { Call(Claim.CHOW, it) }).filter { it.claim in stage.claims && (it.claim == Claim.MAHJONG || stage.called.let { called -> called == null || it.claim > called }) }
    }

    private fun MahjongState.called(seat: Seat, stage: Stage.Thrown, call: Call) = copy(stage = stage.copy(answers = stage.answers + (seat to call)), notice = Notice("calls ${call.claim.word.lowercase()}!", seat))

    private fun MahjongState.reached(seat: Seat, stage: Stage.Thrown): MahjongState {
        val reached = stage.copy(answers = stage.answers + (seat to null))

        return if (stage.isFresh) copy(stage = reached, notice = Notice("will draw, unless someone calls", seat)) else settled(reached)
    }

    /** The best call has the tile, and of two that win the one whose turn is sooner. */
    private fun MahjongState.settled(stage: Stage.Thrown): MahjongState {
        val calls = everyone.inTurnAfter(stage.by).mapNotNull { seat -> stage.answers[seat]?.let { seat to it } }
        val (seat, call) = calls.maxByOrNull { (_, call) -> call.claim } ?: return drew(stage)
        if (call.claim == Claim.MAHJONG) return won(seat, stage)

        val set = Laid((call.own + stage.tile).sortedBy { it.number })
        val called = copy(hands = hands + (seat to hands.getValue(seat).without(call.own)), laid = laid + (seat to laid.getValue(seat) + set), notice = Notice("lays a ${call.claim.word.lowercase()}", seat))

        return if (call.claim == Claim.KONG) called.konged(seat, stage.tile, emptySet()) else called.copy(stage = Stage.Playing(seat, hasDrawn = false))
    }

    private fun MahjongState.drew(stage: Stage.Thrown): MahjongState {
        val lies = copy(discards = if (stage.isKong) discards else discards + stage.tile)

        return if (wall.isEmpty()) lies.drawnOut() else lies.taking(stage.drawer, fromBack = stage.isKong).copy(stage = Stage.Playing(stage.drawer, hasDrawn = true), notice = Notice("draws a tile", stage.drawer))
    }

    private fun MahjongState.drawnOut() = copy(stage = Stage.Over(winner = null), notice = Notice("The wall is gone. Nobody wins"))

    /** With a [tile] of another seat's, or with one it drew. */
    private fun MahjongState.hand(seat: Seat, tile: MahjongTile?) =
        Hand(hands.getValue(seat) + listOfNotNull(tile), laid.getValue(seat).map { it.tiles }, flowers.getValue(seat).takeIf { rules[flowersOption] }, windOf(seat), round, isSelfDrawn = tile == null)

    private fun MahjongState.canWin(seat: Seat, tile: MahjongTile?) = hand(seat, tile).faan.let { it != null && it.total >= rules[leastOption] }

    /** With a tile it drew, or with one thrown [by] another seat. */
    private fun MahjongState.won(seat: Seat, by: Stage.Thrown?): MahjongState {
        val hand = hand(seat, by?.tile)
        val faan = checkNotNull(hand.faan)
        val points = POINTS[faan.total]
        val paid = (everyone - seat).associateWith { if (by == null || it == by.by) points * 2 else points }

        return copy(
            stage = Stage.Over(seat, faan, hand.sets.orEmpty().drop(laid.getValue(seat).size)),
            hands = hands + (seat to emptyList()),
            laid = if (by?.isKong == true) laid + (by.by to laid.getValue(by.by).map { if (it.tiles.first() == by.tile) Laid(it.tiles.drop(1)) else it }) else laid,
            scores = scores.adding { side -> side.single().let { if (it == seat) paid.values.sum() else -paid.getValue(it) } },
            notice = Notice("has mahjong! ${paid.values.sum()} points", seat, Sound.CHEER),
        )
    }

    /** Whose deal it is after a hand that came to this. */
    private fun MahjongState.passed(stage: Stage.Over): MahjongState = when {
        rules[staysOption] && (stage.winner == null || stage.winner == dealer) -> this
        dealer.next == first -> copy(dealer = first, round = round + 1)
        else -> copy(dealer = dealer.next)
    }

    private fun MahjongState.next(stage: Stage.Over) = passed(stage).run { mixed(Notice("is East", dealer)) }
}
