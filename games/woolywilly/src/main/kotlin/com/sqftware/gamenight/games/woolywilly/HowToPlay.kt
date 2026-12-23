package com.sqftware.gamenight.games.woolywilly

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView

internal val lessons: List<Lesson> by lazy {
    listOf(
        Lesson("Give Wooly Willy some hair. Everyone has a magnet, and you all work on the same bald man at once. Nobody wins."),
        Lesson(
            "Touch the hair under his chin and drag. Your magnet is just above your finger, for you to see what it does. Some hair falls out on the way, as with the real toy, and you can move any that's on him.",
            title = "Your magnet",
            shows = Illustration(
                listOf(
                    scene("Touch some hair", gathers),
                    scene("Drag it along", carries),
                    scene("Let go to leave it", leaves),
                ),
                "A magnet gathers hair from the heap under Willy's chin, drags a tuft of it up past his ear, and leaves it on top of his head.",
                inOrder = true,
            ),
        ),
        Lesson("Shake drops all of his hair, no matter who put it there. When you like how he looks, tap I'm done. Once everyone has, you see him one last time.", title = "Finishing"),
    )
}

/** What the only card there is in a picture has done to it. */
private const val CARD = 4

private val gathers = stroke(0, 65.0 to 97.0, stays = true)
private val carries = stroke(0, 65.0 to 97.0, 72.0 to 74.0, 70.0 to 48.0, 65.0 to 33.0, stays = true)
private val leaves = stroke(0, 65.0 to 97.0, 72.0 to 74.0, 70.0 to 48.0, 62.0 to 26.0, 44.0 to 14.0)

private fun scene(caption: String, done: List<Int>) = Scene(TableView(listOf(WoolyWilly.cardOf(CARD))), caption, drawings = mapOf(CARD to Drawing(done)))
