package com.sqftware.gamenight.games.dealornodeal

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three rounds of Deal or No Deal, up to the deal, for a newcomer to watch. */
internal val recorded = Recording(seats = 1, seed = 3, still = 18, "The 26 cases hold 26 different sums, from a penny to \$1,000,000. Nobody knows which.", listOf(
    moved(0, """{"type":"take","from":{"name":"case11"},"to":{"name":"podium"}}""", "Ann keeps case 11. She wins what's inside, unless she sells it first."),
    moved(0, """{"type":"flip","from":{"name":"case6"},"to":{"name":"case6"}}""", "Now she opens six of the others. This one has \$300, so that isn't in hers."),
    moved(0, """{"type":"flip","from":{"name":"case2"},"to":{"name":"case2"}}""", "Each sum that she finds goes dark on the board. \$75,000 is gone."),
    moved(0, """{"type":"flip","from":{"name":"case19"},"to":{"name":"case19"}}""", "She hopes to find small ones. Then the big ones may still be in her own case."),
    moved(0, """{"type":"flip","from":{"name":"case20"},"to":{"name":"case20"}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"case3"},"to":{"name":"case3"}}""", "\$200,000 is not what she wanted to see."),
    moved(0, """{"type":"flip","from":{"name":"case17"},"to":{"name":"case17"}}""", "That's six. The banker calls, and offers to buy her case."),
    moved(0, """{"type":"say","word":"No deal"}""", "The million is still on the board, so no deal. With more players, the next would go now."),
    moved(0, """{"type":"flip","from":{"name":"case18"},"to":{"name":"case18"}}""", "Ann has to open five this time. Losing \$10 is good news."),
    moved(0, """{"type":"flip","from":{"name":"case21"},"to":{"name":"case21"}}""", "\$5,000 isn't bad either."),
    moved(0, """{"type":"flip","from":{"name":"case22"},"to":{"name":"case22"}}""", "But this one had \$500,000. The less is left on the board, the less the banker offers."),
    moved(0, """{"type":"flip","from":{"name":"case12"},"to":{"name":"case12"}}""", "\$750 hardly matters."),
    moved(0, """{"type":"flip","from":{"name":"case26"},"to":{"name":"case26"}}""", "That's five, so the banker calls again."),
    moved(0, """{"type":"say","word":"No deal"}""", "\$35,000 is better, but offers go up as cases go, and the million is still there. No deal."),
    moved(0, """{"type":"flip","from":{"name":"case24"},"to":{"name":"case24"}}""", "Four more. \$100,000 is gone."),
    moved(0, """{"type":"flip","from":{"name":"case4"},"to":{"name":"case4"}}""", "This one has the penny."),
    moved(0, """{"type":"flip","from":{"name":"case23"},"to":{"name":"case23"}}""", "\$200 is good news too."),
    moved(0, """{"type":"flip","from":{"name":"case10"},"to":{"name":"case10"}}""", "\$300,000 is a big loss. Now what will the banker say?"),
    moved(0, """{"type":"say","word":"Deal","color":"RED"}""", "\$65,000! Of the sums left, only three are more than that, and eight are less. Ann deals."),
    moved(0, """{"type":"say","word":"Yes, deal","color":"RED"}""", "The money is hers. Her own case opens now, to show whether it was a good deal."),
))
