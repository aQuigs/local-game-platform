package com.sqftware.gamenight.games.triominoes

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One round of Triominoes, with a bridge, two hexagons at once and Ann going out, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 15614, still = 13, "Every tile has three numbers. When it's laid, they add up to what it scores.", listOf(
    moved(0, """{"type":"flip","from":{"name":"pool"},"to":{"name":"hand","seat":0},"word":"Draw 9 tiles"}""", "Ann and Bea each draw nine tiles."),
    moved(1, """{"type":"flip","from":{"name":"pool"},"to":{"name":"hand","seat":1},"word":"Draw 9 tiles"}""", "Ann's 3-3-3 is the highest triple that anyone has, so she has to start with it."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[8],"to":{"name":"0,0"}}""", "It scores its three 3s, and 10 more for a triple that starts a round: 19 points."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"-1,0"}}""", "Tiles have to match at both corners of the side that touches. Bea's 0-3-3 scores 6."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"0,1"}}""", "Ann's 3-3-5 goes against another side of the 3-3-3, for 11."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[7],"to":{"name":"-1,1"}}""", "High numbers score the most, so Bea likes her 3-5-5: 13 points."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"-1,2"}}""", "Ann does the same with her 1-5-5, for 11."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"-1,-1"}}""", "Bea lays her 0-2-3 at the other end, against a 0 and a 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"-2,2"}}""", "Ann's 1-2-5 goes against a 1 and a 5, for 8."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"-3,2"}}""", "Bea's 2-5-5 goes on from there, for 12."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"-3,1"}}""", "With Ann's 0-5-5, the tiles bend back toward each other."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"-2,0"}}""", "Bea matches one side, and the corner across from it as well. That's a bridge: 40 more!"),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"-2,1"}}""", "Ann's 0-3-5 fills the gap. Six tiles around a point make a hexagon: two here, 60 more!"),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"0,-1"}}""", "Bea's 2-2-3 scores 7, which makes 86. But Ann has 127."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"-3,0"}}""", "Ann's 0-0-4 scores only 4, but her 0-4-5 will fit against it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"-4,0"}}""", "Rounds are played until someone has 400 points. Whoever has the most then wins."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"-3,-1"}}""", "Ann lays the 0-4-5, and has a single tile left."),
    moved(1, """{"type":"flip","from":{"name":"pool"},"to":{"name":"hand","seat":1},"word":"Draw for −5"}""", "None of Bea's tiles fit, so she has to draw one. That costs her 5 points."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"1,1"}}""", "The new one fits, and scores 12."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"1,0"}}""", "Ann's last tile ends the round. She gets 25 more for that, and the 10 on Bea's tiles."),
))
