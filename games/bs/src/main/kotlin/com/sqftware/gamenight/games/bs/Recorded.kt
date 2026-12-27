package com.sqftware.gamenight.games.bs

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of BS, with a wrong call and a right one, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1989, still = 10, "All the cards are dealt. The first to get rid of theirs wins, and lying is allowed.", listOf(
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,1,9],"to":{"name":"pile"},"most":4,"word":"Play as aces"}""", "Bea has the ace of spades, so she starts. She plays three cards as aces."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6],"to":{"name":"pile"},"most":4,"word":"Play as 2s"}""", "Next come 2s. Cy plays one card face down, and says that it's a 2."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"pile"},"most":4,"word":"Play as 3s"}""", "Ann has to play 3s, but she has none. So she lies, and plays a king as a 3."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[11],"to":{"name":"pile"},"most":4,"word":"Play as 4s"}""", "Nobody suspects it. Bea plays a card as a 4."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0,2],"to":{"name":"pile"},"most":4,"word":"Play as 5s"}""", "Cy plays two cards as 5s. That can be true, since Ann holds only the other two."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9,14,15],"to":{"name":"pile"},"most":4,"word":"Play as 6s"}""", "Ann really does have three 6s, and plays them all at once."),
    moved(1, """{"type":"say","word":"BS on 6s"}""", "Bea thinks that's a lie, and calls BS. The cards are turned over, and they are 6s."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"pile"},"most":4,"word":"Play as 7s"}""", "Bea was wrong, so she had to take the whole pile. Now she plays a card as a 7."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[5,6],"to":{"name":"pile"},"most":4,"word":"Play as 8s"}""", "Cy plays two cards as 8s. But Ann holds three 8s herself!"),
    moved(0, """{"type":"say","word":"BS on 8s"}""", "There can't be two more, so Ann calls BS. One of the cards is a 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[10],"to":{"name":"pile"},"most":4,"word":"Play as 9s"}""", "Cy lied, and had to take the pile. It's Ann's turn, and she plays her only 9."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"pile"},"most":4,"word":"Play as 10s"}""", "Bea plays a card as a 10."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0,11],"to":{"name":"pile"},"most":4,"word":"Play as jacks"}""", "Cy plays two cards as jacks."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9,11],"to":{"name":"pile"},"most":4,"word":"Play as queens"}""", "And Ann plays both her queens. It goes on until someone has no cards left."),
))
