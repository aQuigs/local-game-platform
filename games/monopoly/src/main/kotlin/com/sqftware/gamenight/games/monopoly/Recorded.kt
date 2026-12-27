package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Monopoly, up to a trade for a whole color, houses there and rent for one, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 221313, still = 29, "Everyone starts with \$1,500. The last one who isn't bankrupt wins.", listOf(
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Cy goes first, rolls 9 and lands on Connecticut Avenue. Nobody owns it yet."),
    moved(2, """{"type":"say","word":"Buy $120"}""", "Cy buys it for \$120. Whoever else lands there now has to pay Cy rent."),
    moved(2, """{"type":"say","word":"End turn"}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 6 and lands on Oriental Avenue, which is light blue too."),
    moved(0, """{"type":"say","word":"Buy $100"}""", "She buys it for \$100."),
    moved(0, """{"type":"say","word":"End turn"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls 3 and lands on Baltic Avenue."),
    moved(1, """{"type":"say","word":"Buy $60"}""", "Bea buys it for \$60. It's cheap, but so is its rent."),
    moved(1, """{"type":"say","word":"End turn"}""", ""),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Cy rolls 10 and lands on New York Avenue."),
    moved(2, """{"type":"say","word":"Buy $200"}""", "Cy buys this one too, for \$200."),
    moved(2, """{"type":"say","word":"End turn"}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls doubles, so she'll go again. She lands on Vermont Avenue."),
    moved(0, """{"type":"say","word":"Buy $100"}""", "She buys it, her second light blue property. Cy has the third."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "She rolls again, and lands on St. James Place."),
    moved(0, """{"type":"say","word":"Buy $180"}""", "She buys it for \$180. It's orange, like Cy's New York Avenue."),
    moved(0, """{"type":"say","word":"Trade"}""", "Ann wants every light blue property, so she offers Cy a trade."),
    moved(0, """{"type":"point","seat":2}""", ""),
    moved(0, """{"type":"flip","from":{"name":"pick ST_JAMES"},"to":{"name":"pick ST_JAMES"}}""", "She'd give St. James Place, which would be Cy's second orange property."),
    moved(0, """{"type":"flip","from":{"name":"pick CONNECTICUT"},"to":{"name":"pick CONNECTICUT"}}""", "For that, she'd get Connecticut Avenue, the last light blue one."),
    moved(0, """{"type":"say","word":"Offer"}""", ""),
    moved(2, """{"type":"say","word":"Accept"}""", "Cy accepts. Ann now owns all three of a color, so she can build houses there."),
    moved(0, """{"type":"say","word":"Deeds","at":[{"name":"deeds","seat":0}]}""", ""),
    moved(0, """{"type":"say","word":"Build $50"}""", "A house costs \$50 here. She builds one on each of the three."),
    moved(0, """{"type":"say","word":"Build $50"}""", ""),
    moved(0, """{"type":"say","word":"Build $50"}""", ""),
    moved(0, """{"type":"say","word":"Done"}""", "She keeps the rest of her money, since she may have to pay rent too."),
    moved(0, """{"type":"say","word":"End turn"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea lands on Vermont Avenue. The rent was \$6, but with a house it's \$30."),
    moved(1, """{"type":"say","word":"End turn"}""", "With more houses, it would be far more. Whoever can't pay any longer is out."),
))
