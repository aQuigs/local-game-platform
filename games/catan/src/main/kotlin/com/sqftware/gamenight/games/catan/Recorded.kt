package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Setting up and the first round of Catan, up to a trade and a third settlement, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 79, still = 31, "Settle this island. Settlements are worth 1 point and cities 2. 10 points win.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice","seat":0}}""", "Everyone rolls for who starts."),
    moved(1, """{"type":"roll","pile":{"name":"dice","seat":1}}""", ""),
    moved(2, """{"type":"roll","pile":{"name":"dice","seat":2}}""", "Ann's 10 is the highest, so she goes first."),
    moved(0, """{"type":"play","from":{"name":"placing","seat":0},"positions":[0],"to":{"name":"corner 1,5"}}""", "Everyone gets two free settlements. Ann places one where three lands meet."),
    moved(0, """{"type":"play","from":{"name":"placing","seat":0},"positions":[0],"to":{"name":"corner 1,5"}}""", "Each land has a number. When that's rolled, she gets a card from it."),
    moved(0, """{"type":"play","from":{"name":"placing","seat":0},"positions":[0],"to":{"name":"side 3,9"}}""", "A free road goes beside it."),
    moved(1, """{"type":"play","from":{"name":"placing","seat":1},"positions":[0],"to":{"name":"corner -3,1"}}""", "Bea settles by two forests and hills, for the lumber and brick that roads cost."),
    moved(1, """{"type":"play","from":{"name":"placing","seat":1},"positions":[0],"to":{"name":"corner -3,1"}}""", ""),
    moved(1, """{"type":"play","from":{"name":"placing","seat":1},"positions":[0],"to":{"name":"side -5,3"}}""", ""),
    moved(2, """{"type":"play","from":{"name":"placing","seat":2},"positions":[0],"to":{"name":"corner 3,-1"}}""", "Cy goes for ore and grain, which is what a city costs."),
    moved(2, """{"type":"play","from":{"name":"placing","seat":2},"positions":[0],"to":{"name":"corner 3,-1"}}""", ""),
    moved(2, """{"type":"play","from":{"name":"placing","seat":2},"positions":[0],"to":{"name":"side 7,-3"}}""", ""),
    moved(2, """{"type":"play","from":{"name":"placing","seat":2},"positions":[0],"to":{"name":"corner 2,-4"}}""", "The second time around, the last goes first, so it's Cy again."),
    moved(2, """{"type":"play","from":{"name":"placing","seat":2},"positions":[0],"to":{"name":"corner 2,-4"}}""", "A second settlement also gives a card of each land beside it right away."),
    moved(2, """{"type":"play","from":{"name":"placing","seat":2},"positions":[0],"to":{"name":"side 5,-9"}}""", ""),
    moved(1, """{"type":"play","from":{"name":"placing","seat":1},"positions":[0],"to":{"name":"corner -1,-5"}}""", "Bea's second one is beside two pastures and fields, for wool and grain."),
    moved(1, """{"type":"play","from":{"name":"placing","seat":1},"positions":[0],"to":{"name":"corner -1,-5"}}""", ""),
    moved(1, """{"type":"play","from":{"name":"placing","seat":1},"positions":[0],"to":{"name":"side -2,-12"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"placing","seat":0},"positions":[0],"to":{"name":"corner -1,-1"}}""", "Ann needs brick, and finds hills with a 6. A 6 or an 8 is rolled often."),
    moved(0, """{"type":"play","from":{"name":"placing","seat":0},"positions":[0],"to":{"name":"corner -1,-1"}}""", "She gets a brick, a wool and a grain to start with."),
    moved(0, """{"type":"play","from":{"name":"placing","seat":0},"positions":[0],"to":{"name":"side -1,-3"}}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 8. Both forests with an 8 pay, so she and Cy get lumber."),
    moved(0, """{"type":"play","from":{"name":"tokens","seat":0},"positions":[0],"to":{"name":"side 1,-3"}}""", "A road costs a brick and a lumber. Ann builds toward a spot for a third settlement."),
    moved(0, """{"type":"say","word":"End turn"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls 3, which pays only Cy: two ore, since both settlements touch that land."),
    moved(1, """{"type":"say","word":"End turn"}""", ""),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Cy rolls 6. That brings Cy grain, and Ann and Bea a brick each."),
    moved(2, """{"type":"play","from":{"name":"tokens","seat":2},"positions":[2],"to":{"name":"corner 3,-1"}}""", "Cy makes a settlement a city, for three ore and two grain. It'll get two cards a time."),
    moved(2, """{"type":"say","word":"End turn"}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 11, for a wool. All she lacks for a settlement now is lumber."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"shown","seat":0}}""", "So she offers a wool for a lumber."),
    moved(0, """{"type":"flip","from":{"name":"lumber"},"to":{"name":"lumber"}}""", ""),
    moved(0, """{"type":"point","seat":2}""", "She asks Cy, who got lumber when she rolled the 8."),
    moved(2, """{"type":"say","word":"Give lumber for wool"}""", "Cy has no wool, so Cy agrees."),
    moved(0, """{"type":"play","from":{"name":"tokens","seat":0},"positions":[1],"to":{"name":"corner 1,-1"}}""", "Ann builds her third settlement. That's 3 points, and from now on ore when a 9 comes."),
))
