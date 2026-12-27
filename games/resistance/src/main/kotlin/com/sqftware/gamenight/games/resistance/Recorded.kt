package com.sqftware.gamenight.games.resistance

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first two missions of The Resistance as a spy sees them, both of which fail, for a newcomer to watch. */
internal val recorded = Recording(seats = 5, seed = 13, still = 22, "Two of the five are spies, and they know each other: Ann and Eve. The rest are loyal.", listOf(
    moved(4, """{"type":"point","seat":4}""", "Eve leads first. The first mission takes a team of two, and she picks herself."),
    moved(4, """{"type":"point","seat":1}""", "She also picks Bea, who's loyal and doesn't know that Eve is a spy."),
    moved(4, """{"type":"say","word":"Call the vote"}""", "Now everyone votes in secret. More than half have to approve of the team."),
    moved(0, """{"type":"say","word":"Approve"}""", "Ann approves. The spies win if three of the five missions fail."),
    moved(1, """{"type":"say","word":"Approve"}""", ""),
    moved(2, """{"type":"say","word":"Reject"}""", ""),
    moved(3, """{"type":"say","word":"Reject"}""", ""),
    moved(4, """{"type":"say","word":"Approve"}""", "Three approve and two reject, so the team goes."),
    moved(1, """{"type":"play","from":{"name":"cards","seat":1},"positions":[1],"to":{"name":"played"},"word":"Play"}""", "Both play a card in secret. Bea has to play Success, but a spy has a choice."),
    moved(4, """{"type":"play","from":{"name":"cards","seat":4},"positions":[0],"to":{"name":"played"},"word":"Play"}""", "One Fail is enough, so the first mission fails. Ann knows that it was Eve's."),
    moved(0, """{"type":"point","seat":0}""", "The others know now that Bea or Eve is a spy. Ann leads next, and picks herself."),
    moved(0, """{"type":"point","seat":2}""", "To seem loyal, she leaves both of them out and picks Cy and Dee."),
    moved(0, """{"type":"point","seat":3}""", ""),
    moved(0, """{"type":"say","word":"Call the vote"}""", "Everyone may say what they like about the team, and may lie."),
    moved(0, """{"type":"say","word":"Approve"}""", ""),
    moved(2, """{"type":"say","word":"Approve"}""", "If half or more reject a team, the next player leads and picks another."),
    moved(3, """{"type":"say","word":"Approve"}""", ""),
    moved(4, """{"type":"say","word":"Approve"}""", ""),
    moved(1, """{"type":"say","word":"Reject"}""", "Only Bea rejects it. She knows about Eve now, so the other spy has to be on this team."),
    moved(2, """{"type":"play","from":{"name":"cards","seat":2},"positions":[0],"to":{"name":"played"},"word":"Play"}""", "Cy and Dee are loyal, so they have to play Success."),
    moved(3, """{"type":"play","from":{"name":"cards","seat":3},"positions":[0],"to":{"name":"played"},"word":"Play"}""", ""),
    moved(0, """{"type":"play","from":{"name":"cards","seat":0},"positions":[0],"to":{"name":"played"},"word":"Play"}""", "Ann plays a Fail, and the second mission fails too."),
    moved(1, """{"type":"point","seat":1}""", "Now the others know that Ann, Cy or Dee is a spy, but not which. Bea leads next."),
    moved(1, """{"type":"point","seat":2}""", "One more failed mission, and the spies win. If three succeed, they lose."),
))
