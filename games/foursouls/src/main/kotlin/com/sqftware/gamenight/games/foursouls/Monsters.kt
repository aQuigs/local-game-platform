package com.sqftware.gamenight.games.foursouls

/** What monsters, events and curses do besides what is in their boxes. */
internal fun Deeds.monsters() {
    "big_spider" { dies { addDeckAttack() } }
    "black_bony" { dies { damage(killer, 1) } }
    "boom_fly" { dies { everyoneIsHurt(1) } }
    "carrion_queen" { unhurtBy = setOf(4, 5) }
    "chub" { attackerRolls[1] { heal(self, 2) } }
    "conquest" { dies { addAttacks(1, must = true) } }
    "cursed_fatty" { anyoneRolls[5] { discard(1, who = roller) } }
    "cursed_gaper" { anyoneRolls[4] { monsters.forEach { boost(it.target, atk = 1) } } }
    "cursed_horf" { anyoneRolls[2] { damage(roller, 2) } }
    "cursed_keeper_head" { anyoneRolls[1] { lose(2, who = roller) } }
    "cursed_moms_hand" { anyoneRolls[6](onlyIf = { roller == whoeverTurnItIs }) { cutShort() } }
    "cursed_psy_horf" { anyoneUsesAnItem { damage(user, 1) } }
    "daddy_long_legs" { attackerRolls[1] { monsters.forEach { boost(it.target, dc = 1) } } }
    "dank_globin" { dies(aPlayer) { discard(2, who = it) } }
    "dark_one" { thisIsHurt { boost(self, atk = 1) } }
    "death" { dies(aPlayer) { kill(it.target) } }
    "delirium" { otherMonstersHave(dc = 1); dies { putSelfInDeck(Stock.MONSTERS, under = 5) } }
    "dinga" { doublesRewardsOn = 6 }
    "dople" { thisIsHurt { damage(toTheRight(me).target, amount, like = hurt) } }
    "envy" { dies { addAttacks(1, must = true) } }
    "evil_twin" { thisIsHurt { damage(toTheLeft(me).target, amount, like = hurt) } }
    "famine" { dies { skipNextTurn() } }
    "gemini" { thisHas(atk = 1) { health(self) == 1 } }
    "gluttony" { thisIsHurtOnRoll[6] { damage(toTheLeft(me), 1) } }
    "greed" { thisHurtsInCombat { everyone { lose(4, it) } } }
    "greedling" { dies(aPlayer) { lose(7, who = it) } }
    "gurdy_jr" { anyoneUsesAnItem(onlyIf = { user == attacker }) { damage(attacker, 1) } }
    "hanger" { dies { moreSlots(Stock.TREASURE, 1) } }
    "holy_dinga" { anyoneRolls[6] { heal(roller.target, 1) } }
    "holy_dip" { anyoneRolls[1] { gain(1, who = roller) } }
    "holy_keeper_head" { anyoneRolls[4] { gain(2, who = roller) } }
    "holy_moms_eye" { anyoneRolls[2](aUsedItem, may = "recharge an item", by = { roller }) { recharge(it) } }
    "holy_squirt" { anyoneRolls[5] { loot(1, who = roller) } }
    "hopper" { unhurtBy = setOf(6) }
    "horf" { hitsFor = { attack, roll -> if (roll == 2) attack + 1 else attack } }
    "keeper_head" { thisHurtsInCombat { lose(2, who = victim) } }
    "larry_jr" { thisHas(dc = 1) { health(self) <= 2 } }
    "leaper" { hitsFor = { attack, roll -> if (roll == 1) attack * 2 else attack } }
    "lust" { thisIsHurtInCombat { damage(attacker, 1) } }
    "mask_of_infamy" { thisHas(dc = 2) { health(self) == 1 } }
    "mega_fatty" { thisHurtsInCombat { heal(self, 1) } }
    "mom" { hitsFor = { attack, roll -> if (roll == 1) attack * 2 else attack }; dies { moreSlots(Stock.MONSTERS, 1) } }
    "moms_dead_hand" { dies(anothersItem.nonEternal, may = "steal an item") { steal(it) } }
    "moms_eye" { dies(aPlayer, may = "look at a hand") { look(hand(it), "Their hand") } }
    "moms_hand" { attackerRolls[6] { cutShort() } }
    "mulliboom" { dies(aPlayer) { damage(it, 3) } }
    "mulligan" { dies { moreSlots(Stock.MONSTERS, 1) } }
    "peep" { dies { findMonster("the_bloat") } }
    "pestilence" { dies(anyone and anyone) { (one, other) -> if (one == other) damage(one, 2) else listOf(other, one).forEach { damage(it, 1) } } }
    "pin" { unhurtBy = setOf(6) }
    "portal" { dies { addAttacks(1, must = true) } }
    "pride" { attacked(aPlayer) { discard(2, who = it) } }
    "psy_horf" { dies { items(me).forEach(::recharge) } }
    "rag_man" { afterRewards { roll() } then { if (it == 1 || it == 6) putSelfInDeck(Stock.MONSTERS, under = 0) } }
    "rage_creep" { thisHurts(onlyIf = { victim == whoeverTurnItIs }) { damage(toTheLeft(me).target, amount, like = hurt) } }
    "ring_of_flies" { attackerRolls[3](anotherPlayer) { stealLootAtRandom(from = it) } }
    "satan" { attackerRolls[6](aLivingPlayer) { kill(it.target) } }
    "scolex" { thisHurtsInCombat { discard(1, who = victim) } }
    "sloth" { dies { killer?.let { hand(it).forEach { card -> discard(card, it) } } } }
    "stoney" { isAttackable = false; monstersHave(dc = 1); anotherMonsterDies { kill(self?.target) } }
    "swarm_of_flies" { attackerRolls[5] { damage(attacker, 1) } }
    "the_bloat" { thisHurtsInCombat { everyoneIsHurt(1, everyoneElse) } }
    "the_duke_of_flies" { thisWouldBeHurt { roll() } then { if (it == 1) prevent() } }
    "the_haunt" { thisIsHurt(onlyIf = { (self?.timesHurt ?: 0) % 2 == 0 }) { boost(self, dc = 1) } }
    "the_lamb" { dies(anotherPlayer, may = "be given a soul") { pass(choose(souls(it), by = it, says = "Give which soul?"), to = me) } }
    "war" { thisIsHurt { boost(self, atk = 1) } }
    "wizoob" { dies(aPlayer) { destroy(choose(souls(it).nonEternal, by = it, says = "Destroy which soul?")) } }
    "wrath" { dies { roll() } then { everyoneIsHurt(if (it <= 3) 1 else 2) } }

    "ambush" { turnsUp { mustAttackDeck(times = 2) } }
    "chest" { turnsUp { roll() } then { gain(if (it <= 2) 1 else if (it <= 4) 3 else 6) } }
    "chest_2" { turnsUp { roll() } then { loot((it + 1) / 2) } }
    "cursed_chest" { turnsUp { roll() } then { when (it) { in 1..3 -> damage(me, 1); in 4..5 -> damage(me, 2); else -> findGuppyItem() } } }
    "dark_chest" { turnsUp { roll() } then { when (it) { in 1..2 -> loot(1); in 3..4 -> gain(3); else -> damage(me, 2) } } }
    "dark_chest_2" { turnsUp { roll() } then { when (it) { in 1..2 -> gain(1); in 3..4 -> loot(2); else -> damage(me, 2) } } }
    "devil_deal" {
        turnsUp(oneOf("Leave it", "Loot 2, take 1 damage", "Take 2 damage, find a guppy item")) {
            when (it) {
                "Loot 2, take 1 damage" -> { loot(2); damage(me, 1, then = null) }
                "Take 2 damage, find a guppy item" -> damage(me, 2)
            }
        } then { findGuppyItem() }
    }
    "gold_chest" { turnsUp { roll() } then { when (it) { in 1..2 -> treasure(); in 3..4 -> gain(5); else -> gain(7) } } }
    "gold_chest_2" { turnsUp { roll() } then { when (it) { in 1..2 -> treasure(); in 3..4 -> loot(1); else -> loot(2) } } }
    "greed_event" { turnsUp(whoeverHasMostCents) { lose(cents(it), who = it) } }
    "i_can_see_forever" { turnsUp { reorder(Stock.LOOT, 6); loot(1) } }
    "mega_troll_bomb" { turnsUp { everyoneIsHurt(2) } }
    "secret_room" { turnsUp { roll() } then { when (it) { 1 -> damage(me, 3); in 2..3 -> discard(2); in 4..5 -> gain(7); else -> treasure() } } }
    "shop_upgrade" { turnsUp { moreSlots(Stock.TREASURE, 2); addAttacks(1) } }
    "troll_bombs" { turnsUp { damage(me, 2) } }
    "we_need_to_go_deeper" { turnsUp { chooseAny(every(aDeadMonster), "Put which on the monster deck?").forEach(::fromDiscardToTop); addAttacks(1) } }
    "xl_floor" { turnsUp { moreSlots(Stock.MONSTERS, 1); addAttacks(1) } }

    "curse_of_amnesia" { myTurnEnds { discard(2) } }
    "curse_of_greed" { myTurnEnds { lose(4) } }
    "curse_of_loss" { iDie(mySoul) { destroy(it) } }
    "curse_of_pain" { myTurnStarts { damage(me, 1) } }
    "curse_of_the_blind" { monstersHave(dc = 1, onMyTurn = true) }
}
