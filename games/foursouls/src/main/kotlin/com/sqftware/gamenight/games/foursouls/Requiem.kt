package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.named

/** All of Requiem but its rooms. */
internal fun Deeds.requiem() {
    requiemCharacters()
    requiemLoot()
    requiemTreasure()
    requiemMonsters()
    requiemSouls()
}

private fun Deeds.requiemCharacters() {
    "the_baleful" { givesAsMany(Stat.ATTACK) { if (score(me) >= 3) 2 else score(me).coerceAtMost(1) } }
    "the_capricious" { taps(aShopItem, "Discard a shop item") { putInDiscard(it) } }

    "abyss" { taps(myItem.nonEternal) { if (destroy(it)) addCounters(self, 1) }; givesAsMany(Stat.ATTACK) { counters(self) / 2 } }
    "anima_sola" { taps { flip(self) }; isTurnedOver { loot(1) } }
    "the_revenant" {
        thisWouldDie {
            val by = attacker
            val card = self?.card ?: return@thisWouldDie
            preventDeath()
            if (by != null) {
                cancelAttack()
                card.rewards.forEach { reward -> loot(checkNotNull(reward.many) * table.rewardTimes, who = by) }
                addAttacks(1)
            }
            heal(self, ANY)
            flip(self)
        }
    }
    "bag_of_crafting" { pays(discarding(1), "Add a counter") { addCounters(self, 1) }; pays(removing(4), "Gain a treasure") { treasure() } }
    "berserk" { gives(attacks = 1); iKillAMonster { boost(me, hp = 1) } }
    "book_of_virtues" { iHurtInCombat { roll() } then { if (it >= 5) damage(choose(anyone), 1) }; iKillAMonster(anotherPlayer) { loot(1); loot(1, it) } }
    "ceremonial_blade" { taps { addLootPlays(1) }; myTurnEnds { loot(1); discard(1) }; iKillAMonster { loot(1) } }
    "classic_roller" { taps(aRoll) { rerollDie(it, picker = choose(table.around(it.by).drop(1).living, by = it.by, says = "Who picks the die that counts?")) }; myTurnEnds { recharge(self) } }
    "dead_weight" { unhurtBy = setOf(1); taps(aTrigger) { cancel(it) }; myTurnEnds { recharge(self) } }
    "flip" { afterMyPenalty { flip(character(me)); recharge(character(me)); discardHand(); loot(3) } }
    "gello" {
        taps(aMonster.attacked.where { health(it) > 0 }) {
            heal(it, ANY)
            damage(choose(aMonster.notAttacked), it.hurt)
            if (!isMyTurn) { cancelAttack(); addAttacks(1) }
        }
    }
    "glitch" { borrowsFromShop = true }
    "hemoptysis" {
        taps("Add a counter") { addCounters(self, 1) }
        pays(removing(1), aMonster, "Make its attack 1") { lasts(Lasting(cause, it.target, Stat.ATTACK_IS, 1, outlastsTurn = true)) }
        pays(removing(2), "Deal 1 damage to one or two") { chooseAny(every(anyone), "Deal 1 damage to which?", most = 2).asReversed().forEach { damage(it, 1) } }
    }
    "hypercoagulation" {
        givesAsMany(Stat.HEALTH) { counters(self) }
        myTurnStarts { addCounters(self, 1) }
        myTurnEnds { if (counters(self) >= 3) { addCounters(self, -counters(self)); loot(3) } }
    }
    "ibs" {
        pays(discarding(1), "Cancel your attack", onlyIf = { isMyTurn && every(anAttack).isNotEmpty() }) { cancelAttack() }
        pays(discarding(1), "Gain 3¢") { gain(3) }
        pays(discarding(2), aUseOrLoot, "Cancel a card or an ability") { cancel(it) }
    }
    "keepers_bargain" { gives(discount = 3); taps { val takers = others.filter { wants("Take 1¢", "Take 1¢, for ${me.named} to gain 1¢ more?", by = it) }; takers.forEach { gain(1, it) }; gain(1); gain(takers.size) } }
    "lemegeton" { taps { treasure(); lasts(Lasting(cause, isOnce = true, outlastsTurn = true)) }.lasting { myTurnEnds(myItem.nonEternal) { destroy(it) } } }
    "sibling_rivalry" { taps(aPlayer.where { it != whoeverTurnItIs }) { lasts(Lasting(cause, it.target, Stat.HELPS)) } }
    "soulbond" { losesNothingDying = true; iDie(anotherPlayer) { kill(it.target) } }
    "spindown_dice" { taps(anItem.nonEternal) { item -> if (destroy(item)) item.at.seat?.let { stealsFromShop(it, mustSteal = false) } }; myTurnEnds { roll() } then { if (it >= 4) recharge(self) } }
    "sumptorium" { whenHurt { addCounters(self, 1) }; pays(removing(2), aMonster) { boost(it, dc = -1) } }
}

