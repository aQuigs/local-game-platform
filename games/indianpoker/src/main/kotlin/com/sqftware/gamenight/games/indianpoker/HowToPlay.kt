package com.sqftware.gamenight.games.indianpoker

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.indianpoker.IndianPoker.ANTE
import com.sqftware.gamenight.games.indianpoker.IndianPoker.ANTE_RISES
import com.sqftware.gamenight.games.indianpoker.IndianPoker.ENDLESS
import com.sqftware.gamenight.games.indianpoker.IndianPoker.NO_LIMIT
import com.sqftware.gamenight.games.indianpoker.IndianPoker.ante
import com.sqftware.gamenight.games.indianpoker.IndianPoker.card
import com.sqftware.gamenight.games.indianpoker.IndianPoker.check
import com.sqftware.gamenight.games.indianpoker.IndianPoker.chipsOption
import com.sqftware.gamenight.games.indianpoker.IndianPoker.handsOption
import com.sqftware.gamenight.games.indianpoker.IndianPoker.raiseOption
import com.sqftware.gamenight.games.indianpoker.IndianPoker.raises
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.buyInOption
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.seats

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Everyone can see your card but you. Bet that it's the highest, or scare the others into folding. " +
            if (rules[handsOption] == ENDLESS) "Win every chip to win the game." else "Whoever has the most chips after ${rules[handsOption]} hands wins.",
    ),
    Lesson(
        "Everyone buys in for ${rules[buyInOption].dollars}, which is ${rules[chipsOption]} chips. Each hand, put $ANTE in the pot, then take a card and hold it to your forehead without looking." +
            if (rules[handsOption] == ENDLESS) " Every $ANTE_RISES hands, what you put in goes up by 1." else "",
        title = "Each hand",
        shows = hand(rules),
    ),
    Lesson(
        "Bet in turn, from the dealer's left. If nobody has bet, check to stay in for free, or bet. Once somebody has bet, call to match them, raise to bet more, or fold to drop out. " +
            "You can raise by ${raises(rules).joinToString(" or ")}${if (rules[raiseOption] == NO_LIMIT) " or go all in" else ""}.",
        title = "Betting",
    ),
    Lesson("If you run short, you can still call with all you have left. Then you can win only as much from each player as you put in yourself."),
    Lesson(
        "When everyone still in has put in the same, look at your card. The highest takes the pot, and aces are high. A tie splits it. If everyone else folds, you win whatever you have.",
        title = "Winning the pot",
    ),
)

/** One that everybody checks in, as you see it. */
private fun hand(rules: Rules): Illustration {
    val everyone = seats(4)
    val you = everyone.first()

    fun IndianPokerState.making(seat: Seat, move: Move) = IndianPoker.choices(this, seat).single { it.move == move }.effect(move)

    fun IndianPokerState.shown() = TableView(
        IndianPoker.view(this, you).piles.filter { pile -> pile.id in everyone.map { card(it) } }.map { if (it.id.seat in won) it.copy(glow = mapOf(0 to Glow.WON)) else it },
    )

    val dealt = everyone.fold(IndianPoker.laidOut(everyone.size, cards("KH 9C 4D QS").reversed(), rules)) { state, seat -> state.making(seat, ante(seat)) }
    val over = checkNotNull(IndianPoker.onward(everyone.fold(dealt) { state, seat -> state.making(seat, check) }))

    val scenes = listOf(
        Scene(dealt.shown(), "While you bet, you see every card but yours."),
        Scene(over.shown(), "Then every card is turned up, and the highest takes the pot: here, yours."),
    )

    return scenes.captioned(inOrder = true)
}
