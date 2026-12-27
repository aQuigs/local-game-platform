package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Two questions of Shadow Theater and the acts after them, one failed and one passed, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 295, still = 8, "Everyone is a puppet on two strings, locked in a haunted theater for the night.", listOf(
    moved(0, """{"type":"pointat","pile":{"name":"answer2"},"position":0}""", "Everyone gets the same question at once. Ann picks Uranus, which is right."),
    moved(1, """{"type":"pointat","pile":{"name":"answer2"},"position":0}""", ""),
    moved(2, """{"type":"pointat","pile":{"name":"answer3"},"position":0}""", "Whoever is wrong is on stage for the act that follows. That's Cy."),
    moved(0, """{"type":"pointat","pile":{"name":"rope0"},"position":0}""", "Everyone plays it: which rope holds the sandbag? Ann follows it down to rope 1."),
    moved(1, """{"type":"pointat","pile":{"name":"rope0"},"position":0}""", "But only those on stage are in danger."),
    moved(2, """{"type":"pointat","pile":{"name":"rope2"},"position":0}""", "Cy grabs the wrong rope, and loses a string. With none left, Cy would be a ghost."),
    moved(1, """{"type":"pointat","pile":{"name":"answer1"},"position":0}""", "Is Frankenstein the monster, or the one who made it?"),
    moved(0, """{"type":"pointat","pile":{"name":"answer3"},"position":0}""", "Ann says the monster."),
    moved(2, """{"type":"pointat","pile":{"name":"answer1"},"position":0}""", "But it's the maker, so now she's on stage. She has to remember these nine things."),
    moved(1, """{"type":"pointat","pile":{"name":"prop7"},"position":0}""", "The lights went out, and now one of the nine is something else."),
    moved(0, """{"type":"pointat","pile":{"name":"prop7"},"position":0}""", "It was a rose, and now it's a top hat. Ann sees it, and taps it."),
    moved(2, """{"type":"pointat","pile":{"name":"prop4"},"position":0}""", "Ann's strings hold. After six questions, all race for the door, and the first out wins."),
))
