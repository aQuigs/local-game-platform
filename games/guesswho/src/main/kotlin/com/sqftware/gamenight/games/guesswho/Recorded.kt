package com.sqftware.gamenight.games.guesswho

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Guess Who, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 744, still = 17, "You and the other player each have a card. Find out who's on theirs.", listOf(
    moved(0, """{"type":"flip","from":{"name":"mystery","seat":0},"to":{"name":"mystery","seat":0},"word":"See who you are"}""", "Ann turns over a card: Robert. Bea has to find that out."),
    moved(1, """{"type":"flip","from":{"name":"mystery","seat":1},"to":{"name":"mystery","seat":1},"word":"See who you are"}""", "Bea has a card too, and Ann can't see it."),
    moved(0, """{"type":"flip","from":{"name":"BERNARD","seat":0},"to":{"name":"BERNARD","seat":0}}""", "Ann asks out loud, \u201cDo you wear a hat?\u201d Bea says no, so down go all the hats."),
    moved(0, """{"type":"flip","from":{"name":"CLAIRE","seat":0},"to":{"name":"CLAIRE","seat":0}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"ERIC","seat":0},"to":{"name":"ERIC","seat":0}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"GEORGE","seat":0},"to":{"name":"GEORGE","seat":0}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"MARIA","seat":0},"to":{"name":"MARIA","seat":0}}""", ""),
    moved(0, """{"type":"say","word":"End turn"}""", "Bea asks, \u201cDo you have a beard?\u201d No again. Ann sees how many go down, but not who."),
    moved(1, """{"type":"flip","from":{"name":"BILL","seat":1},"to":{"name":"BILL","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"DAVID","seat":1},"to":{"name":"DAVID","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"PHILIP","seat":1},"to":{"name":"PHILIP","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"RICHARD","seat":1},"to":{"name":"RICHARD","seat":1}}""", ""),
    moved(1, """{"type":"say","word":"End turn"}""", "Ann asks, \u201cDo you wear glasses?\u201d Bea says no."),
    moved(0, """{"type":"flip","from":{"name":"JOE","seat":0},"to":{"name":"JOE","seat":0}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"PAUL","seat":0},"to":{"name":"PAUL","seat":0}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"SAM","seat":0},"to":{"name":"SAM","seat":0}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"TOM","seat":0},"to":{"name":"TOM","seat":0}}""", ""),
    moved(0, """{"type":"say","word":"End turn"}""", "Bea asks, \u201cAre you a woman?\u201d Ann says no."),
    moved(1, """{"type":"flip","from":{"name":"ANITA","seat":1},"to":{"name":"ANITA","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"ANNE","seat":1},"to":{"name":"ANNE","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"CLAIRE","seat":1},"to":{"name":"CLAIRE","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"MARIA","seat":1},"to":{"name":"MARIA","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"SUSAN","seat":1},"to":{"name":"SUSAN","seat":1}}""", ""),
    moved(1, """{"type":"say","word":"End turn"}""", "You can guess instead of asking, but if you guess wrong, you lose."),
    moved(0, """{"type":"say","word":"Guess"}""", "Ann has a hunch, and takes the risk."),
    moved(0, """{"type":"play","from":{"name":"PETER","seat":0},"positions":[0],"to":{"name":"mystery","seat":1},"word":"Guess Peter"}""", "It's Peter, and Ann wins! Most players would have asked more first."),
))
