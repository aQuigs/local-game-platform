package com.sqftware.gamenight.games.coup

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Coup up to its end, with bluffs that work and bluffs that are caught, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 764, still = 17, "Everyone has two secret cards. Ann's are a Contessa and an Assassin.", listOf(
    moved(0, """{"type":"say","word":"Duke +3"}""", "The Duke takes 3 coins. Ann doesn't have one, but she claims that she does."),
    moved(1, """{"type":"say","word":"Believe"}""", "Anyone may challenge a claim, but if it's true, they lose a card. Bea believes her."),
    moved(2, """{"type":"say","word":"Believe"}""", "So does Cy, and Ann takes the coins. Her bluff worked."),
    moved(1, """{"type":"say","word":"Foreign aid +2"}""", "Bea asks for foreign aid. That's 2 coins, and she needs no card for it."),
    moved(0, """{"type":"say","word":"Block as Duke"}""", "But a Duke can block it, so Ann claims to have one again."),
    moved(1, """{"type":"say","word":"Believe"}""", ""),
    moved(2, """{"type":"say","word":"Believe"}""", "Nobody challenges her this time either, so Bea gets nothing."),
    moved(2, """{"type":"say","word":"Captain +2"}""", "Cy claims the Captain, who steals 2 coins from another player."),
    moved(2, """{"type":"point","seat":0}""", "Cy wants to take them from Ann."),
    moved(1, """{"type":"say","word":"Challenge"}""", "Bea thinks that it's a bluff, so she challenges Cy."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"lost","seat":2},"word":"Turn up"}""", "She's right. Cy loses a card for good, the Contessa, and steals nothing."),
    moved(0, """{"type":"say","word":"Assassin −3"}""", "Ann really has the Assassin. She pays 3 coins for someone else to lose a card."),
    moved(0, """{"type":"point","seat":1}""", "She picks Bea, who still has both of hers."),
    moved(1, """{"type":"say","word":"Believe"}""", ""),
    moved(2, """{"type":"say","word":"Believe"}""", "Nobody challenges it."),
    moved(1, """{"type":"say","word":"Block as Contessa"}""", "But Bea claims the Contessa, who blocks an Assassin."),
    moved(0, """{"type":"say","word":"Challenge"}""", "There are only three Contessas. Cy lost one and Ann has one, so she challenges Bea."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"lost","seat":1},"word":"Turn up"}""", "It was a bluff. She loses a card for that and one to the Assassin, so she's out."),
    moved(2, """{"type":"say","word":"Duke +3"}""", "Cy claims the Duke, and takes 3 coins."),
    moved(0, """{"type":"say","word":"Believe"}""", ""),
    moved(0, """{"type":"say","word":"Duke +3"}""", "Ann claims it as well, still without having one."),
    moved(2, """{"type":"say","word":"Believe"}""", ""),
    moved(2, """{"type":"say","word":"Duke +3"}""", "Cy does it again, and has 8 coins. A coup costs 7, and makes someone lose a card."),
    moved(0, """{"type":"say","word":"Believe"}""", ""),
    moved(0, """{"type":"say","word":"Assassin −3"}""", "Before Cy can do that, Ann claims the Assassin again, and pays 3 coins."),
    moved(2, """{"type":"say","word":"Challenge"}""", "Cy has one card left, and hopes that this time she's bluffing."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"lost","seat":0},"word":"Turn up"}""", "She isn't, so Cy loses that last card. Only Ann has any left, and she wins!"),
))
