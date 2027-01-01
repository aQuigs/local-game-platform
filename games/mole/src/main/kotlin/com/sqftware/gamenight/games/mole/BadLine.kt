package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Letters that sound alike, and how many are in a code. */
private const val ALIKE = "BCDEGPTVZ"
private const val LONG = 5

/** Each of the [ring] reads one of the [codes] to the next, who has [typed] it or is yet to. */
@Serializable
internal data class BadLine(val ring: List<Seat>, val codes: Map<Seat, String>, val typed: Map<Seat, String> = emptyMap()) : Challenge {
    @Transient
    private val mistake = mistakeAmong(ring.size)
    private val mistakes get() = ring.count(::isWrong)

    @Transient
    override val title = "Bad Line"
    @Transient
    override val brief = "Your journal has a code of $LONG letters. All at once, everyone reads theirs out loud to one player, and types the one that they hear. Beat the clock! The letters sound alike, and each code that comes out wrong costs ${mistake.dollars}. The Mole may read out or type a wrong letter."

    override val cost get() = costOf(mistakes, mistake)
    override val isOver get() = typed.size == ring.size
    override val ask get() = if (!isOver) "Read out the code in your journal, and type the one read to you" else "${tally(mistakes, "code", "wrong")}. Who read badly, and who misheard?"

    override fun choices(seat: Seat): List<Choice<Challenge>> =
        if (seat in typed) emptyList() else listOf(Move.Write("Send", LONG, LONG, signs = ALIKE, letters = false).then { copy(typed = typed + (seat to it.text)) })

    override val timer get() = (25 + 4 * ring.size).seconds

    override fun timeUp(random: Random) = copy(typed = ring.associateWith { "" } + typed)

    /** Still there once it is over, for them to compare or to lie about. */
    override fun secret(seat: Seat) = "Read out ${codes[seat]}" + typed[seat]?.let { ". You typed ${it.ifEmpty { "nothing" }}" }.orEmpty()

    override fun keys(seat: Seat) = if (seat in typed) "" else ALIKE

    /** The two that [seat] has a part in come first, where no keyboard lies over them. Once it is over, each shows whether it came out wrong, though not whose fault that was. */
    override fun piles(seat: Seat?): List<PileView> {
        val own = if (seat == null) emptyList() else listOf(before(seat), seat)
        val readers = own + (ring - own.toSet())

        return laid(ring.size, across = 2, tall = 17) { index, place ->
            val reader = readers[index]
            val make = if (isOver && isWrong(reader)) PanelMake.RED_SCREEN else if (isOver || reader in own) PanelMake.GREEN_SCREEN else PanelMake.DARK_SCREEN

            Panel(make, after(reader).named, lead = "${reader.named} reads to").at(place, PileId("line$index"), "Line")
        }
    }

    override fun questions(left: List<Seat>) = listOf(
        Question.who("Whom did the Mole read a code to?", left, ::after),
        Question.who("Who read a code to the Mole?", left, ::before),
        Question.yesOrNo("Did the code that the Mole read out come out wrong?", left, ::isWrong),
        Question.yesOrNo("Did the Mole type a wrong code?", left) { isWrong(before(it)) },
    )

    private fun after(seat: Seat) = ring[(ring.indexOf(seat) + 1) % ring.size]

    private fun before(seat: Seat) = ring.first { after(it) == seat }

    private fun isWrong(reader: Seat) = typed[after(reader)] != codes[reader]

    companion object {
        operator fun invoke(seats: List<Seat>, random: Random) =
            BadLine(seats.shuffled(random), seats.associateWith { ALIKE.toList().shuffled(random).take(LONG).joinToString("") })
    }
}
