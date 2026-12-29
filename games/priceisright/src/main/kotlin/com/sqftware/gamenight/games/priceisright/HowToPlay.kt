package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Climb
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.numeral
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.seats

internal val howToPlay = listOf(
    Lesson("Know what things cost, and win them. Whoever has won the most by the end wins the game, with every prize counted at its price. Those are what things typically cost in US stores, so they're about right, not exact."),
    Lesson(
        "Each round starts with a prize that everyone bids on in turn, in whole dollars. The closest bid wins it, but a bid over the price can't win. So if you're last, bidding a dollar more than somebody else can be clever. An exact bid wins ${ContestantsRow.EXACT.dollars} more. With more than ${numeral(PriceIsRight.usualMost)} players, only ${numeral(ContestantsRow.ABREAST)} bid at a time, as on the show: whoever goes on stage makes room for somebody new.",
        title = "The bids",
        shows = bids,
    ),
    Lesson(
        "The winner comes on stage to play one of these games. Everyone comes on stage equally often, so if the winner has had their turns, the next closest goes. The rest of you are the audience: shout!",
        title = "On stage",
    ),
    Lesson("Plinko: you start with one chip. Then you see four small prizes, each with a price where only one digit is right. Pick that digit, and you win the prize and another chip. Drop your chips over any slot, and watch them fall through the pegs to a sum of money."),
    Lesson("Cliff Hangers: type the price of three small prizes. For every dollar that you're off, the climber takes a step up the mountain. If he takes more than ${Climb.STEPS} in all he falls off the cliff, and if he doesn't, you win a trip. Each small prize that he survives is yours too."),
    Lesson("Hi Lo: of six groceries, pick the ${HiLo.HIGH} that cost the most. If each of them costs more than all the others, you win the prize."),
    Lesson(
        "Then everyone spins the Big Wheel, whoever has won least first. Stay with what you get, or spin again and add it. The two closest to a dollar go on, but a sum over a dollar counts as nothing. Those who tie for a place spin once more. Exactly a dollar wins ${BigWheel.PERFECT.dollars}, and a spin for more.",
        title = "The Big Wheel",
    ),
    Lesson(
        "Last, the Showcase: two sets of big prizes, each with a car. The better spinner bids on the first or passes it to the other, and whoever is left bids on the second. Whoever is closer to the price of their own, without going over, wins it all. Within ${Showcases.BOTH.dollars}, they win both.",
        title = "The Showcase",
    ),
)

private val bids: Illustration get() {
    val chair = Product(Kind.PRIZE, cents = 600_00, "Rocking chair", "Made of oak, for your front porch")
    val line = seats(4)
    val bid = ContestantsRow(chair, line, line.toSet(), Notice(""), ContestantsRow.Stage.OPEN, line.zip(listOf(400, 610, 550, 551)).toMap())
    val best = bid.bids.getValue(checkNotNull(bid.onward()).winnings.keys.single())

    return Illustration(
        listOf(Scene(TableView(checkNotNull(bid.onward()).set(), board = PrintedBoard.STUDIO).part(0 until PrintedBoard.STUDIO.columns, 0 until 82))),
        "Four players have bid ${bid.bids.values.joinToString { it.dollars }} on a chair. The price is ${chair.price}, and ${best.dollars} wins it: the closest bid that isn't over the price.",
    )
}
