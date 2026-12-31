package com.sqftware.gamenight.tools.saves

import com.sqftware.gamenight.platform.Deal
import com.sqftware.gamenight.platform.Play
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.anyRules
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The most saves that are kept of a game at a time, if one after another has something that none before it has. */
private const val MOST = 3

/** Opens [save], as an update finds it on a phone that has it, and plays on for so many [steps]. Fails where that cannot be done. */
fun playOn(save: List<String>, games: List<Game<*>>, steps: Int) {
    val saved = SavedGames(TestJournals().apply { this["save"].replace(save) }, games)
    val kept = checkNotNull(saved.unfinished().singleOrNull()) { "It is not listed" }

    Play(checkNotNull(saved.resume(kept)) { "It cannot be gone on with" }, Random(1)).on(steps)
}

/** A few games of [game] cut short, by other house rules each, of which every one has something in it that those before it do not. */
fun record(game: Game<*>): List<List<String>> {
    val told = mutableSetOf<String>()
    val all = (0 until 24).mapNotNull { at ->
        val random = Random(at)

        cutShort(game, if (at % 2 == 0) game.players.first else minOf(game.players.last, 4).coerceIn(game.players), if (at == 0) Rules.DEFAULT else game.anyRules(random), random)
    }.sortedBy { it.sumOf(String::length) }
    check(all.isNotEmpty()) { "${game.name} is over before it can be cut short" }

    return generateSequence { all.maxBy { (it.told - told).size }.takeIf { (it.told - told).isNotEmpty() }?.also { told += it.told } }.take(MOST).toList()
}

/** The house rules of the [games] that one of the [saves] is from before of, but that do not say by their [Before][com.sqftware.gamenight.table.Before] what it counts as. */
fun undecided(games: List<Game<*>>, saves: List<List<String>>): Set<String> = saves.flatMapTo(mutableSetOf()) { save ->
    val dealt = Json.parseToJsonElement(save.first()).jsonObject
    val name = dealt.getValue("game").jsonPrimitive.content
    val had = dealt.getValue("rules").jsonObject.keys

    games.filter { name == it.name || name == it.formerName }.flatMap { game -> game.options.filter { it.before == null && it.key !in had }.map { "${game.name}: ${it.key}" } }
}

/** Every name of anything in it, which a number is not. */
private val List<String>.told get() = flatMapTo(mutableSetOf()) { line -> NAME.findAll(line).map { it.value } }

private val NAME = Regex("\"[A-Za-z][A-Za-z_.]*\"")

/** What is kept of a game after a while, as its state alone, or null if it was over by then. */
private fun cutShort(game: Game<*>, players: Int, rules: Rules, random: Random): List<String>? {
    val journals = TestJournals()
    val stands = TestJournals()
    fun saved() = SavedGames(journals, listOf(game), stands, CoroutineScope(Dispatchers.Unconfined), apart = Duration.ZERO)

    val deal = Deal(game, players, rules.fitted(game.options, players), random.nextLong())
    val play = Play(saved().keep(deal, emptyMap()), random).apply { on(random.nextInt(1, 75)) }
    if (play.isOver) return null

    // Without its steps, it goes on from its state, and the journal is written anew from there
    val lines = journals.lines.values.single()
    lines.removeAll { it.isStep }
    saved().run { checkNotNull(resume(unfinished().single())) { "${game.name} does not go on from its state" } }

    return journals.lines.values.single().filterNot { it.isStep }.also { check(it.any { line -> "\"stood\"" in line }) { "${game.name} was dealt anew" } }
}

private val String.isStep get() = startsWith("""{"type":"came"""")
