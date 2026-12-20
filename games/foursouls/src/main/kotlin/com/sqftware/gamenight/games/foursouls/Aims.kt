package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat

// What a card may be aimed at, as a card words it

val aPlayer = Aim<Seat>("Which player?") { players }
val anotherPlayer = Aim<Seat>("Which player?") { others }
val aLivingPlayer = aPlayer.where { !table[it].isDead }
val whoeverHasMostSouls = aPlayer.where { seat -> table.score(seat) == players.maxOf(table::score) }
val whoeverHasMostCents = aPlayer.where { seat -> cents(seat) == players.maxOf(::cents) }
val anyone = Aim<Target>("Which player or monster?") { monsters.map { it.target } + players.map { it.target } }
val aMonster = Aim<Thing>("Which monster?") { monsters }

/** But for whatever was just hurt. */
val anyoneElse = anyone.where { it != hurt?.who }

val anItem = Aim<Thing>("Which item?") { table.around(me).flatMap(::items) + table.shop }
val anotherItem = anItem.where { it.number != source }
val myItem = Aim<Thing>("Which of your items?") { items(me) }
val myOtherItem = myItem.where { it.number != source }
val anothersItem = Aim<Thing>("Whose item?") { table.around(me).drop(1).flatMap(::items) }
val theRollersItem = Aim<Thing>("Which of theirs?") { items(roller) }
val anothersOrShopItem = Aim<Thing>("Which item?") { anothersItem.finds(this) + table.shop }
val aUsedItem = anItem.where { it.isUsed }
val aReadyItem = anItem.tapped.where { !it.isUsed }
val aUsedCharacter = Aim<Thing>("Whose character?") { players.map(::character).filter { it.isUsed } }
val aLooseMonsterOrShopItem = Aim<Thing>("Which card?") { aMonster.notAttacked.finds(this) + table.shop }

val Aim<Thing>.nonEternal get() = where { !it.isEternal }
val Aim<Thing>.passive get() = where { it.isPassive }
val Aim<Thing>.tapped get() = where { it.isTapped }
val Aim<Thing>.notAttacked get() = where { !it.isAttacked }

val mySoul = Aim<Thing>("Which soul?") { souls(me) }
val anItemOrSoul = Aim<Thing>("Which item or soul?") { anItem.finds(this) + table.around(me).flatMap(::souls) }
val aCurse = Aim<Thing>("Which curse?") { table.around(me).flatMap(table::things).filter { it.card.isCurse } }

val aRoll = Aim<Waiting.Roll>("Which roll?") { table.stack.filterIsInstance<Waiting.Roll>() }
val aRollOutsideAFight = aRoll.where { it.fight == null }
val anAttackRoll = aRoll.where { it.fight != null }
val aUse = Aim<Waiting>("Which ability?") { table.stack.filter { it is Waiting.Use } }
val aLootCard = Aim<Waiting>("Which card?") { table.stack.filter { it is Waiting.Loot } }
val aUseOrLoot = Aim<Waiting>("Which card or ability?") { table.stack.filter { it is Waiting.Use || it is Waiting.Loot } }

/** One that is aimed at an item of mine, or at a roll of mine. */
val aUseOrLootOnMine = aUseOrLoot.where { waiting -> listOf(waiting.cause.aim).flatMap { if (it is Target.OfBoth) listOf(it.one, it.other) else listOf(it) }.any { it in items(me).map(::target) + every(aRoll).filter { roll -> roll.by == me }.map(::target) } }

val aDeck = Aim<Stock>("Which deck?") { Stock.entries }
val aNumber = Aim<Int>("Which number?") { Die.faces.toList() }
val topOfADiscard = Aim<Copy>("Which card?") { Stock.entries.mapNotNull { discard(it).lastOrNull() } }
val aDeadMonster = Aim<Copy>("Which monster?") { discard(Stock.MONSTERS).filter { !it.card.isEvent } }

/** Of what is to be done, one. */
fun oneOf(vararg words: String) = Aim<String>("Which one?") { words.toList() }
