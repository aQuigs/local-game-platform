package com.sqftware.gamenight.games.scrabble

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first four words of a game of Scrabble, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 21, "Everyone has seven tiles, and makes words of them on the board.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"h8"},"most":1}""", "Ann lays TOUCH, a tile at a time. The first word has to go over the star."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"i8"},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"j8"},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"k8"},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"l8"},"most":1}""", ""),
    moved(0, """{"type":"say","word":"Play for 28"}""", "It scores 28: the star doubles the word."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"m8"},"most":1}""", "Bea adds two letters to it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"n8"},"most":1}""", ""),
    moved(1, """{"type":"say","word":"Play for 12"}""", "TOUCHES scores 12: every letter of the word counts again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"k7"},"most":1}""", "Ann uses the C on the board to start a word down."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"k6"},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"k5"},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"k4"},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"k3"},"most":1}""", ""),
    moved(0, """{"type":"say","word":"Play for 16"}""", "CLIENT scores 16. After each turn, you're back up to seven tiles."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"j6"},"most":1}""", "Bea goes across, through the I of CLIENT."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"l6"},"most":1}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"m6"},"most":1}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"n6"},"most":1}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"o6"},"most":1}""", ""),
    moved(1, """{"type":"say","word":"Play for 29"}""", "WIZARD scores 29, since the Z alone is worth 10."),
))
