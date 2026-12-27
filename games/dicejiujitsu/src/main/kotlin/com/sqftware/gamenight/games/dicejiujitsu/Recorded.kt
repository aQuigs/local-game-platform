package com.sqftware.gamenight.games.dicejiujitsu

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Five bouts of Dice Jiu-Jitsu, with a war, a color that beats a 20 and a king, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 952433, still = 7, "Ann and Bea each have a hat of the same 20 odd dice. Whoever wins all 40 wins the game.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[12],"to":{"name":"dice","seat":0},"word":"Throw"}""", "Ann secretly picks a die to throw. A 12-sided one is likely to come up high."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"dice","seat":1},"word":"Throw"}""", "Bea picks one in secret too, and then both are thrown."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"dice","seat":0},{"name":"dice","seat":1}]}""", "Ann's 9 beats Bea's 4, so she takes both dice. She'll throw them once her hat is empty."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[11],"to":{"name":"dice","seat":0},"word":"Throw"}""", "Next, Ann picks her 10-sided die."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[11],"to":{"name":"dice","seat":1},"word":"Throw"}""", "Bea picks her 12-sided one."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[11],"to":{"name":"dice","seat":0},"word":"Throw again"}""", "Both threw an 8, so it's war: each throws another die. Ann picks one with 20 sides."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[8],"to":{"name":"dice","seat":1},"word":"Throw again"}""", "Bea picks her doubling cube, which goes from 2 to 64."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"dice","seat":0},{"name":"dice","seat":1}]}""", "Her 16 beats Ann's 14, so Bea takes all four dice."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[11],"to":{"name":"dice","seat":0},"word":"Throw"}""", "Ann picks a die that shows only colors. A color counts as 0, but it has one trick."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"dice","seat":1},"word":"Throw"}""", "Bea picks her 20-sided die."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"dice","seat":0},{"name":"dice","seat":1}]}""", "Bea threw a 20, as high as it goes. But a color beats a die's highest face, so Ann wins."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[12],"to":{"name":"dice","seat":0},"word":"Throw"}""", "Ann picks a die that shows cards. An ace counts as 1, but the others as 9 to 13."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"dice","seat":1},"word":"Throw"}""", "Bea picks one with spots, which only go up to 6."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"dice","seat":0},{"name":"dice","seat":1}]}""", "Ann's king wins, 13 to 6. It also lets her pick the next die that Bea throws."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[8],"to":{"name":"dice","seat":1},"word":"Throw theirs"}""", "She picks one that can't show more than a 4."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[8],"to":{"name":"dice","seat":0},"word":"Throw"}""", "For herself, she picks her own doubling cube."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"dice","seat":0},{"name":"dice","seat":1}]}""", "32 beats 2. Ann has 22 dice now, and they go on until one of them has all 40."),
))
