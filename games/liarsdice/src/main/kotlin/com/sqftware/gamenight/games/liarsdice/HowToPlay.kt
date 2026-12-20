package com.sqftware.gamenight.games.liarsdice

import com.sqftware.gamenight.games.liarsdice.LiarsDice.numeral
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

private val bidder = Seat(0)
private val caller = Seat(1)

internal fun lessons(rules: Rules): List<Lesson> {
    val areWild = rules[LiarsDice.wildOption]
    val onOnes = areWild && rules[LiarsDice.onesOption]
    val canBeSpotOn = rules[LiarsDice.spotOnOption]

    return listOfNotNull(
        Lesson("Be the last player with any dice."),
        Lesson(
            "Everyone rolls ${numeral(rules[LiarsDice.diceOption])} dice, and you see only your own. Take turns bidding on how many dice of one number there are among everyone's, such as four 5s.",
            title = "Bidding",
        ),
        Lesson(
            "Each bid has to be higher than the last: more dice of any number, or just as many of a higher number.",
            title = "Higher bids",
            shows = bids(
                rules.bid(3, 4, "Say the last bid is three 4s."),
                rules.bid(4, 2, "Four 2s is higher: it's more dice.", after = Bid(3, 4)),
                rules.bid(3, 5, "Three 5s is higher: it's a higher number.", after = Bid(3, 4)),
                rules.bid(2, 6, "Two 6s is lower: it's fewer dice.", after = Bid(3, 4)),
            ),
        ),
        if (onOnes) {
            Lesson(
                "1s are wild. They count as whatever number is bid. You can bid on 1s too. Half as many of them, rounded up, beat a bid on another number. To go back to another number, bid more than twice as many. " +
                    "A round can't start with a bid on 1s, unless it's from a player with one die left.",
                title = "Wild 1s",
                shows = bids(
                    rules.bid(2, 1, "After three 4s, two 1s is higher.", after = Bid(3, 4)),
                    rules.bid(5, 2, "After two 1s, five 2s is higher.", after = Bid(2, 1)),
                    rules.bid(4, 6, "After two 1s, four 6s is lower.", after = Bid(2, 1)),
                ),
            )
        } else {
            Lesson("1s are wild. They count as whatever number is bid, so nobody bids on 1s.", title = "Wild 1s").takeIf { areWild }
        },
        rules.call(),
        Lesson(
            "Instead of calling the last bidder a liar, you can call their bid spot on. If there are exactly as many dice as were bid, everyone else loses a die. If not, you do.",
            title = "Spot on",
        ).takeIf { canBeSpotOn },
        Lesson("Whoever loses a die rolls everyone's dice again and bids first.${if (canBeSpotOn) " So does whoever was right to call a bid spot on." else ""}"),
    )
}

private fun bids(vararg bids: Scene) = bids.toList().captioned()

/** So many dice of a [face], marked for whether that may be bid [after] another bid. */
private fun Rules.bid(count: Int, face: Int, says: String, after: Bid? = null) =
    Scene(laid(List(count) { Die(face) }, kind = PieceKind.DIE), says, isAllowed = after?.let { allows(Bid(count, face), it) })

private fun Rules.allows(next: Bid, after: Bid): Boolean {
    val last = LiarsDice.round(List(2) { List(5) { Die(6) } }, rounds = 1, this, first = caller).copy(bids = listOf(bidder to after))

    return LiarsDice.choices(last, caller).any { it.move == LiarsDice.bidding(next) }
}

/** A bid that comes true only with a wild 1, once it is called. */
private fun Rules.call(): Lesson {
    val each = this[LiarsDice.diceOption]
    val held = listOf(listOf(5, 1, 3, 6, 2, 4), listOf(5, 5, 2, 4, 6, 3)).map { dice -> dice.take(each).map(::Die) }
    val bid = LiarsDice.round(held, rounds = 1, this, first = caller).copy(bids = listOf(bidder to Bid(4, 5)))
    val called = LiarsDice.choices(bid, caller).single { it.move == LiarsDice.liar }.run { effect(move) }
    val (theirs, own) = listOf(bidder, caller).map { seat -> checkNotNull(LiarsDice.view(called, caller).pile(LiarsDice.dice(seat))) }
    val (inTheirs, inOwn) = listOf(theirs, own).map { it.pieces.size - it.faded.size }

    val isWild = this[LiarsDice.wildOption]
    val counted = "There are ${numeral(inTheirs + inOwn)}${if (isWild) ", with the wild 1" else ""}, so the ${if (called.reveal?.losers == setOf(bidder)) "bidder" else "caller"} loses a die."

    return Lesson(
        "If you don't believe the last bid, call its player a liar instead of bidding. Everyone's dice are shown. If there are fewer than were bid, the bidder loses a die. If there are as many or more, you do. " +
            "In the picture, the bid was four 5s. $counted",
        title = "Calling a liar",
        shows = Illustration(
            listOf(
                Scene(TableView(listOf(theirs)), "The bidder has ${numeral(inTheirs)} that ${if (inTheirs == 1) "counts" else "count"}."),
                Scene(TableView(listOf(own)), "The caller has ${numeral(inOwn)} that count."),
            ),
            "The bid was four 5s. The bidder has ${held[0].said}. The caller has ${held[1].said}. $counted",
        ),
    )
}

private val List<Die>.said get() = joinToString { "${it.face}" }
