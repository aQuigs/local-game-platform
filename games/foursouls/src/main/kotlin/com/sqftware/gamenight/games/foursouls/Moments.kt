package com.sqftware.gamenight.games.foursouls

// When a card's abilities go off by themselves, as a card words it. "This" is the card itself, and "I" whoever has it.

val dies = Moment { (event as? Event.Died)?.who?.isSelf() == true }
val afterRewards = Moment { (event as? Event.Paid)?.who?.isSelf() == true }
val anotherMonsterDies = Moment { (event as? Event.Died)?.who.let { it is Target.OfThing && !it.isSelf() } }
val anyMonsterDies = Moment { (event as? Event.Died)?.who is Target.OfThing }
val anyPlayerDies = Moment { (event as? Event.Died)?.who is Target.OfPlayer }
val iDie = Moment { (event as? Event.Died)?.who == me.target }
val afterMyPenalty = Moment { (event as? Event.Paid)?.who == me.target }

val myTurnStarts = Moment { (event as? Event.TurnStarted)?.seat == me }
val myTurnEnds = Moment { (event as? Event.TurnEnded)?.seat == me }

val whenHurt = Moment { hurt?.who == me.target }
val thisIsHurt = Moment { hurt?.who?.isSelf() == true }
val thisIsHurtInCombat = Moment { hurt?.who?.isSelf() == true && hurt?.isCombat == true }
val thisHurts = Moment { hurt?.from == source && hurt?.who is Target.OfPlayer }
val thisHurtsInCombat = Moment { hurt?.from == source && hurt?.who is Target.OfPlayer && hurt?.isCombat == true }
val iHurtAMonsterInCombat = Moment { hurt?.run { isCombat && by == me && who is Target.OfThing } == true }

val arrives = Moment { (event as? Event.Arrived)?.thing == source && self?.at != Spot.Between }

/** As an event or curse does, from the monster deck. */
val turnsUp = Moment { (event as? Event.Arrived)?.thing == source && self?.at == Spot.Between }
val attacked = Moment { (event as? Event.Attacks)?.monster == source }
val iAttack = Moment { (event as? Event.DeclaredAttack)?.seat == me }
val iUseAnItem = Moment { (event as? Event.Used)?.seat == me }
val anyoneUsesAnItem = Moment { event is Event.Used }
val iPlayANonTrinket = Moment { (event as? Event.PlayedLoot)?.seat == me && playedLoot?.cause?.part != null }

/** A roll that counts as a number, by anyone, or in the fight with this very monster. */
val anyoneRolls = Rolls { rolled?.number == it }
val aRollCounts = Moment { rolled != null }
val attackerRolls = Rolls { rolled?.number == it && rolled?.fight == source }
val iRollAttack = Rolls { rolled?.number == it && rolled?.fight != null && rolled?.by == me }
val thisIsHurtOnRoll = Rolls { hurt?.who?.isSelf() == true && hurt?.roll == it }

val wouldDie = Moment { (coming as? Waiting.Dying)?.who == me.target }
val iWouldBeHurt = Moment { (coming as? Waiting.Hit)?.who == me.target }
val thisWouldBeHurt = Moment { (coming as? Waiting.Hit)?.who?.isSelf() == true }
val iWouldRoll = Rolls { number -> (coming as? Waiting.Roll)?.let { it.value == number && it.by == me } == true }
val anyoneWouldRoll = Rolls { (coming as? Waiting.Roll)?.value == it }
