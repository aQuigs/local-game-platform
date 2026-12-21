package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

/** What a room calls "you", or nobody, is whoever's turn it is. */
internal fun Deeds.rooms() {
    roomsThatAreSo()
    roomsThatGoOff()
    roomsToUse()
}

private fun Deeds.roomsThatAreSo() {
    "all_hallows_eve" { gainsNoSouls = true }
    "battle_royale" { fightsEveryone(3) }
    "battle_royale_2" { fightsEveryone(4) }
    "battle_royale_3" { fightsEveryone(5) }
    "black_champions" { monstersHave(atk = 1) }
    "red_champions" { monstersHave(hp = 1) }
    "white_champions" { monstersHave(dc = 1) }
    "blessing_of_gluttony" { gives(lootStep = 1) }
    "blessing_of_steam" { gives(discount = 5) }
    "blessing_of_the_sack" { doublesRewards = true }
    "blind_rage" { mustAttackDeck = true }
    "blood_lust_r" { mustAttack = true; iAttack(onlyIf = { table.turn.run { attacks + deckAttacks == 0 } }) { addAttacks(1, must = true) } }
    "equality" { sharesGains = true }
    "heavy_is_the_head" { rechargesOneItem = { seat -> items(seat).size == table.around(me).maxOf { items(it).size } } }
    "maggys_blessing" { playersHave(hp = 1) }
    "samsons_blessing" { playersHave(atk = 1) }
    "might_for_the_meek" { playersHave(atk = 1, attacks = 1) { score(it) == fewestSouls } }
    "pity_for_the_poor" { playersHave(discount = Table.PRICE) { score(it) == fewestSouls } }
    "shadow_of_famine" { allowsOneOfEach = true }
    "tax_for_the_mighty" { attackTax = { seat -> if (mostSouls > 0 && score(seat) == mostSouls) 2 else 0 } }
}

private fun Does.fightsEveryone(dice: Int) {
    attacksPlayers = AttacksPlayers(dice) { true }
    takesFromAttacked = true
}

private fun Deeds.roomsThatGoOff() {
    "angelic_intervention" { iAttackTheDeck(may = "cancel your attack") { cancelAttack() } }
    "blessing_of_greed" { myTurnStarts { gain(3) } }
    "blessing_of_the_inner_eye" { iAttack(may = "look at the top 3 monsters") { reorder(Stock.MONSTERS, 3) } }
    "blood_money" { anyPlayerDies { (table.around(me) - dead).forEach { gain(4, it) } } }
    "spoils_of_war" { anyPlayerDies { (table.around(me) - dead).forEach { loot(1, it) } } }
    "bum_bo_is_loose" { myTurnEnds { lose(2) } }
    "butter_fingers" { myTurnEnds { discard(1) } }
    "challenge_room" { anyMonsterDies { roll() } then { if (it >= 4) addAttacks(1, must = true) } }
    "conjoined_twin" { anyMonsterDies(aPlayer.where { it != killer }, onlyIf = { killer != null }, by = { checkNotNull(killer) }) { kill(it.target, by = me) } }
    "edens_blessing_r" { myTurnStarts(myItem.nonEternal, may = "reroll one of your items") { reroll(it) } }
    "floor_spikes" { anyoneRolls[1] { damage(roller, 1) } }
    "greed_looms" { myTurnEnds(onlyIf = { !table.turn.hasShopped }) { discardHand() } }
    "gus" { paysEveryone = true; attacked { nextRollsToHelp() } thenAnyway { if (it >= 4) joinsAttack(me); nextRollsToHelp() } }
    "haunted" { aPlayerGainsASoul { skipNextTurn(gainer) } }
    "i_am_error_r" {
        myTurnStarts { roll() } then {
            if (it in 1..2 || it == 6) choose(aMonster)?.let(::replace)
            if (it in 3..4 || it == 6) choose(every(myItem.nonEternal), says = "Reroll which item?")?.let { item -> reroll(item) }
            if (it >= 5) { discardHand(); loot(3) }
        }
    }
    "isaacs_blessing" { for (number in listOf(1, 6)) anyoneWouldRoll[number](may = "reroll it", by = { theRoll.by }) { rerollDie(theRoll) } }
    "laser_eye" { aPlayerLoots { damage(looter, 1) } }
    "planetarium" { myTurnStarts(may = "gain a treasure") { treasure() } }
    "red_vise" { myTurnEnds(onlyIf = { hand(me).size <= 1 }) { damage(me, 1) } }
    "shadow_of_war" { anyPlayerDies { destroy(choose(items(dead).nonEternal, by = dead, says = "You died: destroy which item, before the penalty?")) } }
    "spider_webs" { myTurnEnds { deactivate(character(me)) } }
    "splash_damage" { aPlayerHurtsAMonster { hurt?.by?.let { damage(toTheLeft(it), 1, by = it) } } }
    "static_shock" { anyoneUsesAnItem { damage(user, 1) } }
    "the_mirror" { myTurnStarts(may = "pay health down to 1, to gain a treasure for each monster that dies this turn") { payHealth(health(me) - 1); lasts(Lasting(cause)) }.lasting { anyMonsterDies { treasure() } } }
    "social_goals" {
        goals = Goals(needed = 4, 5 to aPlayerPlaysLoot, 3 to aPlayerKillsAMonster, 1 to aPlayerGives[GIFT], 3 to aPlayerBuys, 3 to anyoneRolls[6])
        gift = GIFT
        isReached { everyone { treasure(2, it) } }
    }

    diceRoom("dice_room_1") { items(me).forEach { reroll(it) } }
    diceRoom("dice_room_2") { everyone { drawsAnew(it) } }
    diceRoom("dice_room_3") { table.shop.forEach(::putInDiscard) }
    diceRoom("dice_room_4") { everyone { seat -> items(seat).forEach { reroll(it) } } }
    diceRoom("dice_room_5") { monsters.forEach(::putInDiscard) }
    diceRoom("dice_room_6") { every(anItem).forEach { reroll(it) }; everyone { drawsAnew(it) }; monsters.forEach(::putInDiscard) }
}

