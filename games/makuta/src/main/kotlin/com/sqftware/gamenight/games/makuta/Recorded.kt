package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The island of Mata Nui laid as far as Makuta's lair and its lock, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1055, still = 25, "Two heroes cross an island to defeat Makuta in his temple. The first to do it wins.", listOf(
    moved(0, """{"type":"say","word":"Tahu"}""", "Ann picks Tahu."),
    moved(1, """{"type":"say","word":"Gali"}""", "Bea picks Gali."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Ann rolls a 5. She moves that far, or stops early where there's something to do."),
    moved(0, """{"type":"play","from":{"name":"landing"},"positions":[0],"to":{"name":"0,0 2,-1"}}""", "She goes to a portal, at the edge of the board. The island goes on from there."),
    moved(0, """{"type":"say","word":"Lay it"}""", "The next board brings masks, keys and wild creatures, all of them face down."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Bea rolls a 6, which takes her onto the new board."),
    moved(1, """{"type":"play","from":{"name":"landing"},"positions":[0],"to":{"name":"1,-1 -2,0"}}""", "She stops on a key."),
    moved(1, """{"type":"take","from":{"name":"1,-1 -2,0"},"to":{"name":"tokens","seat":1}}""", "She takes it with her. It takes three keys to get to Makuta."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"0,0 2,-1"},"positions":[0],"to":{"name":"1,-1 -1,0"}}""", "Ann finds Kanohi Hau, a mask that adds 5 to her roll in a fight."),
    moved(0, """{"type":"take","from":{"name":"1,-1 -1,0"},"to":{"name":"tokens","seat":0}}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "A 1 is just enough for Bea to get to a portal."),
    moved(1, """{"type":"play","from":{"name":"1,-1 -2,0"},"positions":[0],"to":{"name":"1,-1 -2,-1"}}""", "So she lays another board."),
    moved(1, """{"type":"say","word":"Lay it"}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Ann rolls a 2, and there's a wild creature within reach."),
    moved(0, """{"type":"play","from":{"name":"1,-1 -1,0"},"positions":[0],"to":{"name":"1,-1 -1,-1"}}""", "It's a Nui-Rama with a strength of 7. She has to beat that to get past."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "She rolls a 3, and her mask makes it 8. She wins, so she goes again."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Had she lost, she'd have left one of her tokens there, and stepped back."),
    moved(0, """{"type":"play","from":{"name":"1,-1 -1,-1"},"positions":[0],"to":{"name":"1,-1 0,-1"}}""", "She finds a key too."),
    moved(0, """{"type":"take","from":{"name":"1,-1 0,-1"},"to":{"name":"tokens","seat":0}}""", "This one has five spokes, which will matter later."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", ""),
    moved(1, """{"type":"play","from":{"name":"1,-1 -2,-1"},"positions":[0],"to":{"name":"0,-1 2,0"}}""", "Bea stops on a mask. Only she gets to see which one it is."),
    moved(1, """{"type":"take","from":{"name":"0,-1 2,0"},"to":{"name":"tokens","seat":1}}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Ann rolls a 6, and gets to another portal."),
    moved(0, """{"type":"play","from":{"name":"1,-1 0,-1"},"positions":[0],"to":{"name":"0,-1 2,-1"}}""", "This board is Makuta's lair, with his temple in the middle."),
    moved(0, """{"type":"say","word":"Lay it"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Bea is close, but rolls a 1."),
    moved(1, """{"type":"play","from":{"name":"0,-1 2,0"},"positions":[0],"to":{"name":"0,-1 2,1"}}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "A 5 takes Ann to a gate of the lair."),
    moved(0, """{"type":"play","from":{"name":"0,-1 2,-1"},"positions":[0],"to":{"name":"1,-2 -2,1"}}""", "Every gate has a lock. Three keys that match it let her in, to fight Makuta."),
    moved(0, """{"type":"flip","from":{"name":"1,-2 -2,1"},"to":{"name":"1,-2 -2,1"},"word":"Turn it over"}""", "She turns it over. It wants one, two and three spokes, so her key is no use here."),
))
