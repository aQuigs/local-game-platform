package com.sqftware.gamenight.games.slots.money

import com.sqftware.gamenight.games.slots.Shown
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned

/** A machine set to a bet on so many of its reels, once those have stopped [at] these places and it has paid this. */
private fun MoneySlot.stopped(reels: Int, at: List<Int>, pays: Int): MoneyReels =
    standing(bets.first { it.reels == reels }, at, credits = 100).copy(spins = listOf(ReelSpin(at, at.map { ReelSpin.STANDS })), pays = pays)

/** One that reads this on the reels that it plays. */
private fun cash(window: String) = CashMachine.stopped(window.length, List(3) { reel -> CashMachine.places(reel, window.getOrElse(reel) { MoneyReels.BLANK }).first() }, read(window))

/** As its lights have turned red, before its reels go. */
private fun MoneyReels.reddened() = copy(spins = spins.map { it.copy(isRed = true) }, pays = 0)

/** One of which so many [played] reels show these windows. */
private fun green(played: Int, vararg windows: String): MoneyReels {
    val at = windows.map { window -> GreenMachine.rings.single().indices.first { GreenMachine.window(it) == window } }

    return GreenMachine.stopped(played, at, at.take(played).sumOf(GreenMachine::pays))
}

internal fun cashLessons(shown: Shown): List<Lesson> = listOf(
    Lesson(
        "The reels show what you win. Read them from left to right as one number, and skip a blank.",
        title = "Winning",
        shows = listOf(Scene(shown(cash("10-")), "A 1 and a 0 pay 10 credits."), Scene(shown(cash("2-5")), "A 2 and a 5 pay 25.")).captioned(),
    ),
    Lesson(
        "A bet of 1 credit plays the first reel, 5 credits play the first two, and 10 credits play all three. A reel that you don't play stays dark.",
        title = "Your bet",
        shows = listOf(Scene(shown(cash("25")), "With 5 credits bet, only two reels spin.")).captioned(),
    ),
    Lesson(
        "Zeros with no other digit in front of them are worth nothing. They stay, and the reels that you play beside them spin once more.",
        title = "Zeros",
        shows = listOf(Scene(shown(cash("-00")), "Two zeros stay."), Scene(shown(cash("100")), "The first reel spins again and stops on a 1, which pays 100.")).captioned(inOrder = true),
    ),
    Lesson(
        "After some wins, the lights turn red and the blank reels spin once more. You are paid only what the reels show then, which is always more.",
        title = "Red lights",
        shows = listOf(Scene(shown(cash("1--").reddened()), "A 1 stands alone as the lights turn red."), Scene(shown(cash("155")), "Two 5s join it, which pays 155.")).captioned(inOrder = true),
    ),
)

internal fun greenLessons(shown: Shown): List<Lesson> = listOf(
    Lesson(
        "Every bill that you can see on a reel you play pays what it says, wherever it stops.",
        title = "Winning",
        shows = listOf(Scene(shown(green(5, "5-5", "-1-", "---", "--W", "-T-")), "These five bills pay 41 credits.")).captioned(),
    ),
    Lesson(
        "Each credit that you bet plays one more reel, from the left. A reel that you don't play stays dim, and its bills pay nothing.",
        title = "Your bet",
        shows = listOf(Scene(shown(green(3, "5-5", "-1-", "---", "--W", "-T-")), "With 3 credits bet, the same bills pay only 11.")).captioned(),
    ),
)
