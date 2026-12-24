package com.sqftware.gamenight.games.ratscrew

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Two cards alike turned up and slapped at once, which players who only guess hardly ever do. */
internal val glimpsed = Recording(seats = 4, seed = 18, still = 4, "", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", ""),
    moved(3, """{"type":"flip","from":{"name":"deck","seat":3},"to":{"name":"pile"}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", ""),
    moved(0, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":0},"word":"Slap"}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
))
