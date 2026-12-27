package com.sqftware.gamenight.games.handsandfeet

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The start of a round of Hands and Feet, from the grab to a second clean book, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 299, still = 15, "Players score for books, which are cards of one rank. Both flip a card to see who starts.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":0},"word":"Flip"}""", "Ann flips an 8."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":1},"word":"Flip"}""", "Bea flips a 2, so Ann goes first."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"grab","seat":0},"word":"Grab"}""", "Ann grabs two stacks of 11 cards for Bea. It's exactly 22, which scores 100 points."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"grab","seat":1},"word":"Grab"}""", "Bea does the same. One stack is Ann's hand, and the other is her foot, for later."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1,6],"to":{"name":"meld1"},"word":"Pick up"}""", "The discard is a 5. With two in her hand, Ann may pick it up instead of drawing."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"meld1"}}""", "Her third 5 joins them. A player's first books have to come to 50 points. That's 20."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,1,5,7],"to":{"name":"meld3"}}""", "Four 9s are another 20."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,1,2],"to":{"name":"meld4"}}""", "Two 4s and a 2, which is wild, bring it to 70."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard"}}""", "Her last card is her discard. So she picks up her foot for her next turn."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1},"word":"Draw two"}""", "Bea draws two cards."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,1,8],"to":{"name":"meld2"}}""", "She lays three 8s."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,2,3],"to":{"name":"meld6"}}""", "Then two aces and a joker, which is wild too."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,1,5],"to":{"name":"meld7"}}""", "And two queens with another. That's 175 points, far more than she needs."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"discard"}}""", "She discards a red three. Left over at the end, it would cost her 300 points."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0},"word":"Draw two"}""", "Threes can't be picked up, so Ann draws two cards."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2,3,6],"to":{"name":"meld1"}}""", "Her foot has three more 5s. That closes the book at seven cards."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2,4],"to":{"name":"meld3"}}""", "With no wild cards it's clean, and scores 500. Two more 9s make six of those."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"meld4"}}""", "Her 4 goes with the others."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"discard"}}""", "She discards a black three, so now Bea can't pick up either."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1},"word":"Draw two"}""", "Bea draws two cards."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"discard"}}""", "She discards the 4 of clubs."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0},"word":"Draw two"}""", "Ann draws two, and one of them is the 9 she was missing."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[7],"to":{"name":"meld3"}}""", "That's a second clean book."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"discard"}}""", "Her red three goes. To go out, she still needs a clean book and three with wild cards."),
))
