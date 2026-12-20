package com.sqftware.gamenight.games.familyfeud

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A round of Family Feud, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 428, still = 8, "Two families guess what 100 people said in a survey.", listOf(
    moved(0, """{"type":"say","word":"Start"}""", "Red is Ann and Cy, and Blue is Bea and Dee. Ann and Dee come to the podium first."),
    moved(0, """{"type":"say","word":"Buzz in","at":[{"name":"question"}]}""", "Ann buzzes in before Dee does."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"MUSTARD"}""", "Mustard is the top answer, so Ann's family can play or pass."),
    moved(0, """{"type":"say","word":"Play"}""", "Red plays, so now Ann and Cy take turns to find every answer. They can't help each other."),
    moved(2, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"KETCHUP"}""", "Cy's ketchup is up there too. It gets a point for everyone who said it."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"BACON"}""", "Ann's bacon isn't. That's a strike."),
    moved(2, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"ONIONS"}""", "Cy's onions are."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"RELISH"}""", "So is Ann's relish."),
    moved(2, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"PEANUT BUTTER"}""", "Cy's peanut butter is strike two."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"OLIVES"}""", "Ann's olives are strike three! Now Blue can steal all the points with one answer."),
    moved(1, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"CHEESE"}""", "Bea says cheese, and it's up there. The 82 points go to Blue."),
))
