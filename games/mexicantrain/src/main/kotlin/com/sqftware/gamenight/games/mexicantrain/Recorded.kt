package com.sqftware.gamenight.games.mexicantrain

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Mexican Train, with a train that opens and doubles that are covered, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1645, still = 12, "Everyone has 15 tiles, and wants to be the first to get rid of them all.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[14],"to":{"name":"train","seat":0},"word":"Play"}""", "Everyone starts a train from the engine, the double 12. Ann plays the 12-10 on hers."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[13],"to":{"name":"train","seat":1},"word":"Play"}""", "Bea starts hers with the 12-9. The halves that touch always have to match."),
    moved(2, """{"type":"flip","from":{"name":"boneyard"},"to":{"name":"hand","seat":2},"word":"Draw a tile"}""", "Cy has no 12, and has to draw a tile."),
    moved(2, """{"type":"say","word":"Open your train","at":[{"name":"train","seat":2}]}""", "That one doesn't fit either. So Cy's train is open, and gets a marker."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[11],"to":{"name":"train","seat":2},"word":"Play"}""", "Everyone may play on an open train. Ann gets rid of the 12-1 there."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[13],"to":{"name":"train"},"word":"Play"}""", "Bea starts the Mexican Train, which belongs to nobody and is always open."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[8],"to":{"name":"train","seat":2},"word":"Play"}""", "Now Cy can go on from Ann's 1. The marker comes off, so the train is Cy's alone again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[10],"to":{"name":"train","seat":0},"word":"Play"}""", "Ann plays a double. She has to cover it with another tile right away."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9],"to":{"name":"train","seat":0},"word":"Play"}""", "The 10-8 does that. Without a 10, she'd draw, and open her train if that didn't fit."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"train"},"word":"Play"}""", "Bea may use her own train or the Mexican Train, and adds the 11-4 to that one."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[7],"to":{"name":"train","seat":2},"word":"Play"}""", "Cy plays the 7-0."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"train","seat":0},"word":"Play"}""", "Ann plans ahead: after the 8-6, her 6-4, 9-4, 9-2 and 3-2 could follow in a row."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"train","seat":1},"word":"Play"}""", "Bea adds the 9-3 to hers."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"train","seat":2},"word":"Play"}""", "Cy plays a double too, the double blank, and has to go again."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"train","seat":2},"word":"Play"}""", "The 0-6 covers it."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"train","seat":0},"word":"Play"}""", "Ann goes on with the 6-4. The round ends as soon as someone has played their last tile."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"train","seat":1},"word":"Play"}""", "Then the others score the dots they still hold, and the fewest after five rounds wins."),
))
