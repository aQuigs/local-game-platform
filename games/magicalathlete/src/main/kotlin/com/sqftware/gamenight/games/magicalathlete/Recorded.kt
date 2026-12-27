package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A draft in Magical Athlete and the whole first race, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 283, still = 25, "Everyone picks a team of four odd racers, and enters one of them in each of four races.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"die","seat":0}}""", "The highest roll picks first."),
    moved(1, """{"type":"roll","pile":{"name":"die","seat":1}}""", ""),
    moved(2, """{"type":"roll","pile":{"name":"die","seat":2}}""", "Ann rolled a 4, so she picks first."),
    moved(0, """{"type":"play","from":{"name":"racer 3"},"positions":[0],"to":{"name":"held","seat":0},"word":"Draft"}""", "Each racer has a power. Hare goes 2 extra on every move, but naps if it leads alone."),
    moved(1, """{"type":"play","from":{"name":"racer 5"},"positions":[0],"to":{"name":"held","seat":1},"word":"Draft"}""", "Bea takes Romantic, who moves 2 whenever two racers meet."),
    moved(2, """{"type":"play","from":{"name":"racer 1"},"positions":[0],"to":{"name":"held","seat":2},"word":"Draft"}""", "Cy takes M.O.U.T.H., who eats a racer by stopping on its space."),
    moved(2, """{"type":"play","from":{"name":"racer 2"},"positions":[0],"to":{"name":"held","seat":2},"word":"Draft"}""", "Cy is last, so Cy picks twice in a row. Then it goes back around to Ann."),
    moved(1, """{"type":"play","from":{"name":"racer 4"},"positions":[0],"to":{"name":"held","seat":1},"word":"Draft"}""", ""),
    moved(0, """{"type":"play","from":{"name":"racer 6"},"positions":[0],"to":{"name":"held","seat":0},"word":"Draft"}""", ""),
    moved(1, """{"type":"play","from":{"name":"racer 6"},"positions":[0],"to":{"name":"held","seat":1},"word":"Draft"}""", "Six more come out. Bea takes Baba Yaga, who trips anyone on the same space."),
    moved(2, """{"type":"play","from":{"name":"racer 1"},"positions":[0],"to":{"name":"held","seat":2},"word":"Draft"}""", "Cy takes Banana, who trips anyone who passes it."),
    moved(0, """{"type":"play","from":{"name":"racer 2"},"positions":[0],"to":{"name":"held","seat":0},"word":"Draft"}""", ""),
    moved(0, """{"type":"play","from":{"name":"racer 4"},"positions":[0],"to":{"name":"held","seat":0},"word":"Draft"}""", ""),
    moved(2, """{"type":"play","from":{"name":"racer 3"},"positions":[0],"to":{"name":"held","seat":2},"word":"Draft"}""", ""),
    moved(1, """{"type":"play","from":{"name":"racer 5"},"positions":[0],"to":{"name":"held","seat":1},"word":"Draft"}""", "Everyone has four racers now. The most points after four races wins."),
    moved(0, """{"type":"roll","pile":{"name":"die","seat":0}}""", "They roll for who starts the first race."),
    moved(1, """{"type":"roll","pile":{"name":"die","seat":1}}""", ""),
    moved(2, """{"type":"roll","pile":{"name":"die","seat":2}}""", "Cy rolled a 6, so that's Cy."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0},"word":"Race"}""", "Everyone picks a racer in secret. Ann picks Hare."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"played","seat":1},"word":"Race"}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2},"word":"Race"}""", "Whoever gets around the track first wins 3 points, and the second wins 1."),
    moved(2, """{"type":"roll","pile":{"name":"die"}}""", "On a turn, a racer goes as far as its roll. M.O.U.T.H. goes 4."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Ann rolls a 6, and Hare's power makes it 8."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Baba Yaga stops right where M.O.U.T.H. is, so she trips it."),
    moved(2, """{"type":"say","word":"Stand up"}""", "M.O.U.T.H. needs its turn to get up. Hare leads alone, so it naps through its own."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "That lets Baba Yaga get ahead of Hare."),
    moved(2, """{"type":"roll","pile":{"name":"die"}}""", "M.O.U.T.H. stops on Hare's space, and eats Hare. Ann is out of this race."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Baba Yaga rolls a 1, and doesn't get far."),
    moved(2, """{"type":"roll","pile":{"name":"die"}}""", "M.O.U.T.H. gets Baba Yaga too. It's the only one left, so Cy wins the race."),
))
