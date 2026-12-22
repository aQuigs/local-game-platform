package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Big
import com.sqftware.gamenight.table.SlotScreen.Bonus
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.Hidden
import com.sqftware.gamenight.table.SlotScreen.Reel
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.captioned

private val names = mapOf(LOGO to "Ocean Magic logo", 'S' to "Shark", 'J' to "Jellyfish", 'F' to "Fish", 'T' to "Turtle", 'H' to "Seahorse", 'Y' to "Yellow starfish", 'R' to "Red starfish", 'G' to "Green starfish")

/** What three to five of each pay, and two of the logo. */
internal fun Ocean.payWorths(): List<Worth> = pays(isBoosted = false).map { pays ->
    Worth(names.getValue(pays.symbol), pays.each.filter { it > 0 }.sortedDescending().joinToString(" / "), PieceKind.PROP, pieces = emptyList())
}

private val plain = Wager(times = 1, isBoosted = false)

/** What lies over the four rows that every scene is of, where a make has more, on which nothing wins. */
private val above = listOf("YT", "RF", "GJ", "SH", "FY")

internal fun Ocean.lessons(shown: (SlotScreen) -> TableView): List<Lesson> = with(grid) {
    fun tall(vararg windows: String) = windows.mapIndexed { reel, window -> above[reel].takeLast(rows - window.length) + window }
    fun seen(windows: List<String>, bubbles: List<Int> = emptyList(), next: List<Int> = emptyList(), big: List<Int> = emptyList()) =
        stopped(windows.map { Reel(it, at = 0, from = it) }, Water(bubbles, big = big), Bubbles(before = bubbles, next = next, big = Big(before = big)), plain)

    // Nothing wins on these but for bubbles, with a logo in the middle
    val quiet = tall("STGF", "JYLH", "FRLT", "HGSY", "TJRS")
    val win = seen(tall("TSGF", "JSLH", "FSRT", "HGSY", "TJRY"))
    val low = reels * (rows - 1) + 1
    val burst = reels * (rows - 2) + 2

    listOfNotNull(
        Lesson(
            "There are ${lines.size} lines across the reels, and every spin plays all of them. Three alike on one from the left win, or two logos" +
                if (pays(isBoosted = false).all { pays -> pays.each.count { it > 0 } > 2 }) "." else ", though starfish need four.",
            title = "Winning",
            shows = listOf(Scene(shown(win), "Three sharks along a line win ${win.lines.first().pays}.")).captioned(),
        ),
        Lesson(
            "Every bubble is wild, which stands for any symbol but a chest. It moves up a row on each spin until it leaves the top. Each bet has bubbles of its own, which stay with the machine for whoever plays it next.",
            title = "Bubbles",
            shows = listOf(
                Scene(shown(seen(quiet, listOf(low), next = listOf(3))), "A bubble is at the foot of the second reel. Another peeks out under the fourth."),
                Scene(shown(seen(tall("TSGF", "SRJH", "FRLT", "HGSY", "TJRS"), listOf(low - reels, low + 2))), "A spin later, both are a row higher."),
            ).captioned(inOrder = true),
        ),
        Lesson(
            "A bubble that stops on the logo bursts, and turns everything around it wild for that spin.",
            title = "The logo",
            shows = listOf(
                Scene(shown(seen(quiet, listOf(burst)).copy(wilds = emptyList(), lines = emptyList(), pays = 0)), "A bubble is on the logo."),
                Scene(shown(seen(quiet, listOf(burst))), "It turns the eight around it wild as well."),
            ).captioned(inOrder = true),
        ),
        Lesson(
            "Bubble Boost doubles what a spin costs, but not what it wins. On some spins, a horn then blows more bubbles onto the reels." +
                if (pays(isBoosted = true).map { it.each } == pays(isBoosted = false).map { it.each }) "" else " A few wins pay less with it.",
            title = "Bubble Boost",
        ),
        if (!tides.blowsBig) null else Lesson(
            "With Bubble Boost, the horn may also blow one or two big bubbles. A big bubble is wild over all four of its cells, and rises as one.",
            title = "Big bubbles",
            shows = listOf(
                Scene(shown(seen(quiet, big = listOf(reels * (rows - 3) + 3))), "A big bubble is over the last two reels."),
                Scene(shown(seen(quiet, big = listOf(burst))), "One on the logo turns every cell beside it wild."),
            ).captioned(inOrder = true),
        ),
        Lesson(
            "$CHESTS treasure chests anywhere win free games, and more chests win more. Tap bubbles to see how many games each one hides. " +
                (if (tides.free.comes > tides.plain.comes) "Many more bubbles rise" else "With Bubble Boost, the horn blows far more often") +
                " in the free games, and three chests there win more games.",
            title = "Free games",
            shows = listOf(
                Scene(shown(seen(tall("TSCF", "JSLH", "FCRT", "HGSY", "TCRY"))), "Three chests let you pick five bubbles."),
                Scene(shown(seen(quiet).copy(bonus = Bonus(picks = 5, popped = listOf(Hidden(3), Hidden(4))))), "Two of the five have won seven free games so far."),
            ).captioned(inOrder = true),
        ),
    )
}
