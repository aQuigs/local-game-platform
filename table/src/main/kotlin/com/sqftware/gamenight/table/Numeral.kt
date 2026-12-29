package com.sqftware.gamenight.table

private val ones = "no one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(" ")
private val tens = "twenty thirty forty fifty sixty seventy eighty ninety".split(" ")
private val irregular = mapOf("one" to "first", "two" to "second", "three" to "third", "five" to "fifth", "eight" to "eighth", "nine" to "ninth", "twelve" to "twelfth")

/** [count], under a thousand, in words. */
fun numeral(count: Int): String = when {
    count < 20 -> ones[count]
    count < 100 -> tens[count / 10 - 2] + if (count % 10 == 0) "" else "-${ones[count % 10]}"
    else -> "${ones[count / 100]} hundred" + if (count % 100 == 0) "" else " ${numeral(count % 100)}"
}

/** The place that so many [count] come to, in words: the twenty-first of 21. */
fun ordinal(count: Int): String {
    val words = numeral(count)
    val last = words.split(' ', '-').last()

    return words.removeSuffix(last) + (irregular[last] ?: if (last.endsWith("y")) "${last.dropLast(1)}ieth" else "${last}th")
}
