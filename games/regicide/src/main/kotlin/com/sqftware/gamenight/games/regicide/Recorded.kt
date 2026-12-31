package com.sqftware.gamenight.games.regicide

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat

private val ann = Seat(0)
private val bea = Seat(1)

/** Two who take on all four jacks, the first of which comes back to fight for them. */
internal val recorded = Recording(seats = 2, seed = 6, still = 2, "An enemy comes up. Ann and Bea fight it together, a turn each.", listOf(
    Recorded(ann, attack(ann, 20, 2), "Ann attacks with the 10 of clubs. Clubs deal double, so 20: exactly the jack's health."),
    Recorded(ann, attack(ann, 10, 1, 3), "A pair can go together. The 5s deal 10, block 10, and draw until both hands are full."),
    Recorded(bea, attack(bea, 10, 5), "This jack is held off, so it doesn't hit. Bea's 10 defeats it exactly too."),
    Recorded(bea, attack(bea, 9, 4), "Bea goes on with the 9 of spades. It deals 9, and takes 9 off this jack's every hit."),
    Recorded(bea, discard(bea, 2, 2), "So the jack of diamonds hits Bea for only 1. She discards a 2 to cover it."),
    Recorded(ann, attack(ann, 14, 1), "It has 11 health left. The 7 of clubs deals 14, so it falls, and goes to the discards."),
    Recorded(ann, attack(ann, 10, 3), "Ann drew the jack of spades that she defeated first. Now it fights for her, as a 10."),
    Recorded(bea, attack(bea, 3, 1), "The jack of clubs is held off. Bea's 3 of hearts puts 3 discards back under the Tavern."),
    Recorded(ann, attack(ann, 9, 4), "The 9 of hearts is enough for the last 7. All the jacks are down. Next come the queens."),
))

private fun attack(seat: Seat, damage: Int, vararg cards: Int) = Move.Play(Regicide.hand(seat), cards.toList(), Regicide.played, word = "Attack for $damage")

private fun discard(seat: Seat, value: Int, vararg cards: Int) = Move.Play(Regicide.hand(seat), cards.toList(), Regicide.discards, word = "Discard $value")
