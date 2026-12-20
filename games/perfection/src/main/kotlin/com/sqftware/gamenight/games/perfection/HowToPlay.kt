package com.sqftware.gamenight.games.perfection

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal val lessons get() = listOf(
    Lesson("Fit all ${Shape.entries.size} shapes into their holes before time runs out... or POP! goes Perfection."),
    Lesson(
        "Everyone has the same tray and races at once. When you're all ready, the timer starts. Tap a shape and then its hole, or drag it there. Each shape fits only one hole. " +
            "The shapes are thrown down any way around, and tipped over. One that you pick lies flat, and it turns to fit its hole by itself.",
        title = "The race",
        shows = fitting,
    ),
    Lesson(
        "You have ${Perfection.time.inWholeSeconds} seconds. Then the trays of anyone not done pop up and throw out every shape in them, and they place by how many they had fitted. " +
            "The first to fit them all wins, and the rest play on for the other places. You can also play alone, against the timer.",
        title = "When time runs out",
    ),
)

private val fitting: Illustration get() {
    val left = listOf(Shape.KITE, Shape.PENTAGON, Shape.TRAPEZOID)
    val fitted = Shape.entries - left
    // In front of the tray, at the left
    val lying = fitted.take(14) + left + fitted.drop(14)
    val before = PerfectionState(lying.withIndex().associate { (at, shape) -> shape to at * 50 % 360 }, landing = emptyMap(), listOf(fitted.toSet()), phase = Phase.RACING)
    val after = Perfection.choices(before, Seat(0)).first { it.move == Perfection.fit(Shape.PENTAGON) }.run { effect(move) }

    fun seen(state: PerfectionState) = Perfection.view(state, Seat(0)).part(0..51, 57..100)

    return Illustration(
        listOf(Scene(seen(before), "Pentagon: here", goes = setOf(Perfection.hole(Shape.PENTAGON))), Scene(seen(after), "A perfect fit")),
        "A kite, a pentagon and a trapezoid lie in front of the tray, tipped over. You put the pentagon into the hole with five sides.",
        inOrder = true,
    )
}
