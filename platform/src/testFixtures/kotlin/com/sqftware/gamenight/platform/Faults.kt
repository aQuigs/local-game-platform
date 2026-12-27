package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.LONGEST_SAID

/** The least that a line stays under the table, in milliseconds. */
private const val READ_IN = 2_000

/** What is wrong with this for a game to watch that is sent in one message, where so many letters of it fit, the [most], each in words. */
fun Example.faults(most: Long): List<String> {
    val said = listOf(said.orEmpty()) + steps.map { it.said.orEmpty() }
    val changes = said.indices.filter { it == 0 || said[it] != said[it - 1] }
    val shown = changes.zipWithNext { from, to -> said[from] to steps.subList(from, to).sumOf { it.after } }
    val packed = packed()

    return listOfNotNull(
        "${packed.length} letters packed, where $most fit".takeIf { packed.length > most },
        "More than a guest's app unpacks or shows".takeIf { unpackedExample(packed)?.shown() == null },
        "${steps.size} steps, where $MOST_STEPS are shown".takeIf { steps.size > MOST_STEPS },
    ) + said.distinct().filter { it.length > LONGEST_SAID }.map { "${it.length} letters, where $LONGEST_SAID fit: $it" } +
        shown.filter { (_, lasts) -> lasts < READ_IN }.map { (line, lasts) -> "Gone in $lasts ms: $line" }
}
