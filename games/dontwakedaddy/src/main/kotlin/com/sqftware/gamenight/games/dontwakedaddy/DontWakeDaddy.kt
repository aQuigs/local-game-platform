package com.sqftware.gamenight.games.dontwakedaddy

import com.sqftware.gamenight.table.Arrow
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sleeper
import com.sqftware.gamenight.table.Sleeper.Rest
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

data class DontWakeDaddyState(
    /** Feeds the next thing drawn at random, and moves on with it. */
    val seed: Long,
    val turn: Seat,
    /** How far along the path each player is: 0 in their bed, and past the last space at the refrigerator. */
    val spots: List<Int>,
    /** Who has each card. One that nobody has keeps everyone safe. */
    val owners: Map<Print, Seat?>,
    /** How many more presses it takes to wake him, which nobody is told. */
    val fuse: Int,
    /** How many presses are still to be made. */
    val presses: Int = 0,
    /** Where the arrow points, and how often it has been spun. */
    val arrow: Int = SPINS.keys.first(),
    val spins: Int = 0,
    /** Whether it has yet to come to rest. */
    val isSpinning: Boolean = false,
    val rest: Rest = Rest.ASLEEP,
    /** How often he has moved. */
    val stirs: Int = 0,
    val said: Notice? = null,
) {
    val seats get() = seats(spots.size)

    internal val space get() = PATH.getOrNull(spots[turn.index] - 1)

    val hasWinner get() = spots.any { it > PATH.size }
}

/** Don't Wake Daddy: children tiptoe past their sleeping father to the refrigerator, and whoever wakes him goes back to bed. */
object DontWakeDaddy : Game<DontWakeDaddyState> {
    /** How many presses it can take to wake him. */
    private val FUSES = 1..20

