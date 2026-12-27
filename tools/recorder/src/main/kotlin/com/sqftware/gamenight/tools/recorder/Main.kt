package com.sqftware.gamenight.tools.recorder

import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.faults
import com.sqftware.gamenight.platform.replay
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.sensiblePlay
import com.sqftware.gamenight.table.settledDeal
import com.sqftware.gamenight.table.waited
import com.sqftware.gamenight.transport.socket.MOST_PACKED
import java.io.File
import kotlin.random.Random
import kotlin.system.exitProcess
import kotlinx.serialization.json.Json

private const val USAGE = """Usage:
  find <game> <seats> <most moves> <first seed>..<last seed> [notice...]
      The first game from those seeds, played with some sense, that shows seat 0 each of the notices, as a script to go on from
  deals <game> <seats> <first seed>..<last seed>
      What each of those seeds deals, to pick one from
  script <game>             The game it has to watch now, as a script
  play <script> [words]     What each line of a script did, where it stands then, and the moves offered, or only those with the words in them
  kotlin <script>           The script as Kotlin for the game's module
  example <script>          What How to play is sent of it, as JSON"""

/** Makes the games to watch in How to play, each from a [Script] that is written, played and changed until it shows what it should. */
fun main(args: Array<String>) {
    val command = args.firstOrNull()
    val rest = args.drop(1)

    when {
        command == "find" && rest.size >= 4 -> println(found(gameNamed(rest[0]), rest[1].toInt(), rest[2].toInt(), rest[3].seeds, rest.drop(4)))
        command == "deals" && rest.size == 3 -> for (seed in rest[2].seeds) println("$seed: ${gameNamed(rest[0]).settledDeal(rest[1].toInt(), Rules.DEFAULT, seed).dealt()}")
        command == "script" && rest.size == 1 -> println((Script.of(gameNamed(rest[0])) ?: fail("${rest[0]} has nothing to watch, or it comes with drawings")).run { (listOf(head) + lines.map { it.written }).joinToString("\n") })
        command == "play" && rest.size in 1..2 -> play(read(rest[0]), rest.getOrNull(1))
        command == "kotlin" && rest.size == 1 -> println(read(rest[0]).performed().kotlin())
        command == "example" && rest.size == 1 -> println(Json.encodeToString(Example.serializer(), read(rest[0]).performed().example()))
        else -> fail(USAGE)
    }
}

private val String.seeds get() = split("..").let { (first, last) -> first.toLong()..last.toLong() }

private fun read(path: String) = Script.read(File(path).readText())

private fun found(game: Game<*>, seats: Int, most: Int, seeds: LongRange, notices: List<String>): String {
    val found = seeds.firstNotNullOfOrNull { seed -> game.sensibly(seats, most, seed).takeIf { it.tells(notices) } } ?: fail("No game from seeds $seeds shows ${notices.joinToString()} within $most moves")

    val head = found.script.run { Script(game, seats, seed, still = (found.played.size + 1) / 2, said, lines) }.head

    return (listOf(head, "// ${found.dealt.open()}") + found.played.flatMap { listOf(it.line.written, "// ${it.told()}") }).joinToString("\n")
}

/** The first moves of this game dealt from [seed], up to [most] of them or its end, time that runs out among them. */
private fun Game<*>.sensibly(seats: Int, most: Int, seed: Long): Performance {
    val random = Random(seed)
    val performance = Performance(Script(this, seats, seed, still = 0, said = "", lines = emptyList()))

    while (performance.played.size < most && performance.last.outcome == null) {
        val next = performance.last.sensiblePlay(random)?.let { (seat, move) -> Recorded(seat, move, "") } ?: waited(1)
        if (!performance.plays(Line(next))) break
    }

    return performance
}

/** Whether seat 0 is told each of [notices] along the way, in some notice of its own. */
private fun Performance.tells(notices: List<String>): Boolean {
    val said = played.flatMap { it.after.said(it.before) }

    return notices.all { wanted -> said.any { wanted in it } }
}

private fun play(script: Script, wanted: String?) {
    val performance = script.performed()

    println("Dealt: ${performance.dealt.open()}")
    performance.played.forEachIndexed { index, played ->
        println("${index + 1}. ${played.line.written}")
        println("     ${played.told()}")
    }
    performance.stuck?.let { println("STUCK: line ${performance.played.size + 1} is not a move here, or is only tried: ${it.written}") }

    println()
    println(performance.last.told(wanted))
    val example = performance.example()
    println("${example.steps.size} steps, ${example.steps.sumOf { it.after } / 1000} s, the picture after line ${script.still} of ${script.lines.size}")
    if (script.still !in 1..script.lines.size) println("TO FIX: The picture is after line ${script.still} of ${script.lines.size}")
    for (fault in example.faults(MOST_PACKED)) println("TO FIX: $fault")
}

private fun Performance.example(): Example = script.game.replay(recording) ?: fail("It no longer plays")

private fun Performance.kotlin(): String {
    stuck?.let { fail("It doesn't play from ${it.written}") }

    val type = checkNotNull(script.game::class.java.`package`).name
    val calls = played.map { it.recorded }
    val lines = calls.map { (seat, move, said, _, times) ->
        if (move == null) "    waited($times, ${said.quoted})," else "    moved(${seat.index}, \"\"\"${move.written}\"\"\", ${said.quoted}),"
    }
    val imports = listOfNotNull("Recording", "moved".takeIf { calls.any { it.move != null } }, "waited".takeIf { calls.any { it.move == null } })

    return """
package $type

${imports.joinToString("\n") { "import com.sqftware.gamenight.table.$it" }}

/** What it shows, for a newcomer to watch. */
internal val recorded = Recording(seats = ${script.seats}, seed = ${script.seed}, still = ${script.still}, ${script.said.quoted}, listOf(
${lines.joinToString("\n")}
))""".trimStart()
}

private val String.quoted get() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\""

internal fun fail(why: String): Nothing {
    System.err.println(why)
    exitProcess(1)
}
