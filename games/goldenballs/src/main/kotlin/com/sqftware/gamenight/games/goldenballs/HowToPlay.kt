package com.sqftware.gamenight.games.goldenballs

import com.sqftware.gamenight.games.goldenballs.GoldenBalls.LAST
import com.sqftware.gamenight.games.goldenballs.GoldenBalls.WON
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.seats

internal val howToPlay = listOf(
    Lesson("Every gold ball has a sum of money in it, or it's a killer. Try to still be in at the end, when the last two play for the money."),
    Lesson(
        "Everyone gets the same number of balls. Open your front row for all to see. Only you can peek at your back row. Now say what's in your back row. You can lie! Money is a reason to keep you, and killers are a reason to get rid of you.",
        title = "Your balls",
        shows = balls,
    ),
    Lesson(
        "Then tap whoever you want out. You can change your vote until everyone has voted. The votes are read out, but not whose they were. Whoever has the most is out. " +
            "If it's a tie, vote again between those who tied. If they tie again, they each draw a ball, and whoever has the killer is out.",
        title = "The vote",
    ),
    Lesson("All the balls are opened, so you'll see who lied. Whoever is out bins theirs. The rest go back in the machine with some new ones and one more killer, and everyone left gets new balls."),
    Lesson(
        "Once two players are left, $LAST closed balls go on the table. Take turns: pick one to bin, and then one to win. Money adds to the total, but a killer divides it by 10. You stop once $WON are won.",
        title = "The last two",
    ),
    Lesson(
        "Then you each choose in secret: split or steal. If you both split, you both win the game. If only one player steals, that player wins. If you both steal, nobody wins. So talk it over first. Can you trust each other?",
        title = "Split or steal",
        shows = choices,
    ),
)

private val balls: Illustration get() {
    val hand = listOf(500, 12_000, KILLER, 40)
    val seat = Seat(0)
    val view = GoldenState(seed = 0, players = 4, bank = emptyList(), hands = seats(4).associateWith { hand }, phase = Phase.VOTING, opened = setOf(GoldenBalls.ball(seat, 0), GoldenBalls.ball(seat, 1))).view(seat)

    // Of the four players, only the first
    fun shown(isPeeking: Boolean, caption: String) = Scene((if (isPeeking) view.peeked else view).unpeeked.part(0 until 42, 0 until 46), caption)

    return Illustration(
        listOf(shown(isPeeking = false, "Everyone sees"), shown(isPeeking = true, "Only you see")),
        "Everyone sees that the two balls of your front row have ${hand[0].dollars} and ${hand[1].dollars} in them, and that the two of your back row are closed. Only you see what's in those: a killer and ${hand[3].dollars}.",
    )
}

private val choices: Illustration get() {
    // Every second ball is one that they won
    val last = GoldenState(seed = 0, players = 4, bank = emptyList(), out = listOf(Seat(2), Seat(3)), phase = Phase.OPENED, table = List(LAST) { 4_000 }, taken = List(LAST) { it })

    fun chosen(first: Boolean, second: Boolean, says: (List<Int>) -> String) = last.copy(steals = mapOf(Seat(0) to first, Seat(1) to second)).let { Scene(it.view(Seat(0)).part(0 until PrintedBoard.STUDIO.columns, 37 until 82), says(GoldenBalls.takings(it).each)) }

    val scenes = listOf(
        chosen(first = false, second = false) { "You both split: you get ${it[0].dollars} each." },
        chosen(first = true, second = false) { "One player steals, and gets all ${it[0].dollars}. The other gets ${it[1].dollars}." },
        chosen(first = true, second = true) { "You both steal: nobody gets anything." },
    )

    return scenes.captioned("Each of the last two opens a ball that says split or steal.")
}
