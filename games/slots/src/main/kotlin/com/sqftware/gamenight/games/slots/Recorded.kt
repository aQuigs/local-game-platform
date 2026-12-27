package com.sqftware.gamenight.games.slots

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** Three spins of the machine that comes first, up to its free games, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 12291, still = 9, "Everyone has 10,000 credits, and plays a slot machine of their own.", listOf(
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"key4.256"}],"token":{"picture":41000,"name":"Spin"}}""", "Ann spins. That costs her 100 credits, and plays 50 lines across the reels."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"key4.256"}],"token":{"picture":41000,"name":"Spin"}}""", ""),
    waited(9),
    waited(4, "Bea spins hers too, on the small screen below. Neither of them wins."),
    moved(0, """{"type":"say","word":"Bet 50","at":[{"name":"key4.185"}],"token":{"picture":39000,"name":"Bet 50"}}""", "Each bet has bubbles of its own. Ann changes to 50, which has three at the bottom."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"key4.256"}],"token":{"picture":41000,"name":"Spin"}}""", "Bubbles are wild, so they stand for any symbol. They rise a row with each spin."),
    waited(10),
    waited(12, "One stops on the Ocean Magic logo there. It bursts, and turns all around it wild too."),
    waited(41, "Three or more alike on a line from the left win. Ann has so many that they pay 1,710!"),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"key4.256"}],"token":{"picture":41000,"name":"Spin"}}""", "She spins again, and the bubbles rise another row."),
    waited(22),
    waited(24, "This wins only 75, but there are three treasure chests! They win free games."),
    moved(0, """{"type":"pointat","pile":{"name":"screen","seat":0},"position":0}""", "Ann may tap five bubbles, to see how many free games each one hides. First, just 1."),
    moved(0, """{"type":"pointat","pile":{"name":"screen","seat":0},"position":0}""", "The second hides 4."),
    moved(0, """{"type":"pointat","pile":{"name":"screen","seat":0},"position":0}""", "The third has 3 more."),
    moved(0, """{"type":"pointat","pile":{"name":"screen","seat":0},"position":0}""", "This one has 2."),
    moved(0, """{"type":"pointat","pile":{"name":"screen","seat":0},"position":0}""", "The last has 4, so Ann has won 14 free games."),
    waited(21),
    waited(12, "The free games go by themselves, and cost her nothing."),
    waited(15, "What they win is hers too. Whoever has the most credits at the end wins."),
))
