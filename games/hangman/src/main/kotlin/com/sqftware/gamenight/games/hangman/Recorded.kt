package com.sqftware.gamenight.games.hangman

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One word of Hangman, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 2, still = 14, "One player thinks up a word, and the others guess it a letter at a time.", listOf(
    moved(2, """{"type":"write","word":"Use it","least":2,"most":24,"spaced":true,"text":"ROBOT"}""", "Cy types a word where nobody else looks. It has five letters."),
    moved(0, """{"type":"say","word":"E"}""", "Ann calls E, the letter there is the most of in English."),
    moved(2, """{"type":"say","word":"Draw the next part","at":[{"name":"paper"}]}""", "There's no E, so Cy draws the man's head."),
    moved(1, """{"type":"say","word":"O"}""", "Bea calls O."),
    moved(2, """{"type":"say","word":"Write O","at":[{"name":"paper"}]}""", "It goes in two places, and Cy taps the paper to write in both."),
    moved(2, """{"type":"say","word":"Write O","at":[{"name":"paper"}]}""", ""),
    moved(0, """{"type":"say","word":"A"}""", "Ann calls A."),
    moved(2, """{"type":"say","word":"Draw the next part","at":[{"name":"paper"}]}""", "There's no A, so Cy draws the man's body. Six misses and he hangs."),
    moved(1, """{"type":"say","word":"T"}""", "Bea calls T."),
    moved(2, """{"type":"say","word":"Write T","at":[{"name":"paper"}]}""", "It's the last letter, and Cy writes it in."),
    moved(0, """{"type":"say","word":"S"}""", "Ann calls S."),
    moved(2, """{"type":"say","word":"Draw the next part","at":[{"name":"paper"}]}""", "There's no S, so Cy draws an arm."),
    moved(1, """{"type":"say","word":"R"}""", "Bea calls R."),
    moved(2, """{"type":"say","word":"Write R","at":[{"name":"paper"}]}""", "It's the first letter, and Cy writes it in."),
    moved(0, """{"type":"say","word":"Guess the word"}""", "Ann thinks she knows it. On your turn, you can guess the whole word instead."),
    moved(0, """{"type":"write","word":"Guess it","least":1,"most":1,"blanks":"RO_OT","text":"B"}""", "Ann guesses ROBOT."),
    moved(2, """{"type":"say","word":"Write it in","at":[{"name":"paper"}]}""", "She's right, and scores a point. Someone else thinks of the next word."),
))
