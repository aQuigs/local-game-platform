package com.sqftware.gamenight.games.foursouls

internal fun Deeds.treasure() {
    alwaysThere()
    whenSomethingHappens()
    used()
}

private fun Deeds.alwaysThere() {
    "breakfast" { gives(hp = 1) }
    "dinner" { gives(hp = 1) }
    "meat" { gives(attackRoll = 1) }
    "synthoil" { gives(attackRoll = 1) }
    "steamy_sale" { gives(discount = 5) }
    "moms_coin_purse" { gives(lootStep = 1) }
    "moms_purse" { gives(lootStep = 1) }
    "polydactyly" { gives(lootPlays = 1, firstAttackAtk = 1) }
    "champion_belt" { gives(firstAttackAtk = 1, attacks = 1) }
    "theres_options" { gives(purchases = 1); showsTopTreasure = true }
    "trinity_shield" { silencesOthers = true }
    "empty_vessel" { gives(atk = 1) { hand(me).isEmpty() }; gives(attackRoll = 1) { cents(me) == 0 } }
    "ipecac" { gives(atk = 1); iRollAttack[6] { everyoneIsHurt(1, everyoneElse) } }
    "brimstone" { gives(atk = 1); iHurtAMonsterInCombat(anotherPlayer) { damage(it, 1) } }
    "belly_button" { gives(lootPlays = 1); whenHurt(may = "recharge your character", onlyIf = { character(me).isUsed }) { recharge(character(me)) } }
    "baby_haunt" { monstersHave(dc = 1, onMyTurn = true); iDie(anotherPlayer) { pass(self, to = it) } }
    "daddy_haunt" { changesDamage { it + 1 }; iDie(anotherPlayer) { pass(self, to = it) } }
    "dry_baby" { changesDamage { 1 } }
    "the_dead_cat" { startsWithCounters = 9; changesDamage { hit -> hit - minOf(hit, counters(self)).also { addCounters(self, -it) } } }
    "the_chest" { isSoulWhenDestroyed = true }
    "shadow" { takesPenalties = true }
    "bum_bo" {
        changesGain(isLast = true) { addCounters(self, it); 0 }
        gives(firstAttackRoll = 2) { counters(self) >= 1 }
        gives(atk = 1) { counters(self) >= 10 }
        gives(attacks = ANY) { counters(self) >= 25 }
    }
}

