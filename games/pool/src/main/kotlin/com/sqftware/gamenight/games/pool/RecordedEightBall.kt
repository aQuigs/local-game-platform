package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of 8-ball: a break, a miss, a scratch and the 8, for a newcomer to watch. */
internal val recordedEightBall = Recording(seats = 2, seed = 18, still = 15, "One player gets the solids, the other the stripes. Clear yours, then sink the 8.", listOf(
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"y":-6000,"fast":4900}}""", "Ann breaks. She shoots the white cue ball into the rack from behind the line."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":347642,"x":661,"y":-11309,"ball":4,"pocket":2}}""", "The 6 fell, so Ann goes on. She calls the 4 in the corner: both are ringed."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":347642,"x":661,"y":-11309,"ball":4,"pocket":2,"fast":1300}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":85504,"above":-250,"x":-1821,"y":10961,"ball":7,"pocket":3}}""", "The 4 is a solid, so Ann has the solids from now on. The 7 is next."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":85504,"above":-250,"x":-1821,"y":10961,"ball":7,"pocket":3,"fast":1600}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":209497,"x":2132,"y":11363,"ball":1,"pocket":0}}""", "She goes on as long as she sinks what she calls. The 1 has to go a long way."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":209497,"x":2132,"y":11363,"ball":1,"pocket":0,"fast":1000}}""", ""),
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"toward":101045,"above":-240,"x":-5272,"y":712,"ball":12,"pocket":4}}""", "It missed, so it's Bea's turn. She has the stripes, and aims at the 12."),
    moved(1, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":1,"toward":101045,"above":-240,"x":-5272,"y":712,"ball":12,"pocket":4,"fast":2300}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":271405,"above":-250,"x":550,"y":-70,"ball":2,"pocket":1}}""", "The 12 fell, but so did the cue ball: a scratch. So Ann may put it anywhere."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":271405,"above":-250,"x":550,"y":-70,"ball":2,"pocket":1,"fast":1600}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":89127,"above":-250,"x":-4800,"y":307,"ball":5,"pocket":4,"fast":1100}}""", "The 2 is in. The 5 goes in the side pocket across the table."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":218518,"above":-250,"x":5118,"y":1303,"ball":1,"pocket":0,"fast":1100}}""", "The 1 has been waiting by its corner since Ann missed it."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":33035,"above":250,"x":-4391,"y":-11004,"ball":3,"pocket":3,"fast":1600}}""", "The 3 is her last solid, and a long shot into the far corner."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":63317,"above":-250,"x":-4055,"y":6268,"ball":8,"pocket":3}}""", "All her solids are gone, so now she has to sink the 8, in the pocket she calls."),
    moved(0, """{"type":"hold","pile":{"name":"table"},"held":{"type":"poolCue","seat":0,"toward":63317,"above":-250,"x":-4055,"y":6268,"ball":8,"pocket":3,"fast":1600}}""", "The 8 is in, and Ann wins!"),
))
