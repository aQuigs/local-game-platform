package com.sqftware.gamenight.games.foursouls

/** What monsters, events and curses do besides what is in their boxes. */
internal fun Deeds.monsters() {
    "black_bony" { dies { damage(killer, 1) } }
    "boom_fly" { dies { everyoneIsHurt(1) } }
    "carrion_queen" { unhurtBy = setOf(4, 5) }
    "chub" { attackerRolls[1] { heal(self!!.target, 2) } }
    "cursed_fatty" { anyoneRolls[5] { discard(1, who = roller) } }
    "cursed_keeper_head" { anyoneRolls[1] { lose(2, who = roller) } }
    "dinga" { doublesRewardsOn = 6 }
    "gemini" { thisHas(atk = 1) { health(self) == 1 } }
    "greed" { thisHurtsInCombat { table.around(me).forEach { lose(4, who = it) } } }
    "holy_dip" { anyoneRolls[1] { gain(1, who = roller) } }
    "leaper" { hitsFor = { attack, roll -> if (roll == 1) attack * 2 else attack } }
    "mulliboom" { dies(aPlayer) { damage(it, 3) } }
    "pride" { attacked(aPlayer) { discard(2, who = it) } }
    "the_duke_of_flies" { thisWouldBeHurt { roll() } then { if (it == 1) prevent() } }
    "wrath" { dies { roll() } then { everyoneIsHurt(if (it <= 3) 1 else 2) } }

    "chest" { turnsUp { roll() } then { gain(if (it <= 2) 1 else if (it <= 4) 3 else 6) } }
    "chest_2" { turnsUp { roll() } then { loot((it + 1) / 2) } }
    "mega_troll_bomb" { turnsUp { everyoneIsHurt(2) } }
    "troll_bombs" { turnsUp { damage(me, 2) } }

    "curse_of_amnesia" { myTurnEnds { discard(2) } }
    "curse_of_greed" { myTurnEnds { lose(4) } }
    "curse_of_pain" { myTurnStarts { damage(me, 1) } }
    "curse_of_the_blind" { monstersHave(dc = 1, onMyTurn = true) }
}
