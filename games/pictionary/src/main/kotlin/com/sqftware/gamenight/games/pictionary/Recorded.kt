package com.sqftware.gamenight.games.pictionary

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

private val snowballs = Drawing(listOf(
    434603, 482593, 528596, 571608, 611629, 645656, 672696, 685733, 690779, 681817, 663853, 633887, 591911, 548931, 501935, 457930, 412913, 370890,
    343859, 320823, 311780, 314740, 324699, 349664, 383631, 425608, 467599, -1, 464382, 495379, 532382, 564391, 589410, 610432, 626462, 631490, 628520,
    622551, 607573, 581597, 551611, 521618, 488623, 456614, 428605, 401583, 385561, 374533, 367500, 371473, 386440, 400416, 426398, 457383, 486378, -1,
    455228, 479220, 498217, 520215, 542227, 560239, 572252, 580272, 585288, 585310, 580329, 568348, 553364, 534378, 517380, 493383, 472378, 456374,
    436358, 421339, 414321, 414300, 411284, 422259, 434241, 451233, 472222, -1,
))

private val snowman = snowballs + listOf(
    391231, 498228, 608232, -1, 437224, 436163, 438098, 502091, 564094, 563157, 559225, -1, 436197, 503192, 566198, -1, 477284, 473289, 467291, 462290,
    461283, 463278, 468276, 475280, 476285, -1, 537283, 535288, 531290, 524288, 522281, 524275, 532275, 536278, 539284, -1, 499300, 597320, 504325,
    500302, -1, 541335, 537340, 526346, 516352, 505353, 493355, 482351, 473349, 464343, 458333, -1, 384467, 300406, 205354, -1, 260384, 251326, -1,
    261384, 196400, -1, 616470, 702409, 798356, -1, 742390, 754328, -1, 743388, 808405, -1, 509452, 506459, 500462, 494457, 491452, 495444, 500443,
    506446, 508454, -1, 510503, 506509, 500510, 494509, 490502, 494495, 502494, 507497, 509503, -1, 508552, 507558, 500561, 492558, 491551, 493546,
    502544, 506546, 508554, -1, 119928, 300944, 502935, 698947, 880933, -1,
)

/** The first drawing of a game of Pictionary, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 242, still = 4, "Two teams race along the board by guessing each other's drawings.", listOf(
    moved(0, """{"type":"say","word":"Take a card"}""", "Ann draws first for Red, and peeks at the word: snowman. Nobody else sees it."),
    moved(0, """{"type":"say","word":"Start timer"}""", "Ann starts the timer. Red has one minute to guess it."),
    moved(2, """{"type":"say","word":"Type a guess"}""", "Cy is on Ann's team. You guess out loud, or type it if you're somewhere else.", mapOf(0 to snowballs)),
    moved(2, """{"type":"write","word":"Guess","least":1,"most":24,"spaced":true,"text":"GHOST"}""", "Cy guesses a ghost, so Ann adds a hat and a carrot.", mapOf(0 to snowman)),
    moved(2, """{"type":"write","word":"Guess","least":1,"most":24,"spaced":true,"text":"SNOWMAN"}""", "That's it! Red got it in time, so they roll, and draw again."),
    moved(2, """{"type":"roll","pile":{"name":"die"}}""", "Cy rolls, and draws next. The square's color says what: orange is an action."),
))