private fun Deeds.whenSomethingHappens() {
    "charged_baby" { anyoneRolls[2](aUsedItem, may = "recharge an item") { recharge(it) } }
    "cheese_grater" { anyoneRolls[6] { reveal(chooseStock()) } }
    "dads_lost_coin" { anyoneWouldRoll[1](may = "have it rerolled") { rerollDie(coming as Waiting.Roll) } }
    "dead_bird" { anyoneRolls[3](may = "look at their hand and steal a card", onlyIf = { roller != me && hand(roller).isNotEmpty() }) { stealLoot(from = roller) } }
    "eye_of_greed" { anyoneRolls[5] { gain(3) } }
    "finger" { anyoneRolls[2](myItem.nonEternal and theRollersItem.nonEternal, may = "swap an item", onlyIf = { roller != me }) { (mine, theirs) -> swap(mine, theirs) } }
    "moms_box" { anyoneRolls[4](may = "loot 1, then discard 1") { loot(1); discard(1) } }
    "moms_razor" { anyoneRolls[6](may = "deal 1 damage to them", onlyIf = { !table[roller].isDead }) { damage(roller, 1) } }
    "sack_of_pennies" { taps { gain(1) }; anyoneRolls[1](may = "recharge this", onlyIf = { self?.isUsed == true }) { recharge(self) } }
    "spider_mod" { anyoneRolls[5](aMonster.notAttacked, may = "replace a monster") { replace(it) } }
    "tarot_cloth" { anyoneRolls[4](onlyIf = { roller != me }) { isGivenLootBy(roller) } }
    "the_d10" { anyoneRolls[3](aMonster.notAttacked, may = "put a new monster on one") { cover(it) } }
    "the_relic" { anyoneRolls[1] { loot(1) } }
    "sacred_heart" { iWouldRoll[1](may = "make it a 6") { setDie(coming as Waiting.Roll, 6) } }

    "cambion_conception" { whenHurt { addCounters(self, amount); if (counters(self) >= 6) { addCounters(self, -6); treasure() } } }
    "curse_of_the_tower" { whenHurt { roll() } then { if (it <= 3) everyoneIsHurt(1, everyoneElse) else damage(chooseMonster(), 1) } }
    "fanny_pack" { whenHurt { loot(1) } }
    "the_habit" { whenHurt(aUsedItem, may = "recharge an item", onlyIf = { character(me).timesHurt == 1 }) { recharge(it) } }
    "the_poop" { whenHurt { addCounters(self, 1) }; pays(removing(1)) { shield(me, points = 1) } }
    "greeds_gullet" { iDie { gain(8) } }
    "suicide_king" { iDie { loot(3) } }
    "guppys_collar" { wouldDie { roll() } then { if (it <= 3) { preventDeath(); if (isMyTurn) cutShort() } } }

    "bobs_brain" { iAttack { roll() } then { when (it) { in 1..2 -> damage(chooseMonster(), 1); in 3..4 -> damage(choosePlayer(), 1); else -> damage(me, 1) } } }
    "shiny_rock" { iUseAnItem { gain(1) } }
    "the_midas_touch" { anyMonsterDies { gain(3) } }
    "dark_bum" { myTurnStarts { roll() } then { when (it) { in 1..2 -> gain(3); in 3..4 -> loot(1); else -> damage(me, 1) } } }
    "monstros_tooth" { myTurnStarts { randomPlayer().let { destroy(choose(items(it).nonEternal, by = it, says = "Destroy which item?")) } } }
    "restock" { myTurnStarts { chooseAny(table.shop, "Discard which from the shop?").forEach(::putInDiscard) } }
    "edens_blessing" { myTurnEnds(onlyIf = { cents(me) == 0 }) { gain(6) } }
    "goat_head" { myTurnEnds(onlyIf = { hand(me).isNotEmpty() }) { loot(chooseAny(hand(me), "Discard which, to loot as many?").onEach { discard(it) }.size) } }
    "starter_deck" { myTurnEnds(onlyIf = { hand(me).size >= 8 }) { loot(2) } }
    "the_blue_map" { myTurnEnds { reorder(Stock.TREASURE, 4) } }
    "the_compass" { myTurnEnds { reorder(Stock.LOOT, 4) } }
    "the_map" { myTurnEnds { reorder(Stock.MONSTERS, 4) } }
    "the_polaroid" { myTurnEnds(onlyIf = { hand(me).isEmpty() }) { loot(2) } }
}

