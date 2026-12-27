package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A turn each in Four Souls, in which one player wins a soul and the other dies, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 4, still = 15, "Everyone fights the same monsters. The first to get four souls wins.", listOf(
    moved(0, """{"type":"pointat","pile":{"name":"laid out 0"},"position":0}""", "Ann plays as Lilith. Each character comes with an item of its own."),
    moved(1, """{"type":"pointat","pile":{"name":"laid out 0"},"position":0}""", "Bea plays as Eden, who picks an item from three."),
    moved(0, """{"type":"say","word":"Roll"}""", "The lowest roll goes first."),
    moved(1, """{"type":"say","word":"Roll"}""", "That's Ann."),
    moved(1, """{"type":"pointat","pile":{"name":"laid out 2"},"position":0}""", ""),
    moved(1, """{"type":"say","word":"Let things go"}""", "Others may respond to anything that happens. Bea lets it all go for now."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"stack"},"word":"Play"}""", "A turn has a loot card, an attack and a purchase in it. Ann starts with a bomb."),
    moved(0, """{"type":"pointat","pile":{"name":"monster 1"},"position":0}""", "She throws it at Greed, a boss with 3 health. That leaves it with 2."),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(0, """{"type":"say","word":"Attack"}""", "Then she attacks."),
    moved(0, """{"type":"pointat","pile":{"name":"monster 1"},"position":0}""", "Greed again. The 4+ on its card means that a roll of 4 or more hits it."),
    moved(0, """{"type":"say","word":"Roll"}""", "She rolls a 5, for 1 damage. With less than 4, Greed would have hurt her."),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(0, """{"type":"say","word":"Roll"}""", "Another hit, and that was Greed's last health."),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(0, """{"type":"say","word":"OK"}""", "A dead boss is a soul for Ann. It also pays 9¢, and a chest turns up in its place."),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(0, """{"type":"say","word":"Roll"}""", "What's in the chest takes a roll. A 6 is worth three loot cards."),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(0, """{"type":"say","word":"Buy"}""", "Ann has 12¢ now, and an item costs 10¢."),
    moved(0, """{"type":"pointat","pile":{"name":"treasure 0"},"position":0}""", "She buys Dark Bum, which mostly brings her coins or cards as her turns start."),
    moved(0, """{"type":"say","word":"End turn"}""", "That's all she can do, so it's Bea's turn."),
    moved(1, """{"type":"say","word":"Attack"}""", "Bea attacks too."),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(1, """{"type":"pointat","pile":{"name":"monster 0"},"position":0}""", "Whoever kills Mulliboom deals 3 damage to a player, and Ann has only 2 health."),
    moved(1, """{"type":"say","word":"Roll"}""", "Bea needs a 2 or more, and rolls a 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"stack"},"word":"Play"}""", "So Ann responds. She turns Lilith sideways, which lets her play a loot card."),
    moved(0, """{"type":"pointat","pile":{"name":"laid out 1"},"position":0}""", "The Magician changes a roll."),
    moved(0, """{"type":"say","word":"1"}""", "She makes it a 1. That misses, so Mulliboom hits Bea, for 4 damage."),
    moved(0, """{"type":"say","word":"Let things go"}""", "Bea has only 2 health, and dies. That costs her a loot card, 1¢ and her turn."),
))
