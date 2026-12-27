package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turn of each side, up to the Runner stealing an agenda from behind a piece of ice, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 89, still = 12, "Ann is the Corp, a company with secret plans. Bea is the Runner, a hacker who steals them.", listOf(
    moved(0, """{"type":"pointat","pile":{"name":"laid out 3"},"position":0}""", "Each picks who to be, and gets the deck that goes with it. Ann is Weyland."),
    moved(1, """{"type":"pointat","pile":{"name":"laid out 2"},"position":0}""", "Bea is Kate, a digital tinker."),
    moved(0, """{"type":"say","word":"Keep"}""", "Both are happy with their first five cards, so they keep them."),
    moved(1, """{"type":"say","word":"Keep"}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"Archives"},"word":"Play 5¢"}""", "Ann has 3 clicks a turn. The first goes to Hedge Fund, which turns her 5¢ into 10¢."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"root Server 1"}}""", "Next is an agenda, one of her secret plans. It lies face down, so Bea can't read it."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"before Server 1"}}""", "That takes Ann two more turns to score, so she puts ice, a defense, in front of it."),
    moved(0, """{"type":"say","word":"End turn"}""", "Bea has 4 clicks a turn."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"heap"},"word":"Play 5¢"}""", "She needs money first. Sure Gamble turns her 5¢ into 9¢."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1},"word":"Install 3¢"}""", "She installs Gordian Blade, a program that breaks one kind of ice, the code gates."),
    moved(1, """{"type":"pointat","pile":{"name":"root Server 1"},"position":0,"word":"Run on Server 1"}""", "Why did Ann guard that card? Bea makes a run on it to find out."),
    moved(0, """{"type":"say","word":"Rez 3¢"}""", "Ann pays 3¢ to turn up her ice. It's Enigma, which would end the run."),
    moved(1, """{"type":"pointat","pile":{"name":"played","seat":1},"position":1,"word":"Break all 2¢"}""", "But Enigma is a code gate. Bea pays 2¢, and her Gordian Blade breaks it."),
    moved(1, """{"type":"say","word":"Approach Server 1"}""", "With no more ice in her way, Bea gets to look at the card."),
    moved(1, """{"type":"say","word":"Steal it"}""", "It's an agenda worth 2 points, and she steals it. The first with 7 points wins the game."),
))
