package com.sqftware.gamenight.games.avalon

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first two quests of Avalon as Merlin sees them, one that succeeds and one that evil makes fail, for a newcomer to watch. */
internal val recorded = Recording(seats = 5, seed = 240, still = 22, "Two of the five are evil. Ann is Merlin, who's good and sees who they are: Cy and Eve.", listOf(
    moved(0, """{"type":"point","seat":0}""", "Ann leads first. The first quest takes a team of two, and she picks herself."),
    moved(0, """{"type":"point","seat":1}""", "She also picks Bea, who isn't evil."),
    moved(0, """{"type":"say","word":"Call the vote"}""", "Now everyone votes in secret. More than half have to approve of the team."),
    moved(0, """{"type":"say","word":"Approve"}""", "Good wins if three of the five quests succeed. Evil wins if three fail."),
    moved(1, """{"type":"say","word":"Approve"}""", ""),
    moved(2, """{"type":"say","word":"Approve"}""", ""),
    moved(3, """{"type":"say","word":"Approve"}""", ""),
    moved(4, """{"type":"say","word":"Reject"}""", "Only Eve rejects it, so the team goes."),
    moved(0, """{"type":"play","from":{"name":"cards","seat":0},"positions":[0],"to":{"name":"played"},"word":"Play"}""", "Everyone on the team plays a card in secret. Good always has to play Success."),
    moved(1, """{"type":"play","from":{"name":"cards","seat":1},"positions":[0],"to":{"name":"played"},"word":"Play"}""", "Both cards say Success, so the first quest succeeds."),
    moved(1, """{"type":"point","seat":1}""", "Bea leads next, for a team of three. She picks herself."),
    moved(1, """{"type":"point","seat":0}""", "She picks Ann too, since that went well."),
    moved(1, """{"type":"point","seat":2}""", "Her third is Cy. Bea doesn't know that Cy is evil."),
    moved(1, """{"type":"say","word":"Call the vote"}""", "Ann knows, but she keeps quiet, or evil would find out that she's Merlin."),
    moved(0, """{"type":"say","word":"Reject"}""", "So all she does is reject the team."),
    moved(1, """{"type":"say","word":"Approve"}""", ""),
    moved(2, """{"type":"say","word":"Approve"}""", ""),
    moved(3, """{"type":"say","word":"Reject"}""", ""),
    moved(4, """{"type":"say","word":"Approve"}""", "It goes all the same, 3 to 2."),
    moved(1, """{"type":"play","from":{"name":"cards","seat":1},"positions":[0],"to":{"name":"played"},"word":"Play"}""", "Ann and Bea have to play Success again, but Cy has a choice."),
    moved(0, """{"type":"play","from":{"name":"cards","seat":0},"positions":[0],"to":{"name":"played"},"word":"Play"}""", ""),
    moved(2, """{"type":"play","from":{"name":"cards","seat":2},"positions":[0],"to":{"name":"played"},"word":"Play"}""", "One Fail is enough, and the second quest fails."),
    moved(2, """{"type":"point","seat":2}""", "Ann knows that it was Cy's, but the others can't tell. Cy leads next, and picks two."),
    moved(2, """{"type":"point","seat":1}""", "If good wins, the Assassin may still name Merlin. If that's right, evil wins after all."),
))
