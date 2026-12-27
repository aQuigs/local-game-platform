package com.sqftware.gamenight.games.kemps

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One hand of Kemps, from the talk of a signal to the call, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 11618, still = 18, "Ann and Cy play as a team against Bea and Dee. The first team to spell KEMPS loses.", listOf(
    moved(0, """{"type":"say","word":"Ready"}""", "First, partners agree on a secret signal that nobody else should notice."),
    moved(1, """{"type":"say","word":"Ready"}""", ""),
    moved(2, """{"type":"say","word":"Ready"}""", ""),
    moved(3, """{"type":"say","word":"Ready"}""", "Everyone gets four cards, and wants four of a kind. Ann starts with two 4s."),
    moved(0, """{"type":"flip","from":{"name":"middle1"},"to":{"name":"hand","seat":0}}""", "There are no turns, so anyone may take a card from the middle. Ann takes a third 4."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"middle1"}}""", "She has to put a card back in its place, and gives up her 3."),
    moved(1, """{"type":"flip","from":{"name":"middle1"},"to":{"name":"hand","seat":1}}""", "Bea wants that 3, and takes it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"middle1"}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"middle1"},"to":{"name":"hand","seat":2}}""", "Cy takes the 7 that Bea put back."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"middle1"}}""", ""),
    moved(3, """{"type":"flip","from":{"name":"middle1"},"to":{"name":"hand","seat":3}}""", "And Dee takes Cy's 10."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[0],"to":{"name":"middle1"}}""", ""),
    moved(0, """{"type":"say","word":"Pass"}""", "Ann wants none of these, so she passes. So do the others."),
    moved(1, """{"type":"say","word":"Pass"}""", ""),
    moved(2, """{"type":"say","word":"Pass"}""", ""),
    moved(3, """{"type":"say","word":"Pass"}""", "Once everyone has passed, four new cards come. One of them is the last 4!"),
    moved(0, """{"type":"flip","from":{"name":"middle1"},"to":{"name":"hand","seat":0}}""", "Ann gets to it first."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"middle1"}}""", "She has four of a kind now, but may not say so. Only the secret signal may tell Cy."),
    moved(3, """{"type":"flip","from":{"name":"middle1"},"to":{"name":"hand","seat":3}}""", "If Bea or Dee spots the signal, they can call Stop Kemps!, and Ann's team gets a letter."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[2],"to":{"name":"middle1"}}""", ""),
    moved(2, """{"type":"say","word":"Kemps!"}""", "Cy calls Kemps! Ann does have four of a kind, so the other team gets a letter."),
))
