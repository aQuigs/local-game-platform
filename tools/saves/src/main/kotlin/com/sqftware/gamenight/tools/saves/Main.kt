package com.sqftware.gamenight.tools.saves

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Game
import java.io.File
import kotlin.io.path.writeLines
import kotlin.system.exitProcess

/** Where they are kept, from the folder of this tool. */
private val resources = File("src/main/resources")

/** The folder of the saves of a game. */
val Game<*>.folder: String get() = name.lowercase().filter { it.isLetterOrDigit() }

/** What saves may have in them by now, as it was last written down. */
fun writtenShapes(): Shapes = Shapes.read(Shapes::class.java.getResource("/shapes.txt")?.readText().orEmpty().lines().filter { it.isNotBlank() })

fun shapesNow(): Shapes = Catalog.map(Shapes::of).reduce(Shapes::plus)

/**
 * Writes down what the states of games are made of now, and adds saves of those that have something new, which every later version has to open. Older saves stay as
 * they are, and nothing is written while something in them could not be read any more.
 */
fun main() {
    val before = writtenShapes()
    val now = shapesNow()
    val problems = now.problemsWith(before)
    if (problems.isNotEmpty()) {
        problems.forEach(System.err::println)
        System.err.println("Saves that players have would be lost, or go on by other rules. The KDoc of Stand says how to mend each. Take what is meant to go out of shapes.txt by hand.")
        exitProcess(1)
    }

    val undecided = now.undecidedSince(before)
    if (undecided.isNotEmpty()) {
        undecided.forEach(System.err::println)
        System.err.println("Players have games from before these house rules, so each says what those count as: before = Before.As(choice), or Before.Omitted where no choice is how it was.")
        exitProcess(1)
    }

    // What games share comes along in the saves of any of them
    val new = now.newSince(before).filter { it.startsWith("games.") || it.startsWith("rules.") }
    for (game in Catalog) {
        val folder = resources.resolve("saves/${game.folder}")
        val own = Shapes.of(game).names
        val saved = folder.list().orEmpty().size
        if (saved > 0 && own.none { it in new }) continue

        record(game).forEachIndexed { at, save -> folder.resolve("${saved + at + 1}.txt").also { it.parentFile.mkdirs() }.toPath().writeLines(save) }
        println("${game.name}: ${folder.list().orEmpty().size - saved} more")
    }
    resources.resolve("shapes.txt").toPath().writeLines(now.lines)
}
