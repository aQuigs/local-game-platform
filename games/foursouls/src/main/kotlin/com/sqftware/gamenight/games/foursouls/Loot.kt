package com.sqftware.gamenight.games.foursouls

internal fun Deeds.loot() {
    "a_penny" { plays { gain(1) } }
    "two_cents" { plays { gain(2) } }
    "three_cents" { plays { gain(3) } }
    "four_cents" { plays { gain(4) } }
    "a_nickel" { plays { gain(5) } }
    "a_dime" { plays { gain(10) } }
    "bomb" { plays(anyone) { damage(it, 1) } }
    "gold_bomb" { plays(anyone) { damage(it, 3) } }
    "butter_bean" { plays(aUseOrLoot) { cancel(it) } }
    "dice_shard" { plays(aRoll) { rerollDie(it) } }
    "lil_battery" { plays(aUsedItem) { recharge(it) } }
    "soul_heart" { plays(aPlayer) { shield(it, points = 1) } }
    "dagaz" { plays(aCurse, "Destroy a curse") { destroy(it) }; plays(aPlayer, "Prevent 1 damage") { shield(it, points = 1) } }

    "pills" { plays { roll() } then { when (it) { in 1..2 -> loot(1); in 3..4 -> loot(3); else -> discard(1) } } }
    "pills_2" { plays { roll() } then { when (it) { in 1..2 -> gain(4); in 3..4 -> gain(7); else -> lose(4) } } }
    "pills_3" { plays { roll() } then { when (it) { in 1..2 -> boost(me, atk = 1); in 3..4 -> boost(me, hp = 1); else -> damage(me, 1) } } }

    "o_the_fool" { plays { cutShort() } }
    "ii_the_high_priestess" { plays(anyone) { roll() } then { damage(cause.aim, it) } }
    "iii_the_empress" { plays(aPlayer) { boost(it, atk = 1, rolls = 1) } }
    "v_the_hierophant" { plays(anyone) { shield(it, Shield(ofOneHit = 2)) } }
    "vi_the_lovers" { plays(aPlayer) { boost(it, hp = 2) } }
    "vii_the_chariot" { plays(aPlayer) { boost(it, atk = 1, hp = 1) } }
    "viii_justice" { plays(aPlayer, fixes = { listOf(hand(it).size - hand(me).size, cents(it) - cents(me)) }) { cause.fixed.let { (cards, cents) -> loot(cards); gain(cents) } } }
    "xiii_death" { plays(aPlayer) { kill(it.target) } }
    "xiv_temperance" { plays("1 damage for 4¢") { damage(me, 1); gain(4) }; plays("2 damage for 8¢") { damage(me, 2); gain(8) } }
    "xvii_the_stars" { plays { treasure() } }

    "bloody_penny" { anyPlayerDies { loot(1) } }
    "broken_ankh" { wouldDie { roll() } then { if (it == 6) { preventDeath(); if (isMyTurn) cutShort() } } }
    "counterfeit_penny" { changesGain { it + 1 } }
    "curved_horn" { gives(firstAttackAtk = 1) }
    "guppys_hairball" { iWouldBeHurt { roll() } then { if (it == 6) prevent(1) } }
    "lost_soul" { arrives { becomeSoul(self) } }
    "swallowed_penny" { whenHurt { gain(1) } }
}
