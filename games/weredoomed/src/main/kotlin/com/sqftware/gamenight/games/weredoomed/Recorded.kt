package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** The first two rounds, with every action taken and a nuke landing on whoever went first, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 7743, still = 14, "The world ends in 15 minutes. Its leaders build a rocket, but not all will get on it.", listOf(
    moved(3, """{"type":"say","word":"Turn the hourglass","at":[{"name":"hourglass"}]}""", "Dee turns the hourglass first, and so goes first."),
    moved(3, """{"type":"pointat","pile":{"name":"Produce"},"position":0}""", "Everyone takes one action a round. Nobody has anything yet, so Dee produces 2 Resources."),
    moved(0, """{"type":"pointat","pile":{"name":"Produce"},"position":0}""", ""),
    moved(1, """{"type":"pointat","pile":{"name":"Produce"},"position":0}""", ""),
    moved(2, """{"type":"pointat","pile":{"name":"Produce"},"position":0}""", "The others do the same."),
    moved(2, """{"type":"say","word":"Contribute 1","bid":{"count":1}}""", "Now anyone may give Resources to the rocket. It takes 40 of them to make its first seat."),
    moved(1, """{"type":"say","word":"Contribute 1","bid":{"count":1}}""", ""),
    moved(3, """{"type":"say","word":"Contribute 2","bid":{"count":2}}""", "Whoever gives the most gains 1 Influence. Dee gives 2, and Ann nothing."),
    waited(4, ""),
    waited(1, "Nobody gives any more, so Dee gains the Influence and may draw an event."),
    moved(3, """{"type":"say","word":"Draw an event","at":[{"name":"deck"}]}""", "An event can do anything to anyone. Dee has to read it aloud."),
    moved(3, """{"type":"say","word":"Done reading"}""", "Ann's country is an Autocracy, so this event gives her all 4 Resources off the rocket."),
    moved(3, """{"type":"play","from":{"name":"Invade"},"positions":[0],"to":{"name":"civilization","seat":0}}""", "In a new round, Dee invades Ann. The event also lets only 1 Resource be stolen, not 2."),
    moved(0, """{"type":"play","from":{"name":"Nuke"},"positions":[0],"to":{"name":"civilization","seat":3}}""", "Ann still has 5, which is enough for her Autocracy to nuke someone. She picks Dee."),
    waited(4, ""),
    waited(1, "Dee is out of the game, and loses everything."),
    moved(1, """{"type":"pointat","pile":{"name":"Indoctrinate"},"position":0}""", "Bea wants Influence. Her Theocracy gains 2 when it indoctrinates, where others gain 1."),
    moved(2, """{"type":"play","from":{"name":"Propagandize"},"positions":[0],"to":{"name":"civilization","seat":1}}""", "Cy propagandizes against Bea, which steals 1 Influence from her."),
    moved(1, """{"type":"say","word":"Contribute 1","bid":{"count":1}}""", "Bea gives the rocket her last Resource. Cy keeps one back."),
    waited(4, ""),
    waited(1, "That's enough to give the most. Bea gains 1 Influence and the next event."),
    moved(1, """{"type":"say","word":"Draw an event","at":[{"name":"deck"}]}""", "Some events are played out loud in the room. Now all three have to sing."),
    moved(1, """{"type":"say","word":"Done reading"}""", ""),
    moved(1, """{"type":"point","seat":0}""", "Then they vote for the best song by pointing at someone else. Bea points at Ann."),
    moved(0, """{"type":"point","seat":2}""", ""),
    moved(2, """{"type":"point","seat":0}""", "So does Cy."),
    waited(1, ""),
    waited(1, "Ann gains 5 Influence. Once time is up, whoever has the most gets a seat and wins."),
))