private fun Deeds.requiemLoot() {
    "a_lucky_penny" { plays { gain(1); lasts(Lasting(cause, what = Stat.REWARDS)) } }
    "ace_of_diamonds" { plays { gain(table.slots.getValue(Stock.MONSTERS) + hand(me).size) } }
    "algiz" { plays(aPlayer) { items(it).forEach { item -> lasts(Lasting(cause, item.target, Stat.ETERNAL)) } } }
    "bag_lunch" { gives(hp = 1) { counters(self) > 0 }; wouldBeDestroyed = { thing -> (counters(thing) == 0).also { if (it) addCounters(thing, 1) } } }
    "berkano" { plays(anItem) { item -> if (destroy(item)) item.at.seat?.let { stealsFromShop(it) } } }
    "black_heart" { plays(aPlayer) { shield(it, points = 1); lasts(Lasting(cause, it.target)) }.lasting { theyDie { everyoneIsHurt(2, everyoneElse - them, by = me) } } }
    "broken_remote" { iUseAnItem(aRoomOrMonster.notAttacked, may = "put a room or monster into discard") { putInDiscard(it) } }
    "callus" { changesDamage { if (hurt?.isCombat == true) it else 0 } }
    "dads_note" { plays { chooseAny(every(aDeadMonster), "Bring which monsters back?", most = 3).forEach { putInASlot(it) } } }
    "emergency_contact" { plays(anAttack) { val monster = table.foe; cancelAttack(); sweepUnder(Stock.MONSTERS, listOfNotNull(monster)) } }
    "golden_trinket" { hasWhatGoldHas = true; iGetThis(myOtherItem.nonEternal) { gild(it) } }
    "hagalaz" { plays { reorder(chooseStock(aFoughtDeck), 5); choose(aRoomOrMonster.notAttacked)?.let(::putInDiscard) } }
    "key" { plays("Attack again") { addAttacks(1) }; plays(aFreeSlot, "Put out a new monster") { cover(it) } }
    "lucky_toe" { changesLoot { if (table.turn.phase == Phase.LOOT) it else it + 1 } }
    "magic_marker" { plays { changesANumber() } }
    "mega_bomb" { plays(anyone) { damage(it, 2) } }
    "pills_2_r" { plays { roll() } thenAnyway { when (it) { in 1..2 -> boost(me, atk = 1); in 3..4 -> boost(me, hp = 1); in 5..6 -> damage(me, 1) }; rollsAgain(it, times = 3) } }
    "pills_r" { plays { roll() } then { loot(3); putBack(if (it <= 2) 3 else if (it <= 4) 1 else 0) } }
    "rib_of_greed" { losesNothing = true }
    "sticky_nickel" { plays { roll() } then { if (it <= 3) goesToHandOf(toTheLeft(me)) else gain(5) } }
    "tick" { iKillAMonster(onlyIf = { isMyTurn }) { if (isFirstThisTurn()) { heal(me.target, 1); addAttacks(1) } } }
    "two_of_spades" { plays(anotherPlayer) { loot(hand(it).size) } }
    "wishbone" { isDestroyed { treasure() } }
}