private fun Deeds.used() {
    "blank_card" { taps().onceThisTurn { iPlayANonTrinket { copyLoot() } } }
    "book_of_sin" { taps { roll() } then { when (it) { in 1..2 -> gain(1); in 3..4 -> loot(1); else -> boost(me, hp = 1) } } }
    "boomerang" { taps(anotherPlayer) { stealLootAtRandom(from = it) } }
    "box" { taps { if (destroy(self)) addLootPlays(ANY) } }
    "bum_friend" { taps { loot(1); putBack() } }
    "chaos" { taps { handsToTheLeft() } }
    "chaos_card" { taps(anyone, "Kill a player or monster") { if (destroy(self)) kill(it) }; taps(anItemOrSoul, "Destroy an item or soul") { if (destroy(self)) destroy(it) } }
    "compost" { taps { lasts(Lasting(cause, what = Stat.LOOT_FROM_DISCARD, isOnce = true, outlastsTurn = true)) } }
    "crystal_ball" { taps(aNumber).once { aRollCounts(onlyIf = { Target.OfNumber(number) == cause.aim }) { loot(3) } } }
    "decoy" { taps(anothersItem.nonEternal) { swap(self, it) } }
    "diplopia" { taps(anotherItem.nonEternal.passive) { copy(it, forTheTurn = true) } }
    "flush" {
        taps("The monsters go under") { sweepUnder(Stock.MONSTERS, monsters.filterNot { it.isAttacked }) }
        taps("The shop goes under") { sweepUnder(Stock.TREASURE, table.shop) }
    }
    "glass_cannon" { taps(anotherItem) { destroy(it); roll() } then { if (it <= 5) { destroy(self); loot(2) } else recharge(self) } }
    "godhead" { taps(aRoll, "Make it a 1") { setDie(it, 1) }; taps(aRoll, "Make it a 6") { setDie(it, 6) } }
    "guppys_head" { taps(anotherPlayer) { isGivenLootBy(it) } }
    "guppys_paw" { taps { if (payHealth(1)) choosePlayer()?.let { shield(it, points = 2) } } }
    "host_hat" { taps { shield(me, points = 1) }.then(anotherPlayer) { damage(it, 1) } }
    "jawbone" { taps(anotherPlayer) { stealCents(it, 3) } }
    "lucky_foot" { taps(aRollOutsideAFight) { turnDie(it, chooseNumber(1..2)) } }
    "mini_mush" { taps(aRoll) { turnDie(it, -chooseNumber(1..2)) } }
    "modeling_clay" { taps(anotherItem.nonEternal) { copy(it) } }
    "moms_bra" { taps(anyone).onceThisTurn { changesDamage { minOf(it, 1) } } }
    "moms_shovel" { startsUsed = true; taps { if (destroy(self)) steal(choose(others.flatMap(::souls), says = "Steal which soul?")) } }
    "monster_manual" { taps(aMonster) { mustAttack(it) } }
    "mr_boom" { taps(aMonster) { damage(it, 1) } }
    "mystery_sack" { taps { roll() } then { when (it) { in 1..2 -> loot(1); in 3..4 -> gain(4) } } }
    "no" { taps(aUse) { cancel(it) } }
    "pandoras_box" { taps { if (destroy(self)) roll() } then { when (it) { 1 -> gain(1); 2 -> gain(6); 3 -> kill(chooseMonster()?.target); 4 -> loot(3); 5 -> gain(9); 6 -> takeAsSoul() } } }
    "placebo" { usesOf = anotherItem.nonEternal.tapped }
    "potato_peeler" { taps { Stock.entries.forEach(::mill) } }
    "razor_blade" { taps(aPlayer) { damage(it, 1) } }
    "remote_detonator" { taps { destroy(vote(every(anItem), "Destroy which item?")) } }
    "sack_head" { taps { lookAtTop(chooseStock(), mayGoUnder = true) } }
    "spoon_bender" { taps(aRoll) { turnDie(it, 1) } }
    "tech_x" { taps("Add a counter") { addCounters(self, 1) }; pays(removing(3), anyone, "Kill a player or monster") { kill(it) } }
    "the_battery" { taps(aUsedItem.where { it.number != source }) { recharge(it) } }
    "the_d4" { taps { if (destroy(self)) choosePlayer()?.let { items(it).forEach(::reroll) } } }
    "the_d20" { taps(anItem) { reroll(it) } }
    "the_d100" { taps { roll() } then { when (it) { in 1..2 -> loot(it); in 3..4 -> gain(it); 5 -> boost(me, hp = 1); else -> boost(me, atk = 1) } } }
    "the_shovel" { taps(aDeadMonster) { fromDiscardToTop(it) } }
    "two_of_clubs" { taps(aPlayer).thisTurn { changesLoot { it * 2 } } }

    "battery_bum" { pays(cents(4), aUsedItem) { recharge(it) } }
    "contract_from_below" { pays(destroying(2), anothersItem.nonEternal) { steal(it) } }
    "donation_machine" { pays(givingAnItem) { gain(8) } }
    "golden_razor_blade" { pays(cents(5), anyone) { damage(it, 1) } }
    "pay_to_play" { pays(cents(10), anothersItem.nonEternal) { steal(it) } }
    "portable_slot_machine" { pays(cents(3)) { roll() } then { when (it) { in 1..2 -> loot(1); in 3..4 -> gain(4) } } }
    "smelter" { pays(discarding(1)) { gain(3) } }
}
