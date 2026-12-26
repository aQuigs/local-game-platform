package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dartboard
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Feeding
import com.sqftware.gamenight.table.FingerSpot
import com.sqftware.gamenight.table.FingerSpots
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PondLook
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

// The cards that are played on the screens

/** For how many seconds a finger or a dart is waited for. */
private const val PATIENCE = 30

private fun timeLeft(seconds: Int) = Fact("Time left", clock(seconds))

private fun counted(count: Int, what: String) = if (count == 1) "1 $what" else "$count ${what}s"

/** What only shows as a toy of its own, which all but the names of the teams make way for. */
private fun toy(id: PileId, label: String, kind: PieceKind, vararg pieces: Piece) = listOf(PileView(id, label, PileLayout.STACK, pieces.toList(), kind = kind))

/** The whole team puts the bottle together, whose shards lie [scattered] around it, each at its place in that. */
@Serializable
internal data class Bottle(override val card: Card, override val cast: Cast, val scattered: List<Int>, val placed: Set<Int> = emptySet(), override val left: Int = card.seconds, override val notice: Notice? = null, override val ending: Ending? = null) : HandsOn {
    override val board get() = PrintedBoard.BROKEN_BOTTLE

    private val loose get() = SHARDS.indices - placed

    override fun ask(seat: Seat) = if (seat in cast.triers) "Put the bottle back together" else "Watch them struggle"

    /** Every shard can be put in every gap, for the table not to tell which one it fits. */
    override fun choices(seat: Seat): List<Choice<Trial>> = if (seat !in cast.triers) emptyList() else loose.flatMap { shard ->
        loose.map { into -> fit(shard, into).then(prompt = TOGETHER) { if (shard == into) fitted(shard) else copy(notice = Notice("That doesn’t fit")) } }
    }

    private fun fitted(shard: Int) = copy(placed = placed + shard, notice = null).run { if (loose.isEmpty()) copy(ending = Ending.Won(cast.by, "put it back together, more or less")) else this }

    override fun ticked() = if (left > 1) copy(left = left - 1) else copy(left = 0, ending = Ending.Failed("ran out of time", Sound.TIME_UP))

    override fun piles(seat: Seat) = SHARDS.flatMapIndexed { index, place ->
        val shard = Token(TokenSheet.BOTTLESHARDS.picture(index), "Shard ${index + 1}")
        val at = SPOTS[scattered[index]]

        listOf(
            place.pile(slot(index), "Gap ${index + 1}", shard.takeIf { index in placed }, PieceKind.MODEL),
            at.around(place.columns, place.rows).pile(shard(index), "", shard.takeIf { index !in placed }, PieceKind.MODEL),
        )
    } + countdown(left, BY_THE_NECK)

    companion object {
        private const val TOGETHER = true

        fun shard(index: Int) = PileId("shard$index")
        fun slot(index: Int) = PileId("gap$index")
        fun fit(index: Int, into: Int = index) = Move.Play(shard(index), listOf(0), slot(into))
        fun fits(move: Move.Play) = SHARDS.indices.any { fit(it) == move }
    }
}

/** A head for each team, at the bottom and at the top. */
internal fun grapes(seed: Long) = Feeding.starting(sides = listOf(0, 2), marbles = 22, seed)

/** Everyone who is sent eats grapes out of one bowl, once a count is down. */
@Serializable
internal data class Gobble(override val card: Card, override val cast: Cast, val feeding: Feeding, override val ending: Ending? = null) : HandsOn {
    override val tick get() = Feeding.TICK
    override val isSecond get() = feeding.ticks % Feeding.SECOND == 0
    override val facts get() = listOf(timeLeft(minOf(LASTS, OVER - feeding.ticks) / Feeding.SECOND))
    override val notice get() = feeding.called("Gobble!")?.let { Notice(it, isPassing = true) }

    fun eaten(team: Int) = feeding.eaters[team].got.size

    override fun ask(seat: Seat) = if (seat in cast.sent) "Tap to gobble" else "Cheer them on"

    /** Offered even while it does nothing, so that what is offered never changes. */
    override fun choices(seat: Seat): List<Choice<Trial>> = if (seat !in cast.sent) emptyList() else listOf(gobble.then { if (feeding.ticks < Feeding.COUNT) this else copy(feeding = feeding.chomped(cast.teams[seat.index])) })

    override fun ticked(): Trial {
        val next = copy(feeding = feeding.next())
        if (!next.feeding.isOver && next.feeding.ticks < OVER) return next

        val (one, other) = listOf(0, 1).map(next::eaten)
        val best = if (one > other) 0 else 1

        return next.copy(ending = if (one == other) Ending.Nobody("${counted(one, "grape")} each, so nobody gets the card") else Ending.Won(best, "gobble ${counted(maxOf(one, other), "grape")} to ${minOf(one, other)}"))
    }

