package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

// What a card may be aimed at, as a card words it

val aPlayer = Aim<Seat>("Which player?") { players }
val anotherPlayer = Aim<Seat>("Which player?") { others }
val aLivingPlayer = aPlayer.where { !table[it].isDead }
val anyone = Aim<Target>("Which player or monster?") { monsters.map { it.target } + players.map { it.target } }
val aMonster = Aim<Thing>("Which monster?") { monsters }

val anItem = Aim<Thing>("Which item?") { table.around(me).flatMap(::items) + table.shop }
val anotherItem = anItem.where { it.number != source }
val myItem = Aim<Thing>("Which of your items?") { items(me) }
val myOtherItem = myItem.where { it.number != source }
val anothersItem = Aim<Thing>("Whose item?") { table.around(me).drop(1).flatMap(::items) }
val anothersOrShopItem = Aim<Thing>("Which item?") { anothersItem.finds(this) + table.shop }
val aUsedItem = anItem.where { it.isUsed }

val Aim<Thing>.nonEternal get() = where { !it.isEternal }
val Aim<Thing>.passive get() = where { it.isPassive }
val Aim<Thing>.tapped get() = where { it.isTapped }
val Aim<Thing>.notAttacked get() = where { !it.isAttacked }

val mySoul = Aim<Thing>("Which soul?") { souls(me) }
val anItemOrSoul = Aim<Thing>("Which item or soul?") { anItem.finds(this) + table.around(me).flatMap(::souls) }
val aCurse = Aim<Thing>("Which curse?") { table.around(me).flatMap(table::things).filter { it.card.isCurse } }

val aRoll = Aim<Waiting.Roll>("Which roll?") { table.stack.filterIsInstance<Waiting.Roll>() }
val aRollOutsideAFight = aRoll.where { it.fight == null }
val aUse = Aim<Waiting>("Which ability?") { table.stack.filter { it is Waiting.Use } }
val aUseOrLoot = Aim<Waiting>("Which card or ability?") { table.stack.filter { it is Waiting.Use || it is Waiting.Loot } }

val aNumber = Aim<Int>("Which number?") { (1..6).toList() }
val aStock = Aim<Stock>("Which deck?") { Stock.entries }
val aDiscard = Aim<Copy>("Which card?") { Stock.entries.flatMap(::discard) }
val aDeadMonster = Aim<Copy>("Which monster?") { discard(Stock.MONSTERS).filter { !it.card.isEvent } }
