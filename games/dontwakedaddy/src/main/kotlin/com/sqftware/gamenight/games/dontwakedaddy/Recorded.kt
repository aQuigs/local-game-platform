package com.sqftware.gamenight.games.dontwakedaddy

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Don't Wake Daddy, in which he is woken once and the star wins it, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 13839, still = 4, "The first one to tiptoe to the refrigerator wins, but nobody wants to wake Daddy.", listOf(
    moved(2, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Cy goes to the first yellow space. It's a noisy one, but Cy has its card, so it's safe."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann's red space has roller skates, and Cy has that card. So she has to press the clock."),
    moved(0, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", "She has to press it 3 times. Nobody knows which press will wake Daddy."),
    moved(0, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", "The second one does! Ann runs back to bed, but she gets the roller skates card."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins yellow. Cy is on the first yellow space, so she goes on to the next."),
    moved(2, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Cy passes Bea's space the same way, and has the card of the parrot."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Red takes Ann to the roller skates again. This time she has the card, so she's safe."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea stops on a plain space. That's safe for everyone."),
    moved(2, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Cy lands on a falling picture without having its card, and has to press 2 times."),
    moved(2, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", "Everyone's presses add up, so each one is riskier than the last."),
    moved(2, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", "Daddy sleeps on, so Cy can stay."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann goes to the next red space. It's a plain one, but she's far behind."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea's next space has a fruit bowl. She doesn't have the card, and has to press 4 times."),
    moved(1, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", "Any of these could send her all the way back to bed."),
    moved(1, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", ""),
    moved(1, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", ""),
    moved(1, """{"type":"say","word":"Press","at":[{"name":"bed"}]}""", "That was the last one, and Daddy is still asleep."),
    moved(2, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Cy goes to the last space of all. Any color would win on the next turn."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "But Ann spins the star! It takes her one space past the leader, to the refrigerator."),
))
