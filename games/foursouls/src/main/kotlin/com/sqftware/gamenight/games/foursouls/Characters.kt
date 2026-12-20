package com.sqftware.gamenight.games.foursouls

/** The characters, whose text but for these two is only that they turn sideways to play a loot card, and what each starts with. */
internal fun Deeds.characters() {
    "cain" { goesFirst = true }
    "eden" { startsWithOneOf = 3 }

    "blood_lust" { taps(anyone) { boost(it, atk = 1) }; myTurnEnds { recharge(self) } }
    "book_of_belial" { taps(aRoll, "Add 1") { turnDie(it, 1) }; taps(aRoll, "Subtract 1") { turnDie(it, -1) }; myTurnEnds { recharge(self) } }
    "forever_alone" {
        taps(anotherPlayer, "Steal 1¢") { stealCents(it, 1) }
        taps("Look at a deck") { lookAtTop(chooseStock()) }
        taps("Discard 1, loot 1") { discard(1); loot(1) }
        whenHurt { recharge(self) }
    }
    "incubus" { taps(anotherPlayer, "Look at a hand") { swapFromHand(it) }; taps("Loot 1, put 1 back") { loot(1); putBack() } }
    "lazarus_rags" { afterMyPenalty { treasure() } }
    "sleight_of_hand" { taps { reorder(chooseStock(), 5) } }
    "the_bone" {
        taps("Add a counter") { addCounters(self, 1) }
        pays(removing(1), aRoll, "Add 1 to a roll") { turnDie(it, 1) }
        pays(removing(2), anyone, "Deal 1 damage") { damage(it, 1) }
        pays(removing(5), "Become a soul") { becomeSoul(self, losesAbilities = true) }
    }
    "the_curse" { myTurnStarts { mill(chooseStock()) }; taps(topOfADiscard) { fromDiscardToTop(it) } }
    "the_d6" { taps(aRoll) { rerollDie(it) }; myTurnEnds { recharge(self) } }
    "yum_heart" { taps(anyone) { shield(it, Shield(allBut = 0)) }; myTurnEnds { recharge(self) } }

    "soul_of_gluttony" { goesTo = { hand(it).size >= 10 } }
    "soul_of_greed" { goesTo = { cents(it) >= 25 } }
    "soul_of_guppy" { goesTo = { items(it).count { item -> item.card.isGuppy } >= 2 } }
}