    override val name = "Don't Wake Daddy"
    override val players = 2..4
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25, deal = 1)
    override val hasHands = false
    override val wire = 76

    override fun howToPlay(rules: Rules) = paragraphs(
        "Tiptoe from your bed to the refrigerator, and don't wake Daddy! The first one there wins.",
        "Spin on your turn. If it stops on a color, go ahead to the next space of that color that nobody is on. When there are none left, you're at the refrigerator. The star takes you to the space just ahead of the leader, and a leader who gets it spins again.",
        "Most spaces are noisy. If the card of that noise is in front of you, you're safe. Plain spaces are safe for everyone, and so is the noise of a card that's on the table.",
        "Otherwise, press the alarm clock beside Daddy's bed as many times as the space says. Everyone's presses add up, and nobody knows how many it takes to wake him.",
        "If he wakes up, run back to bed! You also take the card of the noise that woke him, so it's safe for you from now on. Daddy goes back to sleep, and the next player spins.",
    )

    internal val spinner = PileId("spinner")
    internal val bed = PileId("bed")
    internal val table = PileId("cards")

    internal fun cards(seat: Seat) = PileId("faceUp", seat)

    internal val spin = Move.Say("Spin", at = listOf(spinner))
    internal val press = Move.Say("Press", at = listOf(bed))

    override fun start(players: Int, rules: Rules, seed: Long): DontWakeDaddyState {
        val random = Random(seed)
        val cards = Print.sheets.getValue(Deck.NOISE).shuffled(random)
        // All have as many, and one may be left over
        val owners = cards.withIndex().associate { (index, card) -> card to seats(players).getOrNull(index / (cards.size / players)) }

        return DontWakeDaddyState(random.nextLong(), seats(players).random(random), List(players) { 0 }, owners, FUSES.random(random))
    }

    override fun choices(state: DontWakeDaddyState, seat: Seat): List<Choice<DontWakeDaddyState>> = when {
        seat != state.turn -> emptyList()
        state.presses == 0 -> listOf(spin.then { state.spun() })
        else -> listOf(press.then { state.pressed() })
    }

    override fun premoves(state: DontWakeDaddyState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(spin))

    override fun waitingOn(state: DontWakeDaddyState, able: Set<Seat>) = if (onward(state) == null) able else setOf(state.turn)

    override fun onward(state: DontWakeDaddyState) = when {
        state.isSpinning -> state.moved()
        state.rest == Rest.AWAKE -> state.backToBed()
        else -> null
    }

    /** The arrow has to come to rest, and the fright to be had. */
    override fun pause(state: DontWakeDaddyState) = if (state.rest == Rest.AWAKE) 2600.milliseconds else 1600.milliseconds

    override fun outcome(state: DontWakeDaddyState) = if (state.hasWinner) placedByHighest(state.spots.size) { state.spots[it.index] } else null

    override val stats: Stats<DontWakeDaddyState> = Stats(
        count("Presses") { seat -> moveOf(seat) == press },
        count("Woke Daddy") { seat -> starts { it.rest == Rest.AWAKE } && before.turn == seat },
        most("Farthest run back") { seat -> if (before.rest == Rest.AWAKE && before.turn == seat) before.spots[seat.index] else null },
        count("Saved by a card") { seat -> hasLanded(seat) && PATH.getOrNull(after.spots[seat.index] - 1)?.noise?.let(after.owners::get) == seat },
        count("Stars spun") { seat -> before.isSpinning && before.turn == seat && SPINS.getValue(before.arrow) == null },
    )

    private fun Change<DontWakeDaddyState>.hasLanded(seat: Seat) = before.isSpinning && before.spots[seat.index] != after.spots[seat.index]

    private fun DontWakeDaddyState.spun() = Random(seed).let { copy(seed = it.nextLong(), arrow = SPINS.keys.random(it), spins = spins + 1, isSpinning = true, said = Notice("spins", turn)) }

    private fun DontWakeDaddyState.moved(): DontWakeDaddyState {
        val hue = SPINS.getValue(arrow)
        val from = spots[turn.index]
        val lead = spots.max()
        if (hue == null && lead > 0 && from == lead) return copy(isSpinning = false, said = Notice("gets the star but already leads, so they spin again", turn))

        val ahead = if (hue == null) lead + 1 else (from + 1..PATH.size).firstOrNull { PATH[it - 1].hue == hue && it !in spots } ?: (PATH.size + 1)
        val there = copy(spots = spots.with(turn, ahead), isSpinning = false)
        val space = there.space ?: return there.copy(said = Notice("makes it to the refrigerator!", turn))
        val why = when {
            space.noise == null -> ""
            owners[space.noise] == turn -> ", whose card they have"
            owners[space.noise] == null -> ", whose card is on the table"
            else -> return there.copy(presses = space.presses, said = Notice("lands on ${space.label}: press ${space.presses} times", turn))
        }

        return there.next(Notice("is safe on ${space.label}$why", turn))
    }

    private fun DontWakeDaddyState.pressed(): DontWakeDaddyState {
        val now = copy(fuse = fuse - 1, presses = presses - 1, stirs = stirs + 1)

        return when {
            now.fuse == 0 -> now.copy(presses = 0, rest = Rest.AWAKE, said = Notice("woke Daddy up!", turn, Sound.TWANG))
            now.presses == 0 -> now.copy(rest = Rest.STIRRED).next(Notice("Phew! Daddy sleeps on", sound = Sound.CLICK))
            else -> now.copy(rest = Rest.STIRRED, said = Notice("has ${now.presses} more to press", turn, Sound.CLICK))
        }
    }

    private fun DontWakeDaddyState.backToBed(): DontWakeDaddyState {
        val noise = checkNotNull(space?.noise)
        val random = Random(seed)

        return copy(seed = random.nextLong(), fuse = FUSES.random(random), spots = spots.with(turn, 0), owners = owners + (noise to turn), rest = Rest.ASLEEP, stirs = stirs + 1)
            .next(Notice("is back in bed, with the ${noise.word.lowercase()} card from ${checkNotNull(owners[noise]).named}", turn))
    }

    private fun DontWakeDaddyState.next(said: Notice) = copy(turn = seats.inTurnAfter(turn).first(), said = said)

    override fun view(state: DontWakeDaddyState, seat: Seat) = TableView(
        listOf(
            PileView(spinner, "Spinner", PileLayout.STACK, listOf(Arrow(state.arrow, SPINS.getValue(state.arrow)?.word ?: "the star")), bare(0, 92, 35, 35), kind = PieceKind.SPINNER, rolls = listOf(state.spins)),
            PileView(bed, "Daddy's bed", PileLayout.STACK, listOf(Sleeper(state.rest)), bare(34, 15, 61, 53), kind = PieceKind.PROP, rolls = listOf(state.stirs)),
        ) + state.seats.map { pawn(it, state) } + state.seats.map { owner -> cards(cards(owner), state.owned(owner), if (owner == seat) PileLayout.SPREAD else PileLayout.ROW) } +
            state.owned(null).map { cards(table, listOf(it), PileLayout.STACK, bare(42, 98, 38, 24)) },
        state.said,
        state.seats.map { Fact(Hue.entries[it.index].pawn.name, seats = setOf(it)) } + state.owned(null).map { Fact("Everyone is safe from the ${it.word.lowercase()}") },
        // A tap that was meant for the arrow is not to press, but those after it come fast
        holdsTaps = state.presses == 0 || state.presses == state.space?.presses,
        deck = Deck.NOISE,
        board = PrintedBoard.BEDROOM,
        ask = if (state.presses > 0) "${state.presses} to press" else "",
    )

    private fun DontWakeDaddyState.owned(owner: Seat?) = owners.filterValues { it == owner }.keys.sorted()

    private fun cards(id: PileId, prints: List<Print>, layout: PileLayout, place: PilePlace = PilePlace.AtSeat) =
        PileView(id, "Cards", layout, prints.map(::PrintedCard), place, kind = PieceKind.SLIP)

    private fun pawn(seat: Seat, state: DontWakeDaddyState): PileView {
        val hue = Hue.entries[seat.index]
        val spot = state.spots[seat.index]
        val (id, label, place) = when (spot) {
            0 -> Triple("bed ${hue.word}", "${hue.word} bed", hue.bed)
            in 1..PATH.size -> PATH[spot - 1].run { Triple("space $spot", label, place) }
            else -> Triple("refrigerator", "refrigerator", REFRIGERATOR)
        }

        return PileView(PileId(id), label, PileLayout.STACK, listOf(hue.pawn), place, kind = PieceKind.TOKEN)
    }
}
