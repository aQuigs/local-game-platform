package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Placing armies and everyone's first turn of Risk, in which two of them complete a continent and one loses it again, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 23, still = 13, "All 42 territories are dealt out, one army on each. The last player left on the map wins.", listOf(
    moved(0, """{"type":"flip","from":{"name":"WESTERN_AUSTRALIA"},"to":{"name":"WESTERN_AUSTRALIA"},"word":"Place"}""", "Everyone adds 21 more armies where they like. Ann holds most of Australia."),
    moved(0, """{"type":"say","word":"Rest here"}""", "She puts all of hers there, next to the one part that isn't hers."),
    moved(1, """{"type":"flip","from":{"name":"BRAZIL"},"to":{"name":"BRAZIL"},"word":"Place"}""", "Bea holds all of South America but Peru. She puts hers in Brazil, next to it."),
    moved(1, """{"type":"say","word":"Rest here"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"EASTERN_AUSTRALIA"},"to":{"name":"EASTERN_AUSTRALIA"},"word":"Place"}""", "Cy guards Eastern Australia against Ann with two more."),
    moved(2, """{"type":"flip","from":{"name":"EASTERN_AUSTRALIA"},"to":{"name":"EASTERN_AUSTRALIA"},"word":"Place"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"CENTRAL_AMERICA"},"to":{"name":"CENTRAL_AMERICA"},"word":"Place"}""", "Cy puts the rest in Central America, next to Bea's Venezuela."),
    moved(2, """{"type":"say","word":"Rest here"}""", ""),
    moved(0, """{"type":"flip","from":{"name":"WESTERN_AUSTRALIA"},"to":{"name":"WESTERN_AUSTRALIA"},"word":"Place"}""", "Ann's turn starts with 4 new armies, one for every three territories she holds."),
    moved(0, """{"type":"say","word":"Rest here"}""", ""),
    moved(0, """{"type":"play","from":{"name":"WESTERN_AUSTRALIA"},"positions":[0],"to":{"name":"EASTERN_AUSTRALIA"}}""", "She attacks, but her 5 loses to Cy's 6 and her 2 to the 3. That costs her two armies."),
    moved(0, """{"type":"say","word":"Roll"}""", "She rolls again. Her two sixes beat both of Cy's dice, so Cy loses two."),
    moved(0, """{"type":"say","word":"Roll"}""", "A 6 beats Cy's 3. That was Cy's last army there, so the territory is Ann's."),
    moved(0, """{"type":"say","word":"Done"}""", "With all of Australia, she'll get 2 more armies every turn, for as long as she holds it."),
    moved(0, """{"type":"say","word":"Fortify"}""", "At the end of her turn, Ann can move armies from one territory to another."),
    moved(0, """{"type":"play","from":{"name":"WESTERN_AUSTRALIA"},"positions":[0],"to":{"name":"INDONESIA"}}""", "Indonesia is the only way into Australia, so she guards it with all she can."),
    moved(0, """{"type":"say","word":"Move all"}""", "For taking a territory, she also gets a card. Sets of three bring more armies."),
    moved(1, """{"type":"flip","from":{"name":"BRAZIL"},"to":{"name":"BRAZIL"},"word":"Place"}""", "Bea gets 4 new armies too, and adds them to Brazil."),
    moved(1, """{"type":"say","word":"Rest here"}""", ""),
    moved(1, """{"type":"play","from":{"name":"BRAZIL"},"positions":[0],"to":{"name":"PERU"}}""", "She takes Peru from Ann with a 3 against a 1. Now all of South America is hers."),
    moved(1, """{"type":"say","word":"Done"}""", ""),
    moved(1, """{"type":"say","word":"End turn"}""", "But Venezuela has only one army, next to all of Cy's. It's a mistake to leave it so."),
    moved(2, """{"type":"flip","from":{"name":"CENTRAL_AMERICA"},"to":{"name":"CENTRAL_AMERICA"},"word":"Place"}""", "Cy gets 4 armies, and puts them in Central America."),
    moved(2, """{"type":"say","word":"Rest here"}""", ""),
    moved(2, """{"type":"play","from":{"name":"CENTRAL_AMERICA"},"positions":[0],"to":{"name":"VENEZUELA"}}""", "Cy attacks Venezuela, and a 6 beats Bea's 4."),
    moved(2, """{"type":"say","word":"Done"}""", "Bea doesn't hold the whole continent any longer, so she won't get armies for it."),
    moved(2, """{"type":"say","word":"End turn"}""", "Ann still does. Her next turn starts with 6 armies, 2 of them for Australia."),
))
