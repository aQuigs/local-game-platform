package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One round of Flip 7, up to seven different numbers, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 27046, still = 15, "Everyone is dealt a card. On your turn, flip another or stay. First to 200 points wins.", listOf(
    moved(0, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Ann flips a 7. With her 8, that makes 15 points so far."),
    moved(1, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Bea gets a 7 too."),
    moved(2, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Cy flips an 8."),
    moved(0, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Ann flips a 9. If a number ever comes to her twice, she busts and scores nothing."),
    moved(1, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Bea gets a Second Chance, which can save her from that once."),
    moved(2, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Cy also gets a 9."),
    moved(0, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Ann adds a 3."),
    moved(1, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Bea adds a 5."),
    moved(2, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Cy has 36 points with this 12."),
    moved(0, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Ann adds a 6, and has 33."),
    moved(1, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Bea flips a second 7. Her Second Chance saves her, and both cards go."),
    moved(2, """{"type":"say","word":"Stay"}""", "Cy stays. The 36 points are safe now, but Cy gets no more cards this round."),
    moved(0, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Ann flips a +8, which isn't a number that could come up twice."),
    moved(1, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Bea flips yet another 7. Nothing saves her now, so she busts."),
    moved(0, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Ann could stay on 41, but two more numbers would win her a bonus. She flips a 4."),
    moved(0, """{"type":"say","word":"Hit","at":[{"name":"deck"}]}""", "Ann goes on, and turns up a Flip Three. Only she is still in, so she has to flip three."),
    moved(0, """{"type":"say","word":"Flip (3 to go)","at":[{"name":"deck"}]}""", "The first is a 5. Seven different numbers end the round, and win her 15 extra points!"),
))
