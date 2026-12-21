package com.sqftware.gamenight.games.foursouls

// When a card's abilities go off by themselves, as a card words it. "This" is the card itself, and "I" whoever has it.

val dies = Moment { died?.who?.isSelf() == true }
val diesOn = Rolls { died?.who?.isSelf() == true && died?.roll == it }
val afterRewards = Moment { (event as? Event.Paid)?.who?.isSelf() == true }
val anotherMonsterDies = Moment { died?.who.let { it?.isMonster == true && !it.isSelf() } }
val anyMonsterDies = Moment { died?.who?.isMonster == true }
val anyPlayerDies = Moment { died?.who is Target.OfPlayer }
val anotherPlayerDies = Moment { died?.who.let { it is Target.OfPlayer && it.seat != me } }
val anyoneDies = Moment { died?.run { who is Target.OfPlayer || who.isMonster } == true }
val iKill = Moment { died?.run { killer == me && who != me.target && (who is Target.OfPlayer || who.isMonster) } == true }
val iKillAMonster = Moment { died?.run { killer == me && who.isMonster } == true }
val iKillAPlayer = Moment { died?.run { killer == me && who is Target.OfPlayer } == true }
val iDie = Moment { died?.who == me.target }
val afterMyPenalty = Moment { (event as? Event.Paid)?.who == me.target }

val myTurnStarts = Moment { (event as? Event.TurnStarted)?.seat == me }
val myTurnEnds = Moment { (event as? Event.TurnEnded)?.seat == me }
val aTurnEnds = Moment { event is Event.TurnEnded }

val whenHurt = Moment { hurt?.who == me.target }
val thisIsHurt = Moment { hurt?.who?.isSelf() == true }
val thisIsHurtInCombat = Moment { hurt?.who?.isSelf() == true && hurt?.isCombat == true }
val thisHurts = Moment { hurt?.from == source && hurt?.who is Target.OfPlayer }
val thisHurtsInCombat = Moment { hurt?.from == source && hurt?.who is Target.OfPlayer && hurt?.isCombat == true }
val iHurtAMonsterInCombat = Moment { hurt?.run { isCombat && by == me && who.isMonster } == true }
val iHurtInCombat = Moment { hurt?.run { isCombat && by == me } == true }
val iHurtSomeone = Moment { hurt?.run { by == me && who != me.target } == true }
val anotherGains = Moment { (event as? Event.Gained)?.run { seat != me } == true }
val thisKeptBack = Moment { (event as? Event.KeptBack)?.thing == source }

/** As one is gained or bought, not as it is given or stolen, or comes to the shop. */
val iGetThis = Moment { event?.run { this is Event.Arrived && thing == source && self?.at is Spot.With || this is Event.Bought && thing == source } == true }
val iBuy = Moment { (event as? Event.Bought)?.seat == me }
val anotherBuysFromTheShop = Moment { (event as? Event.Bought)?.run { seat != me && thing != null } == true }
val isDestroyed = Moment { (event as? Event.Destroyed)?.thing == source }
val isTurnedOver = Moment { (event as? Event.Flipped)?.thing == source }
val aCounterIsPutOnThis = Rolls { (event as? Event.Counted)?.run { thing == source && total == it } == true }
val isReached = Moment { (event as? Event.Reached)?.thing == source }
val aPlayerGainsATreasure = Moment { event is Event.GainedTreasure }
val aPlayerGainsASoul = Moment { event is Event.GainedSoul }
val aPlayerLoots = Moment { event is Event.Looted }
val aPlayerBuys = Moment { event is Event.Bought }
val aPlayerPlaysLoot = Moment { event is Event.PlayedLoot }

/** At least so many ¢ at once. */
val aPlayerGives = Rolls { cents -> (event as? Event.Gave)?.let { it.cents >= cents } == true }
val aPlayerKillsAMonster = Moment { died?.run { killer != null && who.isMonster } == true }
val aPlayerHurtsAMonster = Moment { hurt?.run { by != null && who.isMonster } == true }

val arrives = Moment { (event as? Event.Arrived)?.thing == source && self?.at != Spot.Between }

/** As an event or curse does, from the monster deck. */
val turnsUp = Moment { (event as? Event.Arrived)?.thing == source && self?.at == Spot.Between }
val attacked = Moment { (event as? Event.Attacks)?.monster == source }
val attackedOrTurnedOver = Moment { (event as? Event.Attacks)?.monster == source || (event as? Event.Flipped)?.thing == source }
val iAttack = Moment { (event as? Event.DeclaredAttack)?.seat == me }
val iAttackTheDeck = Moment { (event as? Event.Attacks)?.run { seat == me && isFromDeck } == true }
val aPlayerAttacks = Moment { event is Event.DeclaredAttack }
val anotherPlaysLoot = Moment { (event as? Event.PlayedLoot)?.run { seat != me } == true }
val iUseAnItem = Moment { (event as? Event.Used)?.seat == me }
val anyoneUsesAnItem = Moment { event is Event.Used }
val iPlayANonTrinket = Moment { (event as? Event.PlayedLoot)?.seat == me && playedLoot?.cause?.part != null }

/** A roll that counts as a number, by anyone, or in the fight with this very monster. */
val anyoneRolls = Rolls { rolled?.number == it }
val aRollCounts = Moment { rolled != null }
val attackerRolls = Rolls { rolled?.number == it && rolled?.fight == source && rolled?.by == whoeverTurnItIs }
val attackerHasRolled = Moment { rolled?.fight == source && rolled?.by == whoeverTurnItIs }
val iRollAttack = Rolls { rolled?.number == it && rolled?.fight != null && rolled?.by == me }
val iMiss = Moment { rolled?.by == me && fought?.let { number < table.dice(it) } == true }
val attackerMisses = Moment { rolled?.fight == source && rolled?.by == whoeverTurnItIs && number < table.dice(checkNotNull(fought)) }

/** Twice in a row by the same player: of all they rolled this turn, or of my attack rolls. */
val anyoneRollsAgain = Moment { rolled != null && isPair { it.by == roller } }
val iRollAttackAgain = Moment { rolled?.run { fight != null && by == me } == true && isPair { it.fight != null && it.by == me } }
val thisIsHurtOnRoll = Rolls { hurt?.who?.isSelf() == true && hurt?.roll == it }

val wouldDie = Moment { (coming as? Waiting.Dying)?.who == me.target }
val thisWouldDie = Moment { (coming as? Waiting.Dying)?.who?.isSelf() == true }

/** Whoever this was aimed at. */
val theyDie = Moment { died != null && died?.who == cause.aim }
val theyWouldDie = Moment { (coming as? Waiting.Dying)?.who == cause.aim }
val iWouldBeHurt = Moment { (coming as? Waiting.Hit)?.who == me.target }
val thisWouldBeHurt = Moment { (coming as? Waiting.Hit)?.who?.isSelf() == true }
val thisWouldHurtInCombat = Moment { (coming as? Waiting.Hit)?.run { from == source && isCombat && who == whoeverTurnItIs.target } == true }
val iWouldRoll = Rolls { number -> (coming as? Waiting.Roll)?.let { it.value == number && it.by == me } == true }
val mineWouldCount = Moment { (coming as? Waiting.Roll)?.by == me }
val anyoneWouldRoll = Rolls { (coming as? Waiting.Roll)?.value == it }
