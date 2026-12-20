package com.sqftware.gamenight.games.foursouls

internal fun Deeds.loot() {
    "a_penny" { plays { gain(1) } }
    "two_cents" { plays { gain(2) } }
    "three_cents" { plays { gain(3) } }
    "four_cents" { plays { gain(4) } }
    "a_nickel" { plays { gain(5) } }
    "a_dime" { plays { gain(10) } }
    "charged_penny" { plays { gain(1); recharge(choose(aUsedItem)) } }
    "a_sack" { plays { loot(3) } }
    "bomb" { plays(anyone) { damage(it, 1) } }
    "gold_bomb" { plays(anyone) { damage(it, 3) } }
    "butter_bean" { plays(aUseOrLoot) { cancel(it) } }
    "dice_shard" { plays(aRoll) { rerollDie(it) } }
    "lil_battery" { plays(aUsedItem) { recharge(it) } }
    "mega_battery" { plays(aPlayer) { items(it).forEach(::recharge) } }
    "soul_heart" { plays(aPlayer) { shield(it, points = 1) } }
    "dagaz" { plays(aCurse, "Destroy a curse") { destroy(it) }; plays(aPlayer, "Prevent 1 damage") { shield(it, points = 1) } }
    "ansuz" { plays { reorder(chooseStock(), 4) } }
    "ehwaz" { plays { monsters.filterNot { it.isAttacked }.forEach(::replace) } }
    "jera" { plays(fixes = { listOf(hand(me).size) }) { loot(cause.fixed.single()) } }
    "perthro" { plays(anItem) { reroll(it) } }
    "black_rune" { plays { roll() } then { when (it) { in 1..2 -> monstersAreHurt(1); in 3..4 -> choose(anItem)?.let { item -> reroll(item) }; else -> { discardHand(); loot(3) } } } }
    "blank_rune" {
        plays { roll() } then { rolled ->
            when (rolled) {
                1 -> everyone { gain(1, it) }
                2 -> everyone { loot(2, it) }
                3 -> everyoneIsHurt(3)
                4 -> everyone { gain(4, it) }
                5 -> everyone { loot(5, it) }
                else -> everyone { gain(6, it) }
            }
        }
    }

    "pills" { plays { roll() } then { when (it) { in 1..2 -> loot(1); in 3..4 -> loot(3); else -> discard(1) } } }
    "pills_2" { plays { roll() } then { when (it) { in 1..2 -> gain(4); in 3..4 -> gain(7); else -> lose(4) } } }
    "pills_3" { plays { roll() } then { when (it) { in 1..2 -> boost(me, atk = 1); in 3..4 -> boost(me, hp = 1); else -> damage(me, 1) } } }

    "pills_g2" { plays { roll() } then { if (it <= 2) items(me).forEach(::recharge) else lasts(Lasting(cause, me.target, Stat.FOUGHT_DICE, if (it <= 4) -1 else 2)) } }
    "pills_fsp2" { plays { roll() } then { if (it <= 2) choose(aLootCard)?.let(::cancel) else if (it <= 4) everyoneElse.forEach { other -> discard(1, who = other) } } }
    "pills_2_fsp2" { plays { roll() } then { when (it) { in 1..2 -> choose(myItem)?.let { item -> reroll(item) }; in 3..4 -> choose(anItem)?.let { item -> reroll(item) }; else -> items(me).forEach { item -> reroll(item) } } } }
    "pills_3_fsp2" { plays { roll() } then { when (it) { in 1..2 -> damage(choosePlayer(), 1); in 3..4 -> damage(chooseMonster(), 1); else -> damage(me, 1) } } }

    "credit_card" { plays { if (!table.turn.hasShopped) lasts(Lasting(cause, whoeverTurnItIs.target, Stat.DISCOUNT, ANY, isOnce = true)) } }
    "get_out_of_jail_card" { plays { lasts(Lasting(cause, what = Stat.SILENCE)) } }
    "gold_key" { plays { addDeckAttacks(ANY) } }
    "holy_card" { plays(aPlayer).onceThisTurn { theyWouldDie { preventDeathAndEndTurn() } } }
    "joker" { plays(anotherPlayer) { from -> mayChoose(hand(from), "Steal which card?", cards = hand(from))?.let { giveLoot(it, from, to = me) } } }
    "questionmark_card" { usesOf = anItem.tapped }
    "two_of_diamonds" { plays(aPlayer, fixes = { listOf(cents(it)) }) { gain(cause.fixed.single(), it) } }

    "o_the_fool" { plays { cutShort() } }
    "i_the_magician" { plays(aRoll) { setDie(it, chooseNumber(1..6)) } }
    "ii_the_high_priestess" { plays(anyone) { roll() } then { damage(cause.aim, it) } }
    "iii_the_empress" { plays(aPlayer) { boost(it, atk = 1, rolls = 1) } }
    "iv_the_emperor" { plays { keepOneOnTop(Stock.MONSTERS, 5) } }
    "v_the_hierophant" { plays(anyone) { shield(it, points = 2) } }
    "vi_the_lovers" { plays(aPlayer) { boost(it, hp = 2) } }
    "vii_the_chariot" { plays(aPlayer) { boost(it, atk = 1, hp = 1) } }
    "viii_justice" { plays(aPlayer, fixes = { listOf(hand(it).size - hand(me).size, cents(it) - cents(me)) }) { cause.fixed.let { (cards, cents) -> loot(cards); gain(cents) } } }
    "ix_the_hermit" { plays { keepOneOnTop(Stock.TREASURE, 5) } }
    "x_wheel_of_fortune" { plays { roll() } then { when (it) { 1 -> gain(1); 2 -> damage(me, 2); 3 -> loot(3); 4 -> lose(4); 5 -> gain(5); else -> treasure() } } }
    "xi_strength" { plays(aPlayer) { boost(it, atk = 1); if (it == whoeverTurnItIs) addAttacks(1) } }
    "xii_the_hanged_man" { plays { Stock.entries.forEach { lookAtTop(it, mayGoUnder = true) }; loot(2) } }
    "xiii_death" { plays(aPlayer) { kill(it.target) } }
    "xiv_temperance" { plays("1 damage for 4¢") { damage(me, 1); gain(4) }; plays("2 damage for 8¢") { damage(me, 2); gain(8) } }
    "xv_the_devil" { plays(myItem) { if (destroy(it)) steal(choose(every(anothersOrShopItem.nonEternal), says = "Steal which item?")) } }
    "xvi_the_tower" { plays { roll() } then { when (it) { in 1..2 -> everyoneIsHurt(1); in 3..4 -> monstersAreHurt(1, by = null); else -> everyoneIsHurt(2) } } }
    "xvii_the_stars" { plays { treasure() } }
    "xviii_the_moon" { plays { keepOneOnTop(Stock.LOOT, 5) } }
    "xix_the_sun" { plays { if (putSelfInDeck(Stock.LOOT, under = ANY) && isMyTurn) extraTurn() } }
    "xx_judgement" { plays(whoeverHasMostSouls) { losesSoul(it) } }
    "xxi_the_world" { plays { everyoneElse.forEach { look(hand(it), "Their hand") }; loot(2) } }

    "aaa_battery" { myTurnEnds { roll() } then { if (it >= 4) recharge(choose(aUsedItem)) } }
    "bloody_penny" { anyPlayerDies { loot(1) } }
    "broken_ankh" { wouldDie { roll() } then { if (it == 6) preventDeathAndEndTurn() } }
    "cancer" { gives(firstRoll = 1) }
    "cains_eye" { myTurnStarts { lookAtTop(Stock.LOOT, mayGoUnder = true) } }
    "golden_horseshoe" { myTurnStarts { lookAtTop(Stock.TREASURE, mayGoUnder = true) } }
    "purple_heart" { myTurnStarts { lookAtTop(Stock.MONSTERS, mayGoUnder = true) } }
    "counterfeit_penny" { changesGain { it + 1 } }
    "curved_horn" { gives(firstAttackAtk = 1) }
    "guppys_hairball" { iWouldBeHurt { roll() } then { if (it == 6) prevent(1) } }
    "lost_soul" { arrives { becomeSoul(self) } }
    "pink_eye" { whenHurt(onlyIf = { hurt?.roll == 1 }) { damage(hurt?.from?.let(table::thing), 1) } }
    // First, for what adds to a gain to add only to what comes of this
    "poker_chip" {
        changesGain(order = -1) { cents -> if (isMyTurn && isFirstThisTurn()) 0.also { table = table.happens(Event.KeptBack(source, cents)) } else cents }
        thisKeptBack { roll() } then { gain(if (it <= 3) 1 else 2 * (event as Event.KeptBack).cents) }
    }
    "swallowed_penny" { whenHurt { gain(1) } }
    "tape_worm" { iMiss(anotherPlayer) { damage(it, 1) } }
    "the_left_hand" { anotherPlayerDies(aUsedItem, may = "recharge an item") { recharge(it) } }
}
