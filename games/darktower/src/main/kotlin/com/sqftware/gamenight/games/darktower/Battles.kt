package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.games.darktower.Phase.Battle
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.twoDigits

/** As few warriors as lose a battle by themselves, but for those of a player alone. */
private const val FEW = 2

private fun brigands(count: Int) = Count(count, "Brigand", "Brigands")

/** As many Brigands as there are warriors, or up to two more or fewer. */
internal fun Show.ambushed(): Phase {
    val by = when (roll()) {
        in 0..5 -> 0
        in 6..10 -> 1
        else -> 2
    }
    val count = (band.warriors + if (roll() < 8) by else -by).coerceIn(1, MOST)

    return battle(Battle(count), "Brigands attack", "${Count(count, "Brigand attacks", "Brigands attack")}")
}

private fun Show.battle(battle: Battle, heard: String, seen: String): Phase {
    isFought = true
    play(TowerTune.HORN, Notice(heard))
    light(TowerPicture.BRIGANDS, Notice(seen), battle.brigands.twoDigits)
    pause()

    return battle
}

/** The next round of [battle], or how it ends. */
internal fun Show.fought(battle: Battle): Phase = when {
    battle.brigands == 0 -> if (battle.besiegers == null) treasure() else won(battle.besiegers)
    battle.isRetreating || !state.isAlone && band.warriors <= FEW -> {
        bury(1)
        if (band.warriors > 0) countWarriors(picture = TowerPicture.WARRIORS, tune = TowerTune.DEATH_MARCH)
        over()
    }
    else -> round(battle)
}

private fun Show.round(battle: Battle): Phase {
    val isWon = roll(1..4) * band.warriors >= roll(1..4) * battle.brigands
    val left = if (isWon) battle.brigands / 2 else battle.brigands
    if (!isWon) bury(1)
    if (band.warriors == 0) return over()

    isFought = true
    countWarriors(picture = TowerPicture.WARRIORS)
    isFought = left > 0
    light(TowerPicture.BRIGANDS, Notice(if (left == 0) "No Brigands left" else if (isWon) "${brigands(left)} left" else "Still ${brigands(left)}"), left.twoDigits)
    when {
        !isWon -> play(TowerTune.ROUND_LOST, Notice("Round lost"))
        left > 0 -> play(TowerTune.ROUND_WON, Notice("Round won"))
        else -> play(TowerTune.ROUND_WON, if (battle.besiegers == null) mine("wins the battle") else Notice("The Dark Tower falls"))
    }

    return battle.copy(brigands = left)
}

/** The fewer warriors and rounds it took, the higher the score. */
private fun Show.won(besiegers: Int): Phase {
    val score = (176 + state.brigands + quarter(state.brigands) - 4 * (besiegers + state.round)).coerceIn(0, MOST)

    light(TowerPicture.VICTORY, mine("wins the game"), tune = TowerTune.THEME)
    end(mine("wins the game"), score)

    return Phase.Over(score)
}

internal fun Show.besieged(): Phase {
    play(TowerTune.SIEGE)

    return riddle(at = 0)
}

/** Offers [key] for that place in the riddle, or the next one if that has gone first. */
internal fun Show.riddle(at: Int, key: Key = listOf(Key.GOLD, Key.BRASS, Key.SILVER)[roll() % 3]): Phase {
    val offered = if (key in state.riddle.take(at)) key.next else key
    ask(offered.picture, mine("faces the riddle"), digits = "${at + 1}", isFlashing = true)

    return Phase.Riddle(offered, at)
}

internal fun Show.accepted(riddle: Phase.Riddle): Phase = when {
    riddle.offered != state.riddle[riddle.at] -> {
        play(TowerTune.FAILURE, Notice("$name's key does not fit"))
        over()
    }
    riddle.at == 0 -> riddle(at = 1)
    else -> battle(Battle(state.brigands, besiegers = band.warriors), "The riddle is solved", "${brigands(state.brigands)} hold it")
}
