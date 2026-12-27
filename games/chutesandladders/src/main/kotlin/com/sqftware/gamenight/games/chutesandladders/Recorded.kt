package com.sqftware.gamenight.games.chutesandladders

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Chutes and Ladders, by its longest ladder and three chutes, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 2394, still = 7, "Whoever gets to square 100 first, at the top left, wins.", listOf(
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 4. That square is the bottom of a ladder, so her pawn climbs to 14."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins only 1, but that's a longer ladder. She's on 38 already."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 3. Nothing happens on 17."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins 5, and goes to 43."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 6, past the ladder on 21. It only helps whoever stops right there."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins 2. The tops of two chutes are just ahead of her."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 5, just what she needs for the longest ladder. It goes all the way up to 84."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins 4 and stops at the top of a chute, so she slides down to 11."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 5. Now she needs exactly 11 more, since nobody can go past 100."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins 1. She's a long way behind."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 6, and stops at the top of a chute too. She slides down to 75."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins 4. That's another chute, and she's back on 6."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 5. The ladder on 80 goes straight up to 100, so she wins!"),
))