private fun Deeds.requiemTreasure() {
    "abel" { iHurtAMonsterInCombat { roll() } then { if (it >= 4) damage(choose(anyoneElse), 1) } }
    "alabaster_box" {
        myTurnStarts { addCounters(self, 1) }
        aCounterIsPutOnThis[2] { gain(10) }
        aCounterIsPutOnThis[4] { loot(4) }
        aCounterIsPutOnThis[6] { treasure(2) }
    }
    "auction_gavel" { taps(aShopItem) { auctions(it) } }
    "backstabber" { attacksPlayers = AttacksPlayers(3) { score(it) > score(me) }; iKillAPlayer { loot(1) } }
    "ball_of_bandages" { unhurtBy = setOf(3) }
    "battery_pack" { myTurnEnds { addCounters(self, 1) }; pays(removing(2), aPlayer) { items(it).forEach(::recharge) } }
    "birthright" { taps(myItem.where { it.isEternal }, onlyIf = asAnItem) { copy(it) } }
    "blood_puppy" {
        anyPlayerDies { levelUp() }
        gives(atk = 1) { levels >= 4 }
        myTurnStarts(anyone, onlyIf = { levels >= 8 }) { damage(it, 1) }
        myTurnStarts(onlyIf = { levels >= 10 }) { roll() } then { if (it <= 3) kill(me.target) }
    }
    "bobby_bomb" { iGetThis { takesFromLoot(10) { "Bomb" in it.name } }; myTurnStarts { takesFromDiscard { "Bomb" in it.name } } }
    "moms_bottle_of_pills" { iGetThis { takesFromLoot(10) { it.name == "Pills!" } }; myTurnStarts { takesFromDiscard { it.name == "Pills!" } } }
    "book_of_the_dead" { taps(aDeadMonster) { putInASlot(it) } }
    "car_battery" { staysUsed = true; taps { chooseAny(every(aUsedItem.where { it.number != source }), "Recharge which items?", most = 3).forEach(::recharge) }; pays(cents(7), "Recharge this", onlyIf = { self?.isUsed == true }) { recharge(self) } }
    "chocolate_milk" {
        gives(atk = 1) { counters(self) == 2 }
        myTurnStarts { addCounters(self, 1); if (counters(self) >= 3) { addCounters(self, -counters(self)); damage(choose(anyone), 1) } }
    }
    "consolation_prize" { myTurnStarts { loot(mostSouls - score(me)) } }
    "cursed_soul" { myTurnStarts { damage(me, 1); addCounters(self, 1); if (counters(self) >= 6) becomeSoul(self, losesAbilities = true) }; myTurnEnds(anotherPlayer) { pass(self, to = it) } }
    "damocles" { changesTreasure { it + 1 }; iDie { destroy(self) } }
    "eternal_d6" { taps("Add a counter") { addCounters(self, 1) }; pays(removing(2), "Make each 2 and 3 a 1") { lasts(Lasting(cause, what = Stat.LOW_ROLLS)) } }
    "experimental_treatment" { pays(destroyingThis) { roll() } then { when (it) { 1 -> kill(me.target); 2 -> loot(3); 3 -> gain(9); 4 -> treasure(); 5 -> treasure(2); else -> takeAsSoul() } } }
    "fetal_haunt" { myTurnEnds(anotherPlayer) { to -> choose(hand(me), says = "Give which card?")?.let { giveLoot(it, from = me, to = to) } }; iDie(anotherPlayer) { pass(self, to = it) } }
    "fire_mind" { hitsFor = { attack, roll -> if (roll == 6) attack * 2 else attack }; changesDamage { if (hurt?.isCombat == true && hurt?.roll == 1) it * 2 else it } }
    "friendly_ball" {
        taps(aMonster.notAttacked, "Catch a monster", onlyIf = { self != null && kept == null }) { monster -> self?.takeIf { kept == null }?.let { ball -> table = table.without(monster.number).placed(monster.copy, Spot.Under(ball.number)).second } }
        taps(aFreeSlot, "Let it out", onlyIf = { kept != null }) { slot -> kept?.let { monster -> table = table.without(monster.number); putInASlot(monster.copy, slot)?.let { addAttacks(1); mustAttack(listOf(it)) } } }
    }
    "friendly_sack" { taps(anotherPlayer) { sharesLoot(3, with = it) } }
    "gnawed_leaf" { changesDamage { if (isMyTurn) it else 0 }; anotherPlaysLoot(onlyIf = { playedLoot?.let { isAimedAtMine(it) } == true }) { playedLoot?.let { if (isFirstThisTurn() && wants("Cancel it", "Cancel ${it.cause.copy?.card?.name}?")) cancel(it) } } }
    "hallowed_ground" { anyoneRolls[2] { addCounters(self, 1) }; pays(removing(3), onlyIf = { discard(Stock.LOOT).isNotEmpty() }) { val top = discard(Stock.LOOT).lastOrNull(); takesFromDiscard { it == top?.card } } }
    "halo_of_flies" { unhurtBy = setOf(1, 6) }
    "hand_me_downs" { taps { others.forEach { if (wants("Loot 1", "Loot 1, to give ${me.named} a card?", by = it)) { loot(1, it); isGivenLootBy(it) } } } }
    "handicapped_placard" { monstersHaveAsMany(Stat.DICE) { score(me) - mostSouls } }
    "jar_of_flies" { anyMonsterDies { addCounters(self, 1) }; taps(removingAny) { if (cause.fixed.first() >= 3) damage(chooseMonster(), 1) else loot(1) } }
    "judas_shadow" { iDie { addCounters(self, 2) }; isDestroyed { val many = (event as Event.Destroyed).counters; gain(many); loot(many) } }
    "keepers_box" { arrives { moreSlots(Stock.TREASURE, 2) }; anotherBuysFromTheShop { gain(2); loot(1) } }
    "keepers_penny" { iGetThis { gain(9) }; taps(anotherPlayer, onlyIf = asAnItem) { addCounters(self, 1); gain(counters(self)); pass(self, to = it) } }
    "keepers_sack" { iGetThis { gain(14) }; pays(cents(4), anotherPlayer) { pass(self, to = it) }; myTurnEnds { val had = hand(me).size; discard(1); if (hand(me).size == had) damage(me, 2) } }
    "lil_chest" { iKillAMonster { roll() } then { when (it) { in 1..2 -> gain(2); in 3..4 -> { loot(2); putBack() }; else -> items(me).forEach(::recharge) } } }
    "lodestone" { anyoneRolls[3](aMonster) { boost(it, dc = -1) } }
    "lunch" { gives(hp = 1) }
    "magic_skin" { taps(anotherPlayer, onlyIf = asAnItem) { treasure(); addCounters(self, 1); pass(self, to = it) }; myTurnStarts { roll() } then { if (it < counters(self)) items(me).forEach { item -> destroy(item) } } }
    "mama_mega" { destroysItself { everyoneIsHurt(3, by = me); monstersAreHurt(3) } }
    "marbles" { taps(aCardWithCounters) { changesCounters(it) } }
    "member_card" { gives(discount = 4); taps { reorder(Stock.TREASURE, 3); choose(aShopItem)?.let(::putInDiscard) } }
    "pageant_boy" { pays(destroyingThis) { roll() } then { gain(4 * it) } }
    "playdough_cookie" { myTurnStarts { mayChoose(every(anItem.nonEternal), "Change the counters of which item?", not = Target.OfWord("Gain 1¢"))?.let { changesCounters(it, isAnyKind = false) } ?: gain(1) } }
    "punching_bag" { gives(hp = 2) }
    "r_key" { startsUsed = true; destroysItself { table.around(me).flatMap(::souls).forEach { destroy(it) }; everyone { discardHand(it); loot(3, it) } } }
    "red_key" { taps(onlyIf = { !isAttacking }) { putsOutOneOf(chooseStock(aFoughtDeck), 3) } }
    "rock_bottom" { iGetThis { addCounters(self, hand(me).size) }; myTurnEnds(onlyIf = { hand(me).size < counters(self) }) { loot(2) } }
    "sacrificial_dagger" { anyoneRolls[1] { addCounters(self, 1) }; pays(removing(3), anyone) { damage(it, 1) } }
    "spelunker_hat" { myTurnStarts(aDeck, may = "look at the top 3 cards of a deck") { reorder(it, 3) } }
    "the_clicker" { destroysItself { table.outside.distinct().map(::Copy).let { choose(it, says = "Who will you be?", cards = it) }?.let { becomes(it.card) } } }
    "the_jar" { pays(cents(4), anyone) { shield(it, points = 1) } }
    "trick_penny" { gives(discount = 1); givesAsMany(Stat.USE_DISCOUNT) { 1 }; iBuy { gain(1) }; myTurnEnds { gain(1) } }
    "ultra_flesh_kid" { anyoneDies { addCounters(self, 1) }; myTurnEnds { if (counters(self) >= 12) becomeSoul(self, losesAbilities = true) } }
    "undefined" { taps(aShopItem, onlyIf = asAnItem) { copy(it, until = Until.THEIR_TURN); recharge(self) }; myTurnStarts(aShopItem, may = "put a shop item into discard") { putInDiscard(it) } }
    "x_ray_vision" { taps(aPlayer and aDeck) { (who, stock) -> look(hand(who), "Their hand"); reveal(stock, isShownToAll = false) }; myTurnEnds { recharge(self) } }
}

