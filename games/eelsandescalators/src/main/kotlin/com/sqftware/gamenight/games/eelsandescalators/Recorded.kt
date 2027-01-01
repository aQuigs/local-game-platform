package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** What it shows, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 6800, still = 25, "Ann and Bea take turns laying out the board. Then the first to get to FINISH wins.", listOf(
    moved(1, """{"type":"play","from":{"name":"“You Lose” Eel 8 at 78, 196, 0"},"positions":[0],"to":{"name":"9"}}""", "Bea starts with the “You Lose” Eel. Whoever stops at its tail, on 9, is out."),
    moved(1, """{"type":"say","word":"Done"}""", ""),
    moved(0, """{"type":"play","from":{"name":"Escalator 1 at 78, 196, 0"},"positions":[0],"to":{"name":"38"}}""", "Ann lays an Escalator. It takes whoever stops at its foot up to its other end."),
    moved(0, """{"type":"play","from":{"name":"Escalator 1 at 37, 38, 180"},"positions":[0],"to":{"name":"51"}}""", ""),
    moved(0, """{"type":"say","word":"Done"}""", ""),
    moved(0, """{"type":"play","from":{"name":"Eel 4 at 78, 196, 0"},"positions":[0],"to":{"name":"24"}}""", "Now an Eel. Whoever stops at its mouth slides down to its tail."),
    moved(0, """{"type":"say","word":"Done"}""", ""),
    moved(1, """{"type":"play","from":{"name":"Escalator 2 at 78, 196, 0"},"positions":[0],"to":{"name":"37"}}""", "They go on in turn until there are three of each."),
    moved(1, """{"type":"say","word":"Done"}""", ""),
    moved(1, """{"type":"play","from":{"name":"Eel 5 at 78, 196, 0"},"positions":[0],"to":{"name":"28"}}""", ""),
    moved(1, """{"type":"say","word":"Done"}""", ""),
    moved(0, """{"type":"play","from":{"name":"Escalator 3 at 78, 196, 0"},"positions":[0],"to":{"name":"30"}}""", ""),
    moved(0, """{"type":"say","word":"Done"}""", ""),
    moved(0, """{"type":"play","from":{"name":"Eel 6 at 78, 196, 0"},"positions":[0],"to":{"name":"49"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"Eel 6 at 77, 38, 284"},"positions":[0],"to":{"name":"45"}}""", ""),
    moved(0, """{"type":"say","word":"Done"}""", "Both get a character whose power works once. Ann is Patrick, and Bea is Larry."),
    moved(1, """{"type":"say","word":"Roll","at":[{"name":"dice"}]}""", "Bea rolls a 2 and an Eel: go 2 spaces, or just 1 toward the nearest Eel."),
    moved(1, """{"type":"play","from":{"name":"Blue pawn at 24, 164"},"positions":[0],"to":{"name":"1"}}""", "She goes 1, to stop on a picture of an Escalator. That gets her an Escalator card."),
    moved(1, """{"type":"say","word":"End turn"}""", ""),
    moved(0, """{"type":"say","word":"Roll","at":[{"name":"dice"}]}""", "Ann rolls two numbers, so she goes that many spaces, and gets an Escalator card too."),
    moved(0, """{"type":"play","from":{"name":"Red pawn at 11, 164"},"positions":[0],"to":{"name":"6"}}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"character","seat":1}}""", "Bea is in last place, and her card is for whoever is. She rides up to 36."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"character","seat":0}}""", "Ann has a good card as well, and catches up. Every round ends with a card for everyone."),
    moved(1, """{"type":"say","word":"Roll","at":[{"name":"dice"}]}""", "Two Eels! Bea will have to slide down the nearest one."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"character","seat":0}}""", "First, she wants Ann to slide down the two nearest Eels in a row."),
    moved(0, """{"type":"play","from":{"name":"character","seat":0},"positions":[0],"to":{"name":"character","seat":1}}""", "Patrick sends that back to Bea! Her second Eel is the “You Lose” one, so she's out."),
    moved(0, """{"type":"say","word":"Roll","at":[{"name":"dice"}]}""", "Ann rolls a 1 and an Escalator, and there's an Escalator to ride on 37."),
    moved(0, """{"type":"play","from":{"name":"Red pawn at 140, 68"},"positions":[0],"to":{"name":"37"}}""", "It takes her up to 40, where she gets another Escalator card."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"character","seat":0}}""", "She plays that right away. The nearest one is on 38, and goes all the way up to 51."),
    moved(1, """{"type":"say","word":"Roll","at":[{"name":"dice"}]}""", "Bea needs two pictures to come back, and rolls them. She starts over as Sandy."),
    moved(0, """{"type":"say","word":"Roll","at":[{"name":"dice"}]}""", "Ann rolls a 2 and an Escalator, and FINISH is 2 spaces away."),
    moved(0, """{"type":"play","from":{"name":"Red pawn at 160, 29"},"positions":[0],"to":{"name":"FINISH"}}""", "She gets there first, and wins!"),
))