    override fun piles(seat: Seat) = toy(bowl, "${feeding.roll.size} grapes left", PieceKind.POND, feeding.pond(PondLook.GRAPES) { cast.sent[it] })

    companion object {
        private const val LASTS = 20 * Feeding.SECOND
        private const val OVER = Feeding.COUNT + LASTS

        val bowl = PileId("bowl")
        val gobble = Move.Say("Gobble", at = listOf(bowl))
    }
}

/** A finger stays on the bullseye until each dart is on its way, and is off it before that lands. */
@Serializable
internal data class Darts(
    override val card: Card, override val cast: Cast, val seed: Int, val isDown: Boolean = false, val thrown: Int = 0, val isFlying: Boolean = false, val waited: Int = 0,
    override val ending: Ending? = null,
) : HandsOn {
    val victim get() = cast.sent[cast.by]

    /** How many have hit nothing but the board. */
    val dodged get() = if (isDown && ending is Ending.Failed) thrown - 1 else thrown

    override val awaited get() = if (isDown && !isFlying) cast.judges else setOf(victim)
    override val isContested get() = !isFlying
    override val tick get() = if (isFlying) FLIGHTS[thrown] else 1.seconds
    override val left get() = if (isFlying) null else PATIENCE - waited
    override val endsSomething get() = isFlying || left == 1
    override val facts get() = listOfNotNull(left?.let(::timeLeft))
    override val notice get() = when {
        isFlying -> Notice("Let go!", sound = Sound.FLICK, isPassing = true)
        thrown > 0 -> Notice("Missed! ${FLIGHTS.size - thrown} to go", sound = Sound.LAND)
        else -> Notice("${victim.named} puts a finger on the line")
    }

    override fun ask(seat: Seat) = when {
        seat == victim -> if (isFlying) "Let go!" else if (isDown) "Hold still until it flies" else "Put your finger on the bullseye"
        seat in cast.judges -> if (isDown) "Throw it!" else "Wait for their finger"
        else -> "Look away"
    }

    override fun choices(seat: Seat): List<Choice<Trial>> = when {
        seat == victim && isDown -> listOf(Move.Touch(target, 0, isDown = false).then(prompt = thrown) { copy(isDown = false, waited = 0, ending = Ending.Failed("flinched", Sound.JEER).takeUnless { isFlying || thrown == 0 }) })
        seat == victim -> if (isFlying) emptyList() else listOf(Move.Touch(target, 0).then(prompt = thrown) { copy(isDown = true, waited = 0) })
        seat in cast.judges && isDown && !isFlying -> listOf(throwDart.then(prompt = thrown) { copy(isFlying = true, waited = 0) })
        else -> emptyList()
    }

    override fun ticked(): Trial = when {
        isFlying -> copy(
            thrown = thrown + 1,
            isFlying = false,
            ending = if (isDown) Ending.Failed("took one right through the finger", Sound.BUST) else Ending.Won(cast.by, "never flinched").takeIf { thrown + 1 == FLIGHTS.size },
        )
        left != 1 -> copy(waited = waited + 1)
        else -> copy(waited = PATIENCE, ending = if (isDown) Ending.Won(cast.by, "have waited long enough for a dart") else Ending.Failed("chickened out", Sound.TIME_UP))
    }

    /** With the dart that was on its way back in hand, since the finger it was meant for may not have been there. */
    fun resumed() = if (isFlying) copy(isDown = false, isFlying = false) else this

    override fun piles(seat: Seat): List<PileView> {
        val random = Random(seed)
        val darts = FLIGHTS.map { Dartboard.Dart(random.nextInt(478, 523), random.nextInt(478, 523), random.nextInt(-20, 21)) to random.nextInt(1000) }
        val flight = if (isFlying) Dartboard.Flight(FLIGHTS[thrown].inWholeMilliseconds.toInt(), darts[thrown].second) else null

        return toy(target, "Dartboard with $thrown darts in it", PieceKind.FINGER_SPOTS, Dartboard(darts.take(thrown).map { it.first }, flight), FingerSpots(listOf(FingerSpot(victim, isDown))))
    }

    companion object {
        /** How long each dart is on its way, each a little less. */
        private val FLIGHTS = listOf(850, 720, 620, 540).map { it.milliseconds }

        val target = PileId("target")
        val throwDart = Move.Say("Throw")
    }
}

