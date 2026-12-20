package com.sqftware.gamenight.games.balderdash

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A round of Balderdash, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 231, still = 8, "Everyone makes up an answer to an odd question, and votes for the real one.", listOf(
    moved(2, """{"type":"roll","pile":{"name":"die"}}""", "Cy is the Dasher this round, and rolls for the question. What does \u201cgroak\u201d mean?"),
    moved(0, """{"type":"write","word":"Use it","least":1,"most":100,"spaced":true,"signs":"1234567890","text":"TO WALK LIKE A FROG"}""", "Everyone else makes up an answer. Ann writes, \u201cto walk like a frog.\u201d"),
    moved(1, """{"type":"write","word":"Use it","least":1,"most":100,"spaced":true,"signs":"1234567890","text":"A SMALL WOODEN BOAT"}""", "Bea writes, \u201ca small wooden boat.\u201d"),
    moved(3, """{"type":"write","word":"Use it","least":1,"most":100,"spaced":true,"signs":"1234567890","text":"THE SOUND OF AN OLD DOOR"}""", "Dee writes, \u201cthe sound of an old door.\u201d"),
    moved(2, """{"type":"say","word":"Read them"}""", "Cy sees which one is real, and reads them all out. Then everyone votes in turn."),
    moved(3, """{"type":"play","from":{"name":"papers"},"positions":[0],"to":{"name":"drawn"},"word":"Vote"}""", "Dee votes for Ann's. That's a point for Ann."),
    moved(0, """{"type":"play","from":{"name":"papers"},"positions":[3],"to":{"name":"drawn"},"word":"Vote"}""", "Ann votes for the one about staring. It's the real one, which is worth 2 points."),
    moved(1, """{"type":"play","from":{"name":"papers"},"positions":[0],"to":{"name":"drawn"},"word":"Vote"}""", "Bea falls for Ann's too: another point. Ann goes 4 spaces toward Finish."),
))
