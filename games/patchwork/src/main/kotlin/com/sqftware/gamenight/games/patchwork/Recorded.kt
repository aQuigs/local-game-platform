package com.sqftware.gamenight.games.patchwork

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** How two Patchwork quilts begin, up to the first leather patch, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 4479, still = 12, "Ann and Bea each sew a quilt. Every patch costs buttons and time, as its tag says.", listOf(
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":10,"laid":{"set":10,"shape":"L4","y":6}}""", "Ann buys one of the three patches by the pawn. It costs 4 buttons and 2 spaces of time."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":3,"laid":{"set":3,"shape":"T5","x":1}}""", "Bea is farther back in time, so it's her turn. Her patch takes 5 spaces."),
    moved(0, """{"type":"say","word":"Advance for 4 buttons"}""", "Ann has one button left, too few to buy. She moves just past Bea, for a button a space."),
    moved(1, """{"type":"say","word":"Advance for 2 buttons"}""", "Bea does the same. Each button passed on the way also pays what's sewn on the quilt."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":9,"laid":{"set":9,"shape":"L4","lie":2,"y":5}}""", "Ann's next patch takes 6 spaces, but has two buttons. Now her quilt pays 3 at a time."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":23,"laid":{"set":23,"shape":"V3"}}""", "That puts Bea far behind. She buys a cheap patch, which takes only 3 spaces."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":20,"laid":{"set":20,"shape":"N","lie":1,"x":3}}""", "She's still behind, so she plays again. That can go on for several turns in a row."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":6,"laid":{"set":6,"shape":"Z6","y":3}}""", "Ann lays this one over her others. Squares left bare cost points at the end."),
    moved(1, """{"type":"say","word":"Advance for 2 buttons"}""", "Bea can't afford any of the three patches now, so she advances."),
    moved(0, """{"type":"say","word":"Advance for 2 buttons"}""", "Neither can Ann, so she advances as well."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":13,"laid":{"set":13,"shape":"X","x":1,"y":3}}""", "Bea buys a patch with two more buttons on it. Now her quilt pays 5."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":18,"laid":{"set":18,"shape":"S4","x":2,"y":5}}""", "Ann's patch fits right in between her others, and her quilt pays her 4."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":15,"laid":{"set":15,"shape":"U","lie":3,"x":2,"y":7}}""", "Still behind, she buys another, and is the first to come to a leather patch."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":33,"laid":{"set":33,"shape":"I1","x":4,"y":6}}""", "It's free, and covers one square. The most buttons win, less two for each bare square."),
))