/** A finger from each team on a spot of its own, both of which wander off after a while. */
@Serializable
internal data class Holding(override val card: Card, override val cast: Cast, val phase: Int, val down: Set<Seat> = emptySet(), val held: Int? = null, val waited: Int = 0, override val ending: Ending? = null) : HandsOn {
    override val awaited get() = cast.sent.toSet().let { if (held == null) it - down else it }
    override val isContested get() = held != null
    override val left get() = if (held == null) PATIENCE - waited else null
    override val facts get() = listOfNotNull(left?.let(::timeLeft))
    override val notice get() = if (held != null) Notice("Hold on!") else super.notice

    override fun ask(seat: Seat) = when {
        seat !in cast.sent -> if (held == null) "Who lets go first?" else "Distract them"
        held == null -> if (seat in down) "Wait for the other finger" else "Put a finger on your spot"
        else -> "Follow your spot"
    }

    override fun choices(seat: Seat): List<Choice<Trial>> {
        val spot = cast.sent.indexOf(seat)

        return when {
            spot < 0 -> emptyList()
            seat !in down -> listOf(Move.Touch(table, spot).then { copy(down = down + seat).run { if (down.size == cast.sent.size) copy(held = 0) else this } })
            else -> listOf(Move.Touch(table, spot, isDown = false).then { lifted(seat) })
        }
    }

    /** Nobody loses in the first second, or whoever took theirs away just as the other's went down would. */
    private fun lifted(finger: Seat) =
        if (held == null || held == 0) copy(down = down - finger, held = null) else copy(down = down - finger, ending = Ending.Won(cast.teams[finger.index].other, "hold on for ${counted(held, "second")}"))

    override fun ticked(): Trial = when (held) {
        null -> if (left == 1) copy(waited = PATIENCE, ending = Ending.Nobody("Nobody waits that long for a finger, so nobody gets the card", Sound.TIME_UP)) else copy(waited = waited + 1)
        LONGEST -> copy(ending = Ending.Nobody("Nobody lets go, so nobody gets the card"))
        else -> copy(held = held + 1)
    }

    override fun piles(seat: Seat) = toy(table, "A finger from each team", PieceKind.FINGER_SPOTS, FingerSpots(cast.sent.mapIndexed { team, finger -> FingerSpot(finger, finger in down, DYES[team], REST[team]) }, held, phase))

    companion object {
        private val DYES = listOf(Dye.YELLOW, Dye.BLUE)

        /** How far down each finger's spot is at first. */
        private val REST = listOf(740, 260)

        /** Both hands may be a robot's. */
        private const val LONGEST = 180

        val table = PileId("fingers")
    }
}

/** Each team spins the globe in turn, the one that drew the card first, and it stops at its place in [landing]. */
@Serializable
internal data class Globe(override val card: Card, override val cast: Cast, val landing: List<String>, val spun: Int = 0, val step: Int? = null, override val ending: Ending? = null) : Trial {
    private val turn get() = if (spun == 0) cast.by else cast.by.other
    private val isAtRest get() = step == null && spun < landing.size

    override val awaited get() = if (turn == cast.by) cast.triers else cast.judges
    override val notice get() = landing.getOrNull(spun - 1)?.takeIf { step == null }?.let { Notice("$it! Speak like it, and don’t stop", sound = Sound.LAND) } ?: super.notice

    override fun ask(seat: Seat) = if (seat in awaited && isAtRest) "Spin the globe" else ""

    override fun choices(seat: Seat): List<Choice<Trial>> = if (seat in awaited && isAtRest) listOf(spin.then { copy(step = 0) }) else emptyList()

    override fun onward(): Trial? = when {
        isAtRest -> null
        // In the order of the teams, not of who spun
        step == null -> copy(ending = Ending.Speaking(listOf(landing[cast.by], landing[cast.by.other])))
        step < TURNS.size -> copy(step = step + 1)
        else -> copy(spun = spun + 1, step = null)
    }

    // Slower and slower, and then for the place to be read
    override val pause: Duration get() = if (step == null) 2.seconds else (100 + 14 * maxOf(0, step - 6)).milliseconds

    override fun piles(seat: Seat): List<PileView> {
        val picture = if (step == null) landing.getOrNull(spun - 1)?.picture ?: 0 else landing[spun].picture - TURNS.drop(step).sum()

        return listOf(GLOBE.pile(globe, "Globe", Token(TokenSheet.GLOBE.picture(picture.mod(PICTURES)), "Globe"), PieceKind.KEY))
    }

    /** The one with this place nearest the front. */
    private val String.picture get() = (PLACES.getValue(this).mod(360) * PICTURES / 360.0).roundToInt() % PICTURES

    companion object {
        private const val PICTURES = 24

        /** How many pictures it goes on at each step. */
        private val TURNS = List(6) { 3 } + List(6) { 2 } + List(6) { 1 }

        val globe = PileId("globe")
        val spin = Move.Say("Spin the globe", at = listOf(globe))
    }
}
