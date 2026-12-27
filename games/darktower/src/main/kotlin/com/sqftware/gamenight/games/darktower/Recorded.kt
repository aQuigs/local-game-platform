package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** One band in Dark Tower on its way to the first key, for a newcomer to watch. */
internal val recorded = Recording(seats = 1, seed = 1320, still = 14, "Ann leads 10 warriors to find three keys. She's alone here, but with others it's a race.", listOf(
    moved(0, """{"type":"flip","from":{"name":"A-Citadel"},"to":{"name":"A-Citadel"}}""", "She starts at the Citadel of her own kingdom."),
    moved(0, """{"type":"play","from":{"name":"A-Citadel"},"positions":[0],"to":{"name":"a16"}}""", "On her turn she steps to a space beside hers, toward the next kingdom."),
    moved(0, """{"type":"say","word":"Move","token":{"picture":7007,"name":"Move"}}""", "Then she presses a key of the tower, here Move, and it says what happens. She's safe."),
    moved(0, """{"type":"play","from":{"name":"a16"},"positions":[0],"to":{"name":"a15"}}""", "Another turn, another step."),
    moved(0, """{"type":"say","word":"Move","token":{"picture":7007,"name":"Move"}}""", "This time the tower lights up. Plague takes 2 of her 10 warriors."),
    moved(0, """{"type":"play","from":{"name":"a15"},"positions":[0],"to":{"name":"a3"}}""", "She goes on with 8."),
    moved(0, """{"type":"say","word":"Move","token":{"picture":7007,"name":"Move"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"a3"},"positions":[0],"to":{"name":"F1"}}""", "This is the Frontier, between her kingdom and the next one."),
    moved(0, """{"type":"say","word":"Frontier","token":{"picture":7010,"name":"Frontier"}}""", "She presses Frontier, and crosses into Brynthia. Each foreign kingdom hides a key."),
    moved(0, """{"type":"play","from":{"name":"F1"},"positions":[0],"to":{"name":"b22"}}""", "In a Tomb or a Ruin, she may find it, but also Brigands."),
    moved(0, """{"type":"say","word":"Move","token":{"picture":7007,"name":"Move"}}""", "Once she's home with all three keys, she can storm the Dark Tower. That wins the game."),
    moved(0, """{"type":"play","from":{"name":"b22"},"positions":[0],"to":{"name":"B-Tomb"}}""", "This square building is the Tomb."),
    moved(0, """{"type":"say","word":"Tomb","token":{"picture":7006,"name":"Tomb/Ruin"}}""", "She opens it, and Brigands attack."),
    waited(2, "There are 6 of them, against her 8 warriors."),
    waited(3, "The tower decides each round. Ann wins this one, which leaves only half of them."),
    waited(3, "She wins again. A lost round would have cost her a warrior."),
    waited(3, "That was the last one. She finds gold, and the first of the three keys, the Brass Key."),
))
