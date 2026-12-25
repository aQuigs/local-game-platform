package com.sqftware.gamenight.games.solitaire

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first moves of a deal that goes well: aces go home, and what they lay on is turned up. */
internal val glimpsed = Recording(seats = 1, seed = 250, still = 3, "", listOf(
    moved(0, """{"type":"play","from":{"name":"column0","seat":0},"positions":[0],"to":{"name":"home0","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"column3","seat":0},"positions":[3],"to":{"name":"home0","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"column3","seat":0},"positions":[2],"to":{"name":"home1","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"column3","seat":0},"positions":[1],"to":{"name":"home2","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"column1","seat":0},"positions":[1],"to":{"name":"column0","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"column4","seat":0},"positions":[4],"to":{"name":"column0","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"column6","seat":0},"positions":[6],"to":{"name":"column3","seat":0},"most":1}""", ""),
))
