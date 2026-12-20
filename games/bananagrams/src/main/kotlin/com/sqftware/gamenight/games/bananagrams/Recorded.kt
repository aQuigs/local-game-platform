package com.sqftware.gamenight.games.bananagrams

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A first crossword of Bananagrams up to its Peel!, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 33, still = 22, "Use up all your tiles in a crossword of your own before anyone else does.", listOf(
    moved(0, """{"type":"say","word":"Split!"}""", "Anyone calls Split! and everyone turns their tiles up."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"3,-5","seat":0},"most":1}""", "Everyone plays at once. Ann starts with SLEEPING."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[12],"to":{"name":"4,-5","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"5,-5","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[12],"to":{"name":"6,-5","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[16],"to":{"name":"7,-5","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"8,-5","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"9,-5","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[8],"to":{"name":"10,-5","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[11],"to":{"name":"10,-2","seat":0},"most":1}""", "LARGE goes down through its G. All your words have to join up."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"10,-3","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"10,-4","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9],"to":{"name":"10,-6","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"5,-1","seat":0},"most":1}""", "SHAKEN crosses SLEEPING too."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"5,-2","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"5,-3","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"5,-4","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"5,-6","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"3,-6","seat":0},"most":1}""", "SAY goes down from its S."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"3,-7","seat":0},"most":1}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"6,-1","seat":0},"most":1}""", "SIX crosses SHAKEN, and that's all of Ann's tiles."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"7,-1","seat":0},"most":1}""", ""),
    moved(0, """{"type":"say","word":"Peel!"}""", "Ann calls Peel! and everyone draws another tile. When there are too few, that wins."),
))
