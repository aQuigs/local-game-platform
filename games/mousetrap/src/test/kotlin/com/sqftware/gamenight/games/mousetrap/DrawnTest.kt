package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Placement
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** That the trap is drawn as it is worked out: what a finger on it is seen to do is what comes of it. */
class DrawnTest {
    private val plan = ContraptionPlan.drawn

    @Test
    fun loosePiecesAreDrawnWhereTheyLie() {
        for ((piece, loose) in plan.loose) {
            for (by in listOf(-300, -100, 0, 100, 300)) {
                val lies = Placement(piece.set.along + by, if (loose.aside == null) 0 else by)
                val drawn = loose.lying(lies.along / 1000f, lies.aside / 1000f)

                assertClose(Contraption(lies = mapOf(piece to lies)).setting().pose(loose.part), drawn, "$piece at $lies")
            }
        }
    }

    @Test
    fun theRestIsDrawnWhereItWaits() {
        val waiting = Contraption().setting()

        for ((part, at) in plan.rests) assertClose(waiting.pose(part), at, "$part")
        assertEquals(MovingPart.entries.toSet() - MovingPart.MARBLE, plan.rests.keys + plan.loose.values.map { it.part })
        assertEquals(LoosePiece.entries.toSet(), plan.loose.keys)
        assertEquals(Contraption.PARTS, plan.above.parts.size)
    }

    @Test
    fun theCageGoesUpAndDownItsPostInTheHandAsItComesDown() {
        val cage = with(plan.cage) { listOf(hangs, down, tall, tooth) }

        assertEquals(with(Ring) { listOf(HANGS, DOWN, TALL, TOOTH) }.map(Double::toFloat), cage)
    }

    private fun assertClose(pose: Pose, drawn: List<Float>, said: String) {
        val worked = listOf(pose.at.x, pose.at.z, -pose.at.y, pose.tip, pose.lean)

        assertTrue("$said is at $worked, and drawn at $drawn", worked.zip(drawn).all { (one, other) -> abs(one - other) < CLOSE })
    }

    private companion object {
        /** A marble that rolls up the side of its dent is drawn as low as in the middle of it. */
        const val CLOSE = 0.1
    }
}
