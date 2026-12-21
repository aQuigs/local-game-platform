package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat

// What a card may be aimed at, as a card words it

val aPlayer = Aim<Seat>("Which player?") { players }
val anotherPlayer = Aim<Seat>("Which player?") { others }
val aLivingPlayer = aPlayer.where { !table[it].isDead }
val whoeverHasMostSouls = whoeverHasMost { table.score(it) }
val whoeverHasMostCents = whoeverHasMost { cents(it) }
val whoeverHasMostItems = whoeverHasMost { items(it).size }

/** Of everyone, the dead too: whoever has fewer is not who a card means. */
private fun whoeverHasMost(what: Scope.(Seat) -> Int) = Aim<Seat>("Which player?") { table.around(me).run { filter { what(it) == maxOf { seat -> what(seat) } } } }
fun whoeverHasFewest(what: Scope.(Seat) -> Int) = whoeverHasMost { -what(it) }

val anyone = Aim<Target>("Which player or monster?") { monsters.map { it.target } + players.map { it.target } }
val aMonster = Aim<Thing>("Which monster?") { monsters }

/** But for whatever was just hurt. */
val anyoneElse = anyone.where { it != hurt?.who }

val aShopItem = Aim<Thing>("Which item?") { table.shop }
val anItem = Aim<Thing>("Which item?") { table.around(me).flatMap(::items) + table.shop }
val anotherItem = anItem.where { it.number != source }
val myItem = Aim<Thing>("Which of your items?") { items(me) }
val myOtherItem = myItem.where { it.number != source }
val anothersItem = Aim<Thing>("Whose item?") { table.around(me).drop(1).flatMap(::items) }
val theRollersItem = Aim<Thing>("Which of theirs?") { items(roller) }
val anothersOrShopItem = Aim<Thing>("Which item?") { anothersItem.finds(this) + table.shop }
val aUsedItem = anItem.tapped.where { it.isUsed }
val aReadyItem = anItem.tapped.where { !it.isUsed }
val aUsedCharacter = Aim<Thing>("Whose character?") { players.map(::character).filter { it.isUsed } }
val aLooseMonsterOrShopItem = Aim<Thing>("Which card?") { aMonster.notAttacked.finds(this) + table.shop }

val Aim<Thing>.nonEternal get() = where { !it.isEternal }
val Aim<Thing>.passive get() = where { it.isPassive }
val Aim<Thing>.tapped get() = where { it.isTapped }
val Aim<Thing>.notAttacked get() = where { !it.isAttacked }
val Aim<Thing>.attacked get() = where { it.isAttacked }

/** One that a new monster may lie over, and one of [stock] that a new one may at any time. */
val aSlotToCover = aMonster.where { !it.card.isIndomitable }
fun aFreeSlotOf(stock: Stock) = Aim<Thing>("Which ${stock.word}?") { table.inSlots(stock).filter { !it.card.isIndomitable && !it.isAttacked } }
val aFreeSlot = aFreeSlotOf(Stock.MONSTERS)

/** One that may be put into discard. */
val aRoom = Aim<Thing>("Which room?") { table.rooms.filter { !it.isStuck } }
val aRoomOrMonster = Aim<Thing>("Which card?") { aRoom.finds(this) + monsters }

/** An attack on a monster, by whose it is. */
val anAttack = Aim<Seat>("Whose attack?") { listOf(whoeverTurnItIs).filter { table.foe?.target?.isMonster == true } }

val mySoul = Aim<Thing>("Which soul?") { souls(me) }
val anItemOrSoul = Aim<Thing>("Which item or soul?") { anItem.finds(this) + table.around(me).flatMap(::souls) }
val aCurse = Aim<Thing>("Which curse?") { table.around(me).flatMap(table::things).filter { it.card.isCurse } }

val aRoll = Aim<Waiting.Roll>("Which roll?") { table.stack.filterIsInstance<Waiting.Roll>() }
val aRollOutsideAFight = aRoll.where { it.fight == null }
val anAttackRoll = aRoll.where { it.fight != null }
val aUse = Aim<Waiting>("Which ability?") { table.stack.filter { it is Waiting.Use } }

/** What a monster or an item has going off that is not eternal. */
val aTrigger = Aim<Waiting>("Which ability?") {
    fun Cause.isOfAnItem() = part?.card?.run { kind == Kind.TREASURE || isTrinket } == true && source?.let(table::thing)?.isEternal != true

    // What has something else happen instead is no trigger
    table.stack.filter { it is Waiting.WentOff && it.cause.event !is Event.AboutTo && (it.cause.part?.card?.kind == Kind.MONSTER || it.cause.isOfAnItem()) }
}
val aLootCard = Aim<Waiting>("Which card?") { table.stack.filter { it is Waiting.Loot } }
val aUseOrLoot = Aim<Waiting>("Which card or ability?") { table.stack.filter { it is Waiting.Use || it is Waiting.Loot } }

/** One that is aimed at an item of mine, or at a roll of mine. */
val aUseOrLootOnMine = aUseOrLoot.where { waiting -> isAimedAtAny(waiting, items(me) + every(aRoll).filter { it.by == me }) }


/** Whether [waiting] is aimed at me, or at anything of mine. */
fun Scope.isAimedAtMine(waiting: Waiting): Boolean = isAimedAtAny(waiting, table.things(me) + souls(me) + table.stack.filter { it.by == me } + me)

private fun Scope.isAimedAtAny(waiting: Waiting, these: List<Any>): Boolean = waiting.cause.aim?.each.orEmpty().any { it in these.map(::target) }

/** Any card in play but one that is eternal, with counters of some kind. */
val aCardWithCounters = Aim<Thing>("Which card?") { table.inPlay.filter { !it.isPlayers && !it.isEternal && it.counters + it.gold + it.levels > 0 } }

val aDeck = Aim<Stock>("Which deck?") { table.piles.keys.toList() }
val aFoughtDeck = aDeck.where { it == Stock.MONSTERS || it == Stock.ROOMS }
val aNumber = Aim<Int>("Which number?") { Die.faces.toList() }
val topOfADiscard = Aim<Copy>("Which card?") { every(aDeck).mapNotNull { discard(it).lastOrNull() } }
val aDeadMonster = Aim<Copy>("Which monster?") { discard(Stock.MONSTERS).filter { !it.card.isEvent } }

/** Of what is to be done, one. */
fun oneOf(vararg words: String) = Aim<String>("Which one?") { words.toList() }
