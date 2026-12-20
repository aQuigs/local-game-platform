package com.sqftware.gamenight.games.foursouls

/** The characters, whose text but for these two is only that they turn sideways to play a loot card, and what each starts with. */
internal fun Deeds.characters() {
    "cain" { goesFirst = true }
    "eden" { startsWithOneOf = 3 }
    "the_lost" { myTurnEnds(aUsedCharacter, may = "recharge a character") { recharge(it) } }

    "bag_o_trash" {
        pays(cents(3), "Play another loot card") { addLootPlays(1) }
        pays(cents(4), "Loot 1") { loot(1) }
        pays(cents(6), anyone, "Deal 1 damage") { damage(it, 1) }
    }
    "blood_lust" { taps(anyone) { boost(it, atk = 1) }; myTurnEnds { recharge(self) } }
    "book_of_belial" { taps(aRoll, "Add 1") { turnDie(it, 1) }; taps(aRoll, "Subtract 1") { turnDie(it, -1) }; myTurnEnds { recharge(self) } }
    "dark_arts" { anyoneRolls[6] { gain(2) }; anotherPlayerDies { loot(1) } }
    "forever_alone" {
        taps(anotherPlayer, "Steal 1¢") { stealCents(it, 1) }
        taps("Look at a deck") { lookAtTop(chooseStock()) }
        taps("Discard 1, loot 1") { discard(1); loot(1) }
        whenHurt { recharge(self) }
    }
    "gimpy" {
        whenHurt(oneOf("Gain 2¢", "Loot 1, then discard 1", "Gain +2 attack")) {
            when (it) {
                "Gain 2¢" -> gain(2)
                "Gain +2 attack" -> boost(me, atk = 2)
                else -> { loot(1); discard(1) }
            }
        }
    }
    "holy_mantle" { taps(aPlayer).onceThisTurn { theyWouldDie { preventDeath(); if (them == whoeverTurnItIs) cutShort() } }; myTurnEnds { recharge(self) } }
    "incubus" { taps(anotherPlayer, "Look at a hand") { swapFromHand(it) }; taps("Loot 1, put 1 back") { loot(1); putBack() } }
    "infestation" { taps { loot(2); discard(1) } }
    "lazarus_rags" { afterMyPenalty { treasure() } }
    "lord_of_the_pit" { taps(onlyIf = { isAttacking }) { if (cancelAttack()) addAttacks(1) } }
    "sleight_of_hand" { taps { reorder(chooseStock(), 5) } }
    "the_bone" {
        taps("Add a counter") { addCounters(self, 1) }
        pays(removing(1), aRoll, "Add 1 to a roll") { turnDie(it, 1) }
        pays(removing(2), anyone, "Deal 1 damage") { damage(it, 1) }
        pays(removing(5), "Become a soul") { becomeSoul(self, losesAbilities = true) }
    }
    "the_curse" { myTurnStarts { mill(chooseStock()) }; taps(topOfADiscard) { fromDiscardToTop(it) } }
    "the_d6" { taps(aRoll) { rerollDie(it) }; myTurnEnds { recharge(self) } }
    "void" { taps("Discard your hand, loot as many") { loot(discardHand()) }; taps(aLooseMonsterOrShopItem, "Discard a monster or shop item") { putInDiscard(it) } }
    "wooden_nickel" { taps(aPlayer) { roll() } then { gain(it, them) } }
    "yum_heart" { taps(anyone) { shield(it, ANY) }; myTurnEnds { recharge(self) } }

    "soul_of_gluttony" { goesTo = { hand(it).size >= 10 } }
    "soul_of_greed" { goesTo = { cents(it) >= 25 } }
    "soul_of_guppy" { goesTo = { items(it).count { item -> item.card.isGuppy } >= 2 } }
}
