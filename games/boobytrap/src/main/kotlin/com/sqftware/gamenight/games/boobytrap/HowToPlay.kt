package com.sqftware.gamenight.games.boobytrap

import com.sqftware.gamenight.table.Disc
import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.later

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Take pieces out of the tray without springing the trap. A spring bar presses them all together, and taking one that is held tight can make the bar jump."),
    Lesson(
        "On your turn, pick a piece and touch it. A loose piece comes right out, and is yours. A piece that is held tight stays put, and then you take it anyway." +
            if (rules[BoobyTrap.smallestOption]) " All the yellow pieces go first, then the blue, then the red." else "",
        title = "Your turn",
        shows = sprung,
    ),
    Lesson(
        "A piece you take is yours, worth points by its size. But if the bar jumps a mark of the ruler or more, you spring the trap: you lose ${rules.worth(DiscSize.LARGE)}, and the piece you took is out of play, with any that pop out.",
        title = "Points",
        shows = worths(rules),
    ),
    Lesson(
        "With others, you may pass instead, even after finding a piece held tight, until the whole table has passed twice in a row. Then the next player has to take whatever piece they pick.",
        title = "Passing",
    ).takeIf { rules[BoobyTrap.passingOption] },
    Lesson(
        "The game ends when as many pieces are left as there are players, or fewer, and the highest score wins: points kept, less penalties. " +
            "Alone, take all but one piece, springing the trap no more than $SPRINGS_ALONE times.",
    ),
)

private val sprung = Illustration(
    later {
        // The smallest go first, until one pops others out
        val (pack) = generateSequence(Pack.slammed(1)) { it.take(it.inTray.first()).pack }.zipWithNext().first { (before, after) -> before.left - after.left > 1 }
        val before = BoobyTrap.start(2, Rules.DEFAULT, seed = 1).copy(pack = pack, shown = null, held = pack.inTray.first())
        val after = checkNotNull(BoobyTrap.onward(BoobyTrap.choices(before, before.turn).first().run { effect(move) }))

        listOf(before.tray("Held tight"), after.tray("The bar jumps"))
    },
    "A bar presses all the pieces against the far end of the tray. One of them, with a ring around it, is held tight. Once it is taken, the bar jumps toward the far end, and some other pieces pop out.",
    inOrder = true,
)

private fun BoobyTrapState.tray(caption: String) = Scene(TableView(listOfNotNull(BoobyTrap.view(this, turn).pile(BoobyTrap.tray))), caption)

private fun worths(rules: Rules): Illustration {
    val worths = DiscSize.entries.associateWith { size -> rules.worth(size).let { if (it == 1) "1 point" else "$it points" } }

    return Illustration(
        worths.map { (size, worth) -> Scene(laid(listOf(Disc(size)), kind = PieceKind.DISC), worth) },
        worths.entries.joinToString(" ") { (size, worth) -> "A ${size.name.lowercase()} ${size.dye.word} piece is worth $worth." },
    )
}
