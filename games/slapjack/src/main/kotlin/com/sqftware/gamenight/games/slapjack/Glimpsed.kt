package com.sqftware.gamenight.games.slapjack

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A jack turned up and slapped at once, which players who only guess hardly ever do. */
internal val glimpsed = Recording(seats = 4, seed = 0, still = 5, "", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", ""),
    moved(3, """{"type":"flip","from":{"name":"deck","seat":3},"to":{"name":"pile"}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
    moved(0, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":0},"word":"Slap"}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", ""),
))
