package com.sqftware.gamenight.games.snap

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Two cards alike turned up and snapped at once, which players who only guess hardly ever do. */
internal val glimpsed = Recording(seats = 4, seed = 8, still = 5, "", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"faceUp","seat":0}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"faceUp","seat":1}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"faceUp","seat":2}}""", ""),
    moved(3, """{"type":"flip","from":{"name":"deck","seat":3},"to":{"name":"faceUp","seat":3}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"faceUp","seat":0}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"faceUp","seat":1}}""", ""),
    moved(0, """{"type":"say","word":"Snap!"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"faceUp","seat":2}}""", ""),
    moved(3, """{"type":"flip","from":{"name":"deck","seat":3},"to":{"name":"faceUp","seat":3}}""", ""),
))
