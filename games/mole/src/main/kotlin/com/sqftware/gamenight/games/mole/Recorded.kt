package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** The Mole up to the first quiz and whom it sends home, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 270, still = 10, "One of the four is secretly the Mole. It isn't Ann, so she has to find out who it is.", listOf(
    moved(0, """{"type":"flip","from":{"name":"answer0-0"},"to":{"name":"answer0-0"}}""", "First, everyone answers five questions about themselves. Ann says yes to pineapple."),
    moved(1, """{"type":"flip","from":{"name":"answer0-1"},"to":{"name":"answer0-1"}}""", "The quizzes will ask what the Mole answered, so players ask each other about it."),
    moved(2, """{"type":"flip","from":{"name":"answer0-1"},"to":{"name":"answer0-1"}}""", "Cy says no to pineapple. That may be a lie, since players can say what they like."),
    moved(3, """{"type":"flip","from":{"name":"answer0-0"},"to":{"name":"answer0-0"}}""", ""),
    waited(1, "The first challenge is worth \$20,000. All of it goes in the pot if they do it well."),
    moved(0, """{"type":"say","word":"Ready"}""", "Everyone has two secret numbers. Without a word, they have to go down from low to high."),
    moved(1, """{"type":"say","word":"Ready"}""", ""),
    moved(3, """{"type":"say","word":"Ready"}""", "Each number that a higher one passes gives \$5,000 to the Mole."),
    moved(3, """{"type":"say","word":"Now"}""", "Dee has the lowest, 8. Ann has 41 and 97, so she waits."),
    moved(2, """{"type":"say","word":"Now"}""", "Cy goes to 55, much too soon. Bea's 24 and Ann's 41 were lower, so both are lost."),
    moved(3, """{"type":"say","word":"Now"}""", "That's suspicious, but anyone can make a mistake."),
    moved(1, """{"type":"say","word":"Now"}""", ""),
    moved(2, """{"type":"say","word":"Now"}""", "Two numbers were passed, so \$10,000 goes to the Mole and \$10,000 in the pot."),
    moved(1, """{"type":"say","word":"Move on"}""", "They talk about who went wrong. Ann suspects Cy."),
    moved(3, """{"type":"say","word":"Move on"}""", ""),
    moved(0, """{"type":"say","word":"Move on"}""", "Next is an offer. Whoever takes it first can't be sent home by the quiz that follows."),
    moved(0, """{"type":"say","word":"Ready"}""", ""),
    moved(1, """{"type":"say","word":"Ready"}""", "It's worth \$20,000 too, but what the offer costs goes to the Mole."),
    moved(3, """{"type":"say","word":"Ready"}""", ""),
    waited(1, "Nobody has taken it yet, so the price falls to \$15,000."),
    moved(3, """{"type":"say","word":"Take it"}""", "Dee takes it, so only \$5,000 more goes in the pot."),
    moved(1, """{"type":"say","word":"Move on"}""", "Dee may be the Mole, or just scared of the quiz."),
    moved(2, """{"type":"say","word":"Move on"}""", "The last one left with the Mole wins the pot, if it's more than what the Mole has."),
    moved(0, """{"type":"say","word":"Move on"}""", "Now comes the quiz: five questions about the Mole. Whoever knows the least goes home."),
    moved(0, """{"type":"flip","from":{"name":"answer0-0"},"to":{"name":"answer0-0"}}""", "Ann answers for Cy, whose first number was 55. Yes, that's over 50."),
    moved(0, """{"type":"flip","from":{"name":"answer1-1"},"to":{"name":"answer1-1"}}""", "It isn't even, so no."),
    moved(0, """{"type":"flip","from":{"name":"answer2-1"},"to":{"name":"answer2-1"}}""", "Cy said no to pineapple."),
    moved(0, """{"type":"flip","from":{"name":"answer3-1"},"to":{"name":"answer3-1"}}""", "It was Dee who took the offer, and not Cy."),
    moved(0, """{"type":"flip","from":{"name":"answer4-2"},"to":{"name":"answer4-2"}}""", "Last of all, who is the Mole? Ann says Cy."),
    waited(1, "Green is safe, and red goes home. That's Bea, who knew the least about the Mole."),
))
