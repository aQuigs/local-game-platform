package com.sqftware.gamenight.games.mancala

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Mancala, with a capture by each and an end, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 3, still = 9, "Get the most stones into your store. Ann has the pits on the left, and the store below.", listOf(
    moved(0, """{"type":"take","from":{"name":"Pit 3","seat":0},"to":{"name":"hand","seat":0}}""", "Ann scoops up a pit, and drops one in each pit after it. The last lands in her store."),
    moved(0, """{"type":"take","from":{"name":"Pit 6","seat":0},"to":{"name":"hand","seat":0}}""", "That gives her another turn. Past her store, the stones go on up Bea's side."),
    moved(1, """{"type":"take","from":{"name":"Pit 2","seat":1},"to":{"name":"hand","seat":1}}""", "Bea's stones go up the right, to her store at the top. Her last one ends there too."),
    moved(1, """{"type":"take","from":{"name":"Pit 1","seat":1},"to":{"name":"hand","seat":1}}""", "So Bea goes again."),
    moved(0, """{"type":"take","from":{"name":"Pit 2","seat":0},"to":{"name":"hand","seat":0}}""", "Ann spreads four stones along her side."),
    moved(1, """{"type":"take","from":{"name":"Pit 2","seat":1},"to":{"name":"hand","seat":1}}""", "Bea plays a single stone, to the next pit up."),
    moved(0, """{"type":"take","from":{"name":"Pit 6","seat":0},"to":{"name":"hand","seat":0}}""", "So does Ann. Hers lands in her store, so she goes again."),
    moved(0, """{"type":"take","from":{"name":"Pit 4","seat":0},"to":{"name":"hand","seat":0}}""", "Ann empties a pit. If a stone of hers ends there, she captures the nine across from it."),
    moved(1, """{"type":"take","from":{"name":"Pit 2","seat":1},"to":{"name":"hand","seat":1}}""", "Bea can't save those. But she empties a pit too, across from seven of Ann's."),
    moved(0, """{"type":"take","from":{"name":"Pit 3","seat":0},"to":{"name":"hand","seat":0}}""", "Ann's single stone ends in her empty pit. It captures all ten across from it!"),
    moved(0, """{"type":"take","from":{"name":"Pit 4","seat":0},"to":{"name":"Store","seat":0}}""", "They go into her store, and so does the stone that captured them. She has fifteen."),
    moved(1, """{"type":"take","from":{"name":"Pit 1","seat":1},"to":{"name":"hand","seat":1}}""", "Now Bea's single stone ends in her empty pit, and captures Ann's seven."),
    moved(1, """{"type":"take","from":{"name":"Pit 2","seat":1},"to":{"name":"Store","seat":1}}""", "With that stone, it's eight more for Bea. She has nine."),
    moved(0, """{"type":"take","from":{"name":"Pit 1","seat":0},"to":{"name":"hand","seat":0}}""", "The game ends once one side is empty. What's left on the other side goes to its owner."),
    moved(1, """{"type":"take","from":{"name":"Pit 4","seat":1},"to":{"name":"hand","seat":1}}""", "Bea has only full pits left. Four of these seven stones end up on Ann's side."),
    moved(0, """{"type":"take","from":{"name":"Pit 1","seat":0},"to":{"name":"hand","seat":0}}""", "Ann plays one stone at a time, to keep what she has on her side."),
    moved(1, """{"type":"take","from":{"name":"Pit 5","seat":1},"to":{"name":"hand","seat":1}}""", "Bea gives her five more."),
    moved(0, """{"type":"take","from":{"name":"Pit 6","seat":0},"to":{"name":"hand","seat":0}}""", "A single stone into her store gives Ann another turn."),
    moved(0, """{"type":"take","from":{"name":"Pit 1","seat":0},"to":{"name":"hand","seat":0}}""", "She plays another single one."),
    moved(1, """{"type":"take","from":{"name":"Pit 6","seat":1},"to":{"name":"hand","seat":1}}""", "Bea's last eight stones go all the way around, and end in an empty pit of hers."),
    moved(1, """{"type":"take","from":{"name":"Pit 1","seat":1},"to":{"name":"Store","seat":1}}""", "She captures one with it. But now her side is empty, so the game is over."),
    moved(0, """{"type":"take","from":{"name":"Pit 2","seat":0},"to":{"name":"Store","seat":0}}""", "Ann keeps the 18 stones on her side, and wins, 34 to 14."),
))
