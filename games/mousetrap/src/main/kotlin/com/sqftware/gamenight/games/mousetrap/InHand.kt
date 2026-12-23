package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.Way
import kotlin.math.roundToInt

private const val THOUSANDTHS = 1000.0
private const val HUNDREDTHS = 100.0

/** How its loose pieces lie, with any that is not in place as if it were set well, which makes no difference to the others. */
internal fun Contraption.setting(): Setting {
    fun lying(piece: LoosePiece) = lies[piece] ?: piece.set

    return Setting(
        boot = lying(LoosePiece.BOOT).along / THOUSANDTHS,
        bootAside = lying(LoosePiece.BOOT).aside / THOUSANDTHS,
        bucket = lying(LoosePiece.BUCKET).along / THOUSANDTHS,
        marble = lying(LoosePiece.MARBLE).along / THOUSANDTHS,
        marbleAside = lying(LoosePiece.MARBLE).aside / THOUSANDTHS,
        diver = lying(LoosePiece.DIVER).along / THOUSANDTHS,
        diverAside = lying(LoosePiece.DIVER).aside / THOUSANDTHS,
        cage = lying(LoosePiece.CAGE).along / THOUSANDTHS,
    )
}

/** With the pieces that are in place lying as in a [setting]. */
internal fun Contraption.with(setting: Setting): Contraption {
    fun lying(along: Double, aside: Double = 0.0) = Placement((along * THOUSANDTHS).roundToInt(), (aside * THOUSANDTHS).roundToInt())

    return copy(
        lies = lies.mapValues { (piece) ->
            when (piece) {
                LoosePiece.BOOT -> lying(setting.boot, setting.bootAside)
                LoosePiece.BUCKET -> lying(setting.bucket)
                LoosePiece.MARBLE -> lying(setting.marble, setting.marbleAside)
                LoosePiece.DIVER -> lying(setting.diver, setting.diverAside)
                LoosePiece.CAGE -> lying(setting.cage)
            }
        },
    )
}

/** Once a hand has let go of a [piece], which stays where it was put if it lies well enough, and else falls. */
internal fun Contraption.settled(piece: LoosePiece): Contraption {
    val (lying, fallen) = setting().knocked()

    return if (fallen == piece) copy(lies = lies - piece, told = told + 1) else with(lying).copy(told = told + 1)
}

/** As a screen is told of it. */
internal fun Film.told() = ChainReaction(
    tracks.mapValues { (_, track) ->
        fun each(unit: Double, of: (Pose) -> Double) = track.poses.map { (of(it) * unit).roundToInt() }.let { if (it.distinct().size == 1) it.take(1) else it }

        Way(track.from, track.poses.size, each(HUNDREDTHS) { it.at.x }, each(HUNDREDTHS) { it.at.z }, each(HUNDREDTHS) { -it.at.y }, each(THOUSANDTHS) { it.tip }, each(THOUSANDTHS) { it.lean })
    },
)