private fun Deeds.requiemMonsters() {
    "baby_plum" { thisIsHurt { roll() } then { damage(if (it <= 2) me else if (it <= 4) toTheLeft(me) else toTheRight(me), 1) } }
    "brownie" { thisIsHurt { boost(self, dc = -1) } }
    "charmed_bony" { afterRewards(anotherPlayer) { gain(5, it) }; attackerRolls[6](aPlayer) { damage(it, 1, by = me) } }
    "charmed_clotty" { afterRewards(anotherPlayer) { loot(1, it) } }
    "charmed_dip" { afterRewards(anotherPlayer) { recharge(choose(items(it).filter { item -> item.isUsed && item.isTapped }, by = it, says = "Recharge which item?")) } }
    "charmed_fat_bat" { afterRewards(anotherPlayer) { treasure(who = it) } }
    "charmed_fatty" { afterRewards(anotherPlayer) { loot(2, it) }; thisHurts { discard(1, who = victim) } }
    "charmed_globin" { afterRewards(anotherPlayer) { loot(3, it) }; attackerMisses { heal(self, 1) } }
    "charmed_greedling" { afterRewards(anotherPlayer) { gain(10, it) } }
    "charmed_keeper" { afterRewards(anotherPlayer) { roll(by = it) } then { gain(it) }; thisHurtsInCombat { lose(2, who = victim) } }
    "charmed_monstro" { givesSoulAway = true }
    "clog" { dies { handsToTheLeft() } }
    "corny" { dies { damage(randomPlayer(others), 2) } }
    "cursed_dople" { thisIsHurt { everyoneIsHurt(1, everyoneElse) } }
    "cursed_lil_haunt" { doublesDice = true }
    "cursed_mulliboom" { anyMonsterDies { damage(randomPlayer(), 3) } }
    "cursed_mulligan" { anyMonsterDies { moreSlots(Stock.MONSTERS, 1) } }
    "dogma" { attacked { monsters.filter { it.number != source }.forEach(::putInDiscard) }; dies { bringsIn("the_harbingers") } }
    "gutted_fatty" { dies { moreSlots(Stock.MONSTERS, 1); addAttacks(1, must = true) } }
    "holy_brain" { anyoneRolls[3] { monsters.forEach { boost(it.target, dc = -1) } } }
    "holy_greedling" { anyMonsterDies { gain(3) } }
    "holy_portal" { anyMonsterDies { addAttacks(1) } }
    "holy_psy_horf" { aTurnEnds { loot(1) } }
    "hornfel" { thisWouldHurtInCombat { prevent(); damage(randomPlayer(), 1) } }
    "mega_satan" { attacksPlayers = AttacksPlayers(4) { true }; aTurnEnds { if (!table[me].isDead && everyoneElse.all { table[it].isDead }) wins(me) } }
    "mother" { thisIsHurt { boost(self, dc = 1) }; dies { moreSlots(Stock.MONSTERS, 2) } }
    "mushroom" { thisHurtsInCombat { everyoneIsHurt(1, everyoneElse) } }
    "null" { isUnhurtEveryOtherTime = true }
    "peeping_fatty" { dies { reorder(Stock.LOOT, 5) } }
    "rag_mega" { attacked { everyoneElse.forEach { discard(1, who = it) } }; dies { chooseAny(everyoneElse.living, "Kill whom?", most = 3).asReversed().forEach { kill(it.target, by = me) } } }
    "red_ghost" { thisIsHurt(anotherPlayer) { damage(it, 1) } }
    "sisters_vis" { attacked(anotherPlayer) { joinsAttack(it); lasts(Lasting(cause)) }.lasting { dies { treasure(who = them) } } }
    "the_beast" { attackedOrTurnedOver { roll() } then { rolled -> nextRolls(rolled)?.let { all -> table.around(toTheLeft(me)).filterIndexed { index, _ -> all[index] == all.min() }.asReversed().forEach { kill(it.target) } } } }
    "the_harbingers" {
        mustBeAttacked = true
        thisWouldDie {
            preventDeath()
            addCounters(self, 1)
            treasure()
            if (attacker != null) cancelAttack()
            heal(self, ANY)
            if (counters(self) >= 4) flip(self)
        }
    }
    "the_rainmaker" { anyoneRolls[1] { loot(1, who = roller) }; dies { findCurse() } }
    "the_scourge" { thisWouldBeHurt { if (vote(listOf("Whip", "Whiff"), "Whip or whiff?", who = table.around(me).living) == "Whip") { prevent(); everyoneIsHurt(1, everyoneElse) } else loot(1) } }
    "the_siren" { attacksPlayers = AttacksPlayers(4) { true } }
    "turdlings" { unhurtBy = setOf(1, 3, 4, 5, 6); attackerHasRolled(onlyIf = { table.turn.rolls.count { it.fight != null && it.by == whoeverTurnItIs } == 2 }) { endAttackAfterDamage() } }
    "ultra_greed" { isFoughtByAll = true; paysItsKiller = true }
    "whipper" { aPlayerAttacks { roll() } then { if (it <= 2) damage(me, 1) } }

    "betrayal" { turnsUp(anotherPlayer) { roll() } then { when (it) { in 1..2 -> stealCents(them, 5); in 3..4 -> stealLootAtRandom(them); 5 -> steal(choose(items(them).nonEternal, says = "Steal which item?")); else -> steal(choose(souls(them), says = "Steal which soul?")) } } }
    "double_treasure" { turnsUp(anotherPlayer) { treasure(); treasure(who = it) } }
    "dressing_table" { turnsUp { chooseAny(items(me).nonEternal, "Reroll which items?").forEach { reroll(it) } } }
    "golden_troll_bomb" { turnsUp(aPlayer) { damage(it, 2); putSelfInDeck(Stock.MONSTERS, under = 4) } }
    "lust_for_blood" {
        turnsUp(aLivingPlayer) {
            addAttacks(1, must = true)
            mustAttack(listOf(character(it)))
            lasts(Lasting(cause, it.target, Stat.ATTACKED_AT, 4))
            lasts(Lasting(cause, it.target, Stat.GIVES_ITEM))
        }
    }
    "mothers_shadow" { turnsUp { val most = table.around(me).maxOf { items(it).size }; table.around(me).filter { items(it).size == most }.asReversed().forEach { kill(it.target) }; putSelfInDeck(Stock.MONSTERS, under = 6) } }
    "overflow" { turnsUp { roll() } then { if (it <= 2) skipNextTurn(); nextRolls(it) } }
    "pitfall" { turnsUp { cutShort() } }
    "tnt_barrel" { turnsUp(anyone) { roll() } then { if (it <= 4) { damage(cause.aim, 2); damage(me, 2) } else damage(cause.aim, 4) } }

    "curse_of_empathy" { anyMonsterDies { discard(1); lose(1) } }
    "curse_of_the_hollow" { myTurnEnds { discard(score(me)); lose(score(me)) } }
    "curse_of_the_hunted" { monstersHave(atk = 1, onMyTurn = true) }
    "curse_of_the_soulless" { gainsNoSouls = true; wouldBeDestroyed = { curse -> table.holder(curse).let { from -> pass(curse, to = checkNotNull(choose(table.around(from).drop(1), by = from, says = "Give ${curse.card.name} to whom?"))) }; true } }
}

private fun Deeds.requiemSouls() {
    "soul_of_envy" { reaches = { table.around(me).any { score(it) >= 3 } }; isReached(whoeverHasFewest { score(it) }) { wonBy(it) } }
    "soul_of_sloth" { reaches = { table.around(me).any { items(it).size >= 4 } }; isReached(whoeverHasFewest { items(it).size }) { wonBy(it) } }
    "soul_of_lust" { anyMonsterDies(onlyIf = { killer != null }) { countsToSix() } }
    "soul_of_pride" { aPlayerGainsATreasure { countsToSix() } }
    "soul_of_wrath" { anyPlayerDies { countsToSix() } }
}

/** One more counter on this bonus soul, the sixth of which has whoever's turn it is win it. */
private fun Doing.countsToSix() {
    addCounters(self, 1)
    if (counters(self) >= 6) wonBy(whoeverTurnItIs)
}
