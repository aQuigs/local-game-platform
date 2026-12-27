package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** How a Dominion deck grows from Coppers to a first Province, with a Village, a Smithy and a Militia, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 2474, still = 13, "Everyone starts with the same ten weak cards, and buys better ones. Most points win.", listOf(
    moved(0, """{"type":"play","from":{"name":"supply of Silver"},"positions":[0],"to":{"name":"discard","seat":0},"word":"Buy Silver"}""", "Treasures pay. With three Coppers, Ann buys a Silver, which goes to her discards."),
    moved(1, """{"type":"play","from":{"name":"supply of Militia"},"positions":[0],"to":{"name":"discard","seat":1},"word":"Buy Militia"}""", "So does the rest of her hand, and she draws five new cards. Then Bea buys a Militia."),
    moved(0, """{"type":"play","from":{"name":"supply of Smithy"},"positions":[0],"to":{"name":"discard","seat":0},"word":"Buy Smithy"}""", "Ann buys a Smithy. Her deck is empty, so her discards are shuffled into a new one."),
    moved(1, """{"type":"play","from":{"name":"supply of Village"},"positions":[0],"to":{"name":"discard","seat":1},"word":"Buy Village"}""", "That's how she draws what she bought. The Silver is in her hand already."),
    moved(0, """{"type":"play","from":{"name":"supply of Village"},"positions":[0],"to":{"name":"discard","seat":0},"word":"Buy Village"}""", "It pays two coins, so she buys a Village. Estates pay nothing, but are points at the end."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played"},"word":"Play Village"}""", "Before buying, one Action may be played. Bea's Village allows two more."),
    moved(1, """{"type":"play","from":{"name":"supply of Silver"},"positions":[0],"to":{"name":"discard","seat":1},"word":"Buy Silver"}""", "She plays no more, though, and buys a Silver."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played"},"word":"Play Smithy"}""", "Ann plays her Smithy, which draws three cards. All three are Coppers."),
    moved(0, """{"type":"play","from":{"name":"supply of Gold"},"positions":[0],"to":{"name":"discard","seat":0},"word":"Buy Gold"}""", "Now she has six, enough for a Gold, which pays three coins from then on."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played"},"word":"Play Militia"}""", "Militia is an Attack. It pays Bea two coins, and Ann has to discard down to three cards."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3,4],"to":{"name":"discard","seat":0},"most":2,"word":"Discard"}""", "She gives up two Estates, which are of no use before the end."),
    moved(1, """{"type":"play","from":{"name":"supply of Smithy"},"positions":[0],"to":{"name":"discard","seat":1},"word":"Buy Smithy"}""", "Bea buys a Smithy of her own."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played"},"word":"Play Village"}""", "Ann plays her Village. The card it draws is her Smithy, and she may play that too."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played"},"word":"Play Smithy"}""", "It draws three more cards, with the Gold among them. That makes eight coins."),
    moved(0, """{"type":"play","from":{"name":"supply of Province"},"positions":[0],"to":{"name":"discard","seat":0},"word":"Buy Province"}""", "Eight coins buy a Province, worth six points. When the last one is taken, the game ends."),
))
