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
    "more_options" { gives(purchases = 1); myTurnStarts(may = "look at the top 2 treasures") { lookAtTop(Stock.TREASURE, many = 2) } }
    "skeleton_key" { gives(attacks = 98) }
    "polyphemus" { gives(atk = 2); monstersHave(dc = 1, onMyTurn = true) }
    "placenta" { gives(hp = 1); unhurtBy = setOf(4) }
    "infamy" { unhurtBy = setOf(1) }
    "lard" { gives(hp = 2); whenHurt { discard(1) } }
    "abaddon" { gives(atk = 3); whenHurt { kill(me.target) } }
    "champion_belt" { gives(firstAttackAtk = 1, attacks = 1) }
    "theres_options" { gives(purchases = 1); showsTopTreasure = true }
    "guppys_eye" { showsHands = true }
    "guppys_tail" { gives(lootStep = 1); myTurnEnds { discard(1) } }
    "moms_eye_shadow" { turnsAttacks = true }
    "trinity_shield" { silencesOthers = true }
    "empty_vessel" { gives(atk = 1) { hand(me).isEmpty() }; gives(attackRoll = 1) { cents(me) == 0 } }
    "ipecac" { gives(atk = 1); iRollAttack[6] { everyoneIsHurt(1, everyoneElse) } }
    "brimstone" { gives(atk = 1); iHurtAMonsterInCombat(anotherPlayer) { damage(it, 1) } }
    "moms_knife" { gives(atk = 1); iHurtAMonsterInCombat(onlyIf = { hurt?.roll == 6 }) { monstersAreHurt(1, but = hurt?.who) } }
    "soy_milk" { monstersHave(dc = 1, onMyTurn = true); iHurtAMonsterInCombat { monstersAreHurt(1, but = hurt?.who) } }
    "the_wiz" { monstersHave(dc = 1, onMyTurn = true); iHurtAMonsterInCombat(anyoneElse) { damage(it, 1) } }
    "cursed_eye" { hitsFor = { attack, roll -> if (roll == 6) attack + 3 else attack }; iRollAttack[1] { cutShort() } }
    "belly_button" { gives(lootPlays = 1); whenHurt(may = "recharge your character", onlyIf = { character(me).isUsed }) { recharge(character(me)) } }
    "baby_haunt" { monstersHave(dc = 1, onMyTurn = true); iDie(anotherPlayer) { pass(self, to = it) } }
    "daddy_haunt" { changesDamage { it + 1 }; iDie(anotherPlayer) { pass(self, to = it) } }
    "mama_haunt" { keepsCharacterUsed = true; iDie(anotherPlayer) { pass(self, to = it) } }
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
    "game_breaking_bug" { anyoneRolls[1](theRollersItem.nonEternal, may = "reroll an item") { reroll(it) } }
    "hourglass" { anyoneRolls[2](aReadyItem, may = "deactivate an item") { deactivate(it) } }
    "moms_box" { anyoneRolls[4](may = "loot 1, then discard 1") { loot(1); discard(1) } }
    "moms_razor" { anyoneRolls[6](may = "deal 1 damage to them", onlyIf = { !table[roller].isDead }) { damage(roller, 1) } }
    "sack_of_pennies" { taps { gain(1) }; anyoneRolls[1](may = "recharge this", onlyIf = { self?.isUsed == true }) { recharge(self) } }
    "spider_mod" { anyoneRolls[5](aMonster.notAttacked, may = "replace a monster") { replace(it) } }
    "tarot_cloth" { anyoneRolls[4](onlyIf = { roller != me }) { isGivenLootBy(roller) } }
    "the_d10" { anyoneRolls[3](aMonster.notAttacked, may = "put a new monster on one") { cover(it) } }
    "the_relic" { anyoneRolls[1] { loot(1) } }
    "the_missing_page" { anyoneWouldRoll[5](may = "have it rerolled") { rerollDie(coming as Waiting.Roll) } }
    "phd" {
        mineWouldCount(oneOf("Add 1", "Subtract 1"), may = "change your roll", onlyIf = { (coming as Waiting.Roll).run { fight == null && source !in turnedBy } }) {
            turnDieOnce(coming as Waiting.Roll, if (it == "Add 1") 1 else -1)
        }
    }
    "euthanasia" { iRollAttackAgain { kill(fought?.target) } }
    "rubber_cement" { iMiss { roll() } then { if (it <= 3) damage(choose(every(anyone), says = anyone.asks), 1) } }
    "telepathy_for_dummies" {
        myTurnStarts { roll() }.then { lasts(Lasting(cause.copy(fixed = listOf(it)), isOnce = true)) }.lasting { mineWouldCount(may = "make your roll a #") { setDie(coming as Waiting.Roll, cause.fixed.single()) } }
    }
    "sacred_heart" { iWouldRoll[1](may = "make it a 6") { setDie(coming as Waiting.Roll, 6) } }

    "cambion_conception" { whenHurt { addCounters(self, amount); if (counters(self) >= 6) { addCounters(self, -6); treasure() } } }
    "curse_of_the_tower" { whenHurt { roll() } then { if (it <= 3) everyoneIsHurt(1, everyoneElse) else damage(chooseMonster(), 1) } }
    "fanny_pack" { whenHurt { loot(1) } }
    "the_habit" { whenHurt(aUsedItem, may = "recharge an item", onlyIf = { character(me).timesHurt == 1 }) { recharge(it) } }
    "the_poop" { whenHurt { addCounters(self, 1) }; pays(removing(1)) { shield(me, points = 1) } }
    "greeds_gullet" { iDie { gain(8) } }
    "suicide_king" { iDie { loot(3) } }
    "guppys_collar" { wouldDie { roll() } then { if (it <= 3) { preventDeath(); if (isMyTurn) cutShort() } } }

    "1_up" { wouldDie(onlyIf = { isMyTurn }) { if (destroy(self)) { preventDeath(); heal(me.target, ANY); cancelAttack(); addAttacks(1) } } }

    "head_of_the_keeper" { iHurtSomeone { gain(1) }; iKill { gain(2) } }
    "magnet" { anotherGains { stealCents(from = gainer, 1) } }
    "daddy_long_legs_fsp2" { myTurnStarts(anyone) { damage(it, 1) } }
    "9_volt" { myTurnEnds { chooseAny(items(me).filter { it.isUsed && it.isTapped }, "Recharge which items?", most = 2).forEach(::recharge) } }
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
    "20_20" { taps(anAttackRoll) { turnDie(it, chooseNumber(1..2)) } }
    "black_candle" { taps { givesCurses(6) } }
    "blank_card" { taps().onceThisTurn { iPlayANonTrinket { copyLoot() } } }
    "book_of_sin" { taps { roll() } then { when (it) { in 1..2 -> gain(1); in 3..4 -> loot(1); else -> boost(me, hp = 1) } } }
    "boomerang" { taps(anotherPlayer) { stealLootAtRandom(from = it) } }
    "box" { taps { if (destroy(self)) addLootPlays(ANY) } }
    "bum_friend" { taps { loot(1); putBack() } }
    "chaos" { taps { handsToTheLeft() } }
    "chaos_card" { taps(anyone, "Kill a player or monster") { if (destroy(self)) kill(it) }; taps(anItemOrSoul, "Destroy an item or soul") { if (destroy(self)) destroy(it) } }
    "compost" { taps { lasts(Lasting(cause, what = Stat.LOOT_FROM_DISCARD, isOnce = true, outlastsTurn = true)) } }
    "crooked_penny" { taps(aPlayer) { roll() } then { if (it <= 3) gain(cents(them), them) else lose(cents(them), them) } }
    "crystal_ball" { taps(aNumber).once { aRollCounts(onlyIf = { Target.OfNumber(number) == cause.aim }) { loot(3) } } }
    "decoy" { taps(anothersItem.nonEternal, onlyIf = { self != null }) { swap(self, it) } }
    "diplopia" { taps(anotherItem.nonEternal.passive, onlyIf = { self != null }) { copy(it, forTheTurn = true) } }
    "distant_admiration" { taps(anotherPlayer) { isGivenLootBy(it)?.let { card -> mustPlay(card) } } }
    "divorce_papers" {
        taps(anotherPlayer, fixes = { listOf(cents(it) / 2, hand(it).size / 2) }) {
            if (destroy(self)) {
                val (cents, cards) = cause.fixed
                stealCents(from = it, cents)
                repeat(cards) { _ -> isGivenLootBy(it) }
                steal(choose(items(it).nonEternal, by = it, says = "Give which item?"))
            }
        }
    }
    "flush" {
        taps("The monsters go under") { sweepUnder(Stock.MONSTERS, monsters.filterNot { it.isAttacked }) }
        taps("The shop goes under") { sweepUnder(Stock.TREASURE, table.shop) }
    }
    "forget_me_now" { taps { if (destroy(self)) table.around(me).forEach { destroy(choose(souls(it).nonEternal, by = it, says = "Destroy which soul?")) } } }
    "fruitcake" { taps { roll() } then { when (it) { 1 -> loot(1); in 2..3 -> gain(1); else -> lookAtTop(chooseStock()) } }; anyoneRollsAgain { recharge(self) } }
    "glass_cannon" { taps(anotherItem) { destroy(it); roll() } then { if (it <= 5) { destroy(self); loot(2) } else recharge(self) } }
    "godhead" { taps(aRoll, "Make it a 1") { setDie(it, 1) }; taps(aRoll, "Make it a 6") { setDie(it, 6) } }
    "guppys_head" { taps(anotherPlayer) { isGivenLootBy(it) } }
    "guppys_paw" { taps { if (payHealth(1)) choosePlayer()?.let { shield(it, points = 2) } } }
    "head_of_krampus" { taps { roll() } then { if (it <= 3) everyoneIsHurt(1) else monstersAreHurt(1) } }
    "host_hat" { taps { shield(me, points = 1) }.then(anotherPlayer) { damage(it, 1) } }
    "i_cant_believe_its_not_butter_bean" { taps(aUseOrLootOnMine) { cancel(it) } }
    "jawbone" { taps(anotherPlayer) { stealCents(it, 3) } }
    "lemon_mishap" { taps().thisTurn { aRollCounts(onlyIf = { rolled?.fight != null && number <= 2 }) { monstersAreHurt(1) } } }
    "libra" { taps(aRoll) { setDie(it, 3) } }
    "library_card" { taps { addLootPlays(1) } }
    "lucky_foot" { taps(aRollOutsideAFight) { turnDie(it, chooseNumber(1..2)) } }
    "mini_mush" { taps(aRoll) { turnDie(it, -chooseNumber(1..2)) } }
    "modeling_clay" { taps(anotherItem.nonEternal, onlyIf = { self != null }) { copy(it) } }
    "moms_bra" { taps(anyone).onceThisTurn { changesDamage { minOf(it, 1) } } }
    "moms_shovel" { startsUsed = true; taps { if (destroy(self)) steal(choose(others.flatMap(::souls), says = "Steal which soul?")) } }
    "monster_manual" { taps(aMonster) { mustAttack(listOf(it)) } }
    "mr_boom" { taps(aMonster) { damage(it, 1) } }
    "mutant_spider" { taps { lasts(Lasting(cause, what = Stat.DICE_TO_PICK, more = 4, outlastsTurn = true)) } }
    "mystery_sack" { taps { roll() } then { when (it) { in 1..2 -> loot(1); in 3..4 -> gain(4) } } }
    "no" { taps(aUse) { cancel(it) } }
    "ouija_board" { taps { findEvent(4) } }
    "pandoras_box" { taps { if (destroy(self)) roll() } then { when (it) { 1 -> gain(1); 2 -> gain(6); 3 -> kill(chooseMonster()?.target); 4 -> loot(3); 5 -> gain(9); 6 -> takeAsSoul() } } }
    "placebo" { usesOf = anotherItem.nonEternal.tapped }
    "plan_c" { taps(aMonster) { if (destroy(self)) { kill(it.target); lasts(Lasting(cause)) } }.lasting { aTurnEnds { table.around().forEach { kill(it.target) } } } }
    "potato_peeler" { taps { Stock.entries.forEach(::mill) } }
    "rainbow_baby" {
        taps("Each player loots 1") { everyone { loot(1, it) } }
        taps("Each player gains 2¢") { everyone { gain(2, it) } }
        taps("Each player takes 1 damage") { everyoneIsHurt(1) }
    }
    "razor_blade" { taps(aPlayer) { damage(it, 1) } }
    "red_candle" { taps(aNumber).thisTurn { aRollCounts(anyone, onlyIf = { Target.OfNumber(number) == cause.aim }) { damage(it, 1) } } }
    "remote_detonator" { taps { destroy(vote(every(anItem), "Destroy which item?")) } }
    "sack_head" { taps { lookAtTop(chooseStock(), mayGoUnder = true) } }
    "smart_fly" { taps { lookAtTop(chooseStock(), mayDiscard = true) }; whenHurt(may = "recharge this", onlyIf = { self?.isUsed == true }) { recharge(self) } }
    "spoon_bender" { taps(aRoll) { turnDie(it, 1) } }
    "tech_x" { taps("Add a counter") { addCounters(self, 1) }; pays(removing(3), anyone, "Kill a player or monster") { kill(it) } }
    "the_battery" { taps(aUsedItem.where { it.number != source }) { recharge(it) } }
    "the_bible" {
        taps(aCurse, "Destroy a curse") { destroy(it) }
        taps("Cancel your attack", onlyIf = { isMyTurn && isAttacking }) { cancelAttack() }
        taps(aMonster.where { it.card.name in MOTHERS }, "Kill Mom!") { kill(it.target) }
    }
    "the_butter_bean" { taps { roll() } then { if (it == 6) recharge(self) } }
    "the_d4" { taps { if (destroy(self)) choosePlayer()?.let { items(it).forEach(::reroll) } } }
    "the_d20" { taps(anItem) { reroll(it) } }
    "the_d100" { taps { roll() } then { when (it) { in 1..2 -> loot(it); in 3..4 -> gain(it); 5 -> boost(me, hp = 1); else -> boost(me, atk = 1) } } }
    "the_shovel" { taps(aDeadMonster) { fromDiscardToTop(it) } }
    "two_of_clubs" { taps(aPlayer).thisTurn { changesLoot { it * 2 } } }

    "athame" { pays(discarding(1), aPlayer) { discard(2, who = it) } }
    "battery_bum" { pays(cents(4), aUsedItem) { recharge(it) } }
    "contract_from_below" { pays(destroying(2), anothersItem.nonEternal) { steal(it) } }
    "dads_key" { pays(discarding(1), aMonster.notAttacked) { cover(it) } }
    "donation_machine" { pays(givingAnItem) { gain(8) } }
    "golden_razor_blade" { pays(cents(5), anyone) { damage(it, 1) } }
    "pay_to_play" { pays(cents(10), anothersItem.nonEternal) { steal(it) } }
    "portable_slot_machine" { pays(cents(3)) { roll() } then { when (it) { in 1..2 -> loot(1); in 3..4 -> gain(4) } } }
    "smelter" { pays(discarding(1)) { gain(3) } }
    "succubus" { pays(cents(3)) { addLootPlays(2) } }
}

private val MOTHERS = setOf("Mom!", "Mom's Heart!", "It Lives!")