private const val GIFT = 6

/** One that does something as it comes into play, and is gone as the turn ends. */
private fun Deeds.diceRoom(id: String, effect: suspend Doing.() -> Unit) = id { arrives(effect = effect); myTurnEnds { leaves() } }

private fun Doing.drawsAnew(who: Seat) {
    discardHand(who)
    loot(3, who)
}

private fun Doing.leaves() {
    self?.let(::putInDiscard)
}

/** Each of the others in turn, until it would be whoever attacks again. */
private suspend fun Doing.nextRollsToHelp() {
    val next = table.around(me).drop(1).takeWhile { it != whoeverTurnItIs }.living.firstOrNull() ?: return
    roll(by = next, then = cause.next ?: cause)
}

private fun Deeds.roomsToUse() {
    "beggar" { pays(cents(3)) { roll() } then { when (it) { in 3..4 -> gain(2); 5 -> loot(2); 6 -> { treasure(); leaves() } } } }
    "blood_donation" { pays(bleeding(1)) { gain(3) } }
    "bomb_bum" { pays(discardingFor("bomb")) { roll() } thenAnyway { if (it in 1..4) damage(choose(anyone), 1, by = me) else if (it >= 5) damage(me, 1); rollsOn() } }
    "devil_beggar" { pays(bleeding(1)) { roll() } then { if (it <= 2) loot(2) else if (it <= 5) loot(1) else damage(me, 1) } }
    "eternal_chest" { pays(discarding(1)) { roll() } then { when (it) { 3 -> gain(4); in 4..5 -> gain(7); 6 -> { treasure(); loot(1) } } } }
    "fortune_teller" { pays(cents(3)) { roll() } then { when (it) { in 3..5 -> loot(it - 2); 6 -> { loot(6); leaves() } } } }
    "key_master" { pays(discardingFor("key")) { roll() } thenAnyway { if (it >= 5) treasure(); rollsOn() } }
    "restock_machine" { pays(cents(2), "Discard the shop") { table.shop.forEach(::putInDiscard) }; pays(cents(2), "Discard the monsters") { every(aMonster.notAttacked).forEach(::putInDiscard) } }
    "shell_game" { pays(cents(3)) { roll() } then { when (it) { 3 -> gain(1); 4 -> loot(1); 5 -> gain(5); 6 -> { treasure(); leaves() } } } }
    "slot_machine" { pays(cents(3)) { roll() } then { gain(listOf(0, 1, 2, 5, 7, 15)[it - 1]); if (it == 6) leaves() } }
}
