package com.sqftware.gamenight.games.codenames

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Codenames, up to the assassin, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 165816, still = 11, "Ann and Cy are the Red team, Bea and Dee the Blue. The first to find all its words wins.", listOf(
    moved(2, """{"type":"say","word":"Start"}""", "Cy and Bea are the spymasters. Only they can see which words are red and which blue."),
    moved(2, """{"type":"say","word":"Clue for 3","bid":{"count":3}}""", "Red goes first. Cy has a clue that fits three red words."),
    moved(2, """{"type":"write","word":"Give clue","least":1,"most":20,"text":"CLOTHES"}""", "A clue is a single word, and Cy may say nothing else about it."),
    moved(0, """{"type":"play","from":{"name":"word17"},"positions":[0],"to":{"name":"tokens0"},"word":"Guess Coat"}""", "Ann guesses Coat. As long as she finds red words, she may guess again."),
    moved(0, """{"type":"play","from":{"name":"word9"},"positions":[0],"to":{"name":"tokens0"},"word":"Guess Cap"}""", "A cap is something to wear too."),
    moved(0, """{"type":"play","from":{"name":"word19"},"positions":[0],"to":{"name":"tokens0"},"word":"Guess Cape"}""", "So is a cape. That makes three."),
    moved(0, """{"type":"say","word":"Stop"}""", "Ann could guess once more, but nothing else on the table fits. So she stops."),
    moved(1, """{"type":"say","word":"Clue for 2","bid":{"count":2}}""", "Now it's Blue's turn. Bea has a clue for two words."),
    moved(1, """{"type":"write","word":"Give clue","least":1,"most":20,"text":"TENNIS"}""", "It's tennis. Her partner Dee thinks it over."),
    moved(3, """{"type":"play","from":{"name":"word0"},"positions":[0],"to":{"name":"tokens1"},"word":"Guess Shot"}""", "A good shot wins a point in tennis, so Dee guesses Shot."),
    moved(3, """{"type":"play","from":{"name":"word4"},"positions":[0],"to":{"name":"tokens1"},"word":"Guess Grass"}""", "Tennis is played on grass too. That makes two."),
    moved(3, """{"type":"say","word":"Stop"}""", "Dee stops there."),
    moved(2, """{"type":"say","word":"Clue for 2","bid":{"count":2}}""", "Cy has a clue for two more red words."),
    moved(2, """{"type":"write","word":"Give clue","least":1,"most":20,"text":"FAIRYTALE"}""", "Fairy tales have frogs, giants and wolves in them, so Ann has to pick two of three."),
    moved(0, """{"type":"play","from":{"name":"word23"},"positions":[0],"to":{"name":"tokens0"},"word":"Guess Frog"}""", "She tries Frog first."),
    moved(0, """{"type":"play","from":{"name":"word1"},"positions":[0],"to":{"name":"tokens0"},"word":"Guess Wolf"}""", "Then she tries Wolf. It's a bystander, a word of neither team, so Red's turn is over."),
    moved(1, """{"type":"say","word":"Clue for 3","bid":{"count":3}}""", "Bea tries for three words at once."),
    moved(1, """{"type":"write","word":"Give clue","least":1,"most":20,"text":"TRAVEL"}""", "Travel could be Train, Boat, Holiday or Helicopter. Dee has to choose."),
    moved(3, """{"type":"play","from":{"name":"word5"},"positions":[0],"to":{"name":"tokens1"},"word":"Guess Train"}""", "Dee begins with Train."),
    moved(3, """{"type":"play","from":{"name":"word20"},"positions":[0],"to":{"name":"tokens1"},"word":"Guess Boat"}""", "Then comes Boat, and there's one more to find."),
    moved(3, """{"type":"play","from":{"name":"word18"},"positions":[0],"to":{"name":"tokens1"},"word":"Guess Helicopter"}""", "Dee picks Helicopter. One word is the assassin, and a team that guesses it loses at once."),
))
