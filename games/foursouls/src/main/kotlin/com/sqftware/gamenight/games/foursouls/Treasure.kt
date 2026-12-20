package com.sqftware.gamenight.games.foursouls

internal fun Deeds.treasure() {
    "breakfast" { gives(hp = 1) }
    "dinner" { gives(hp = 1) }
    "meat" { gives(attackRoll = 1) }
    "synthoil" { gives(attackRoll = 1) }
    "steamy_sale" { gives(discount = 5) }
    "moms_coin_purse" { gives(lootStep = 1) }
    "moms_purse" { gives(lootStep = 1) }
    "polydactyly" { gives(lootPlays = 1, firstAttackAtk = 1) }
    "champion_belt" { gives(firstAttackAtk = 1, attacks = 1) }
    "trinity_shield" { silencesOthers = true }
    "empty_vessel" { gives(atk = 1) { hand(me).isEmpty() }; gives(attackRoll = 1) { cents(me) == 0 } }
    "daddy_haunt" { changesDamage { it + 1 }; iDie(anotherPlayer) { pass(self, to = it) } }
    "dry_baby" { changesDamage { 1 } }
    "the_dead_cat" { startsWithCounters = 9; changesDamage { hit -> hit - minOf(hit, counters(self)).also { addCounters(self, -it) } } }
    "the_chest" { isSoulWhenDestroyed = true }
    "shadow" { takesPenalties = true }

    "eye_of_greed" { anyoneRolls[5] { gain(3) } }
    "moms_box" { anyoneRolls[4](may = "loot 1, then discard 1") { loot(1); discard(1) } }
    "sacred_heart" { iWouldRoll[1](may = "make it a 6") { setDie(coming as Waiting.Roll, 6) } }
    "fanny_pack" { whenHurt { loot(1) } }
    "greeds_gullet" { iDie { gain(8) } }
    "guppys_collar" { wouldDie { roll() } then { if (it <= 3) { preventDeath(); if (isMyTurn) cutShort() } } }
    "dark_bum" { myTurnStarts { roll() } then { when (it) { in 1..2 -> gain(3); in 3..4 -> loot(1); else -> damage(me, 1) } } }
    "edens_blessing" { myTurnEnds(onlyIf = { cents(me) == 0 }) { gain(6) } }

    "crystal_ball" { taps(aNumber).once { aRollCounts(onlyIf = { Target.OfNumber(number) == cause.aim }) { loot(3) } } }
    "mr_boom" { taps(aMonster) { damage(it, 1) } }
    "host_hat" { taps { shield(me, points = 1) }.then(anotherPlayer) { damage(it, 1) } }
    "no" { taps(aUse) { cancel(it) } }
    "battery_bum" { pays(cents(4), aUsedItem) { recharge(it) } }
    "golden_razor_blade" { pays(cents(5), anyone) { damage(it, 1) } }
    "smelter" { pays(discarding(1)) { gain(3) } }
}
