package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of 9-ball, won early by knocking the 2 into the 9, for a newcomer to watch. */
internal val recordedNineBall = Recording(seats = 2, seed = 8, still = 9, "Every shot has to hit the lowest ball first. Whoever sinks the 9 wins.", listOf(
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"y":-6000,"fast":5000}}""", "Bea breaks. The 1 is at the front, since even the break has to hit it first."),
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"toward":358472,"x":584,"y":-11380}}""", "The 3 fell, so Bea goes on. The 1 is the lowest, and she aims it at the corner."),
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"toward":358472,"x":584,"y":-11380,"fast":900}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":310819,"above":100,"x":2832,"y":6053}}""", "It missed, so it's Ann's turn. The 1 stopped close to the corner, an easy shot."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":310819,"above":100,"x":2832,"y":6053,"fast":600}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":91897,"above":200,"x":-3594,"y":9666}}""", "The 1 is in, so the 2 is next. But the 9 hides most of it from the cue ball."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":91897,"above":200,"x":-3594,"y":9666,"fast":1000}}""", ""),
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"toward":301116,"x":4821,"y":8201}}""", "Ann hit the 9 first. That's a foul, so Bea may put the cue ball anywhere."),
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"toward":301116,"x":4821,"y":8201}}""", "She has to hit the 2 first. But if that knocks the 9 in, it counts."),
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"toward":301116,"x":4821,"y":8201,"fast":1100}}""", "The 9 falls, and Bea wins with six balls still on the table!"),
))
