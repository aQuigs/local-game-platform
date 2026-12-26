package com.sqftware.gamenight.table

/** What games that are shot with a cue have in common, whatever they are shot on: the house rules of a shot itself, each by a game's own key, and how one is made. */
object Cueing {
    /** How much a push off its line counts, in hundredths. */
    const val HIGH = 100
    const val LOW = 25
    const val OFF = 0

    fun strays(key: String): RuleOption.Pick = RuleOption.Pick(key, "Shot inaccuracy", listOf(HIGH, LOW, OFF), HIGH, words = mapOf(HIGH to "High", LOW to "Low", OFF to "Off"))

    fun line(key: String): RuleOption.Switch = RuleOption.Switch(key, "Aiming line", default = true)

    /** How to shoot what is [struck], as a ball, with this much [straying] and with or without a [line], once it is said how to [aim]. */
    fun yourShot(aim: String, struck: String, straying: Int, line: Boolean, shows: Illustration? = null): Lesson = Lesson(
        "$aim Then draw the cue at the side back and push it on through the $struck, in one go: the faster you push, the harder it strikes." +
            when (straying) {
                OFF -> ""
                LOW -> " A push off its line sends the $struck a little off your aim."
                else -> " A push off its line sends the $struck off your aim."
            } +
            " The button in the corner turns between the view from behind the cue $struck and the one from above, whenever you like." +
            if (line) " The line shows where the cue $struck will be as it hits something." else "",
        title = "Your shot",
        shows = shows,
    )
}
