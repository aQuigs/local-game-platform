package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Placement
import kotlin.math.roundToInt

private const val FINE = Placement.FINE.toDouble()

/** How its loose pieces lie, with any that is not in place as if it were set well, which makes no difference to the others. */
internal fun Contraption.setting(): Setting {
    fun lying(piece: LoosePiece) = lies[piece] ?: piece.set

    return Setting(
        boot = lying(LoosePiece.BOOT).along / FINE,
        bootAside = lying(LoosePiece.BOOT).aside / FINE,
        bucket = lying(LoosePiece.BUCKET).along / FINE,
        marble = lying(LoosePiece.MARBLE).along / FINE,
        marbleAside = lying(LoosePiece.MARBLE).aside / FINE,
        diver = lying(LoosePiece.DIVER).along / FINE,
        diverAside = lying(LoosePiece.DIVER).aside / FINE,
        cage = lying(LoosePiece.CAGE).along / FINE,
    )
}

/** With the pieces that are in place lying as in a [setting]. */
internal fun Contraption.with(setting: Setting): Contraption {
    fun lying(along: Double, aside: Double = 0.0) = Placement((along * FINE).roundToInt(), (aside * FINE).roundToInt())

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

/** Once a hand has let go of a [piece], which stays where it was put if it lies well enough, and else falls. The cage only slides down its post, for a hand to push up again. */
internal fun Contraption.settled(piece: LoosePiece): Contraption {
    val (lying, fallen) = setting().knocked()
    if (piece !in fallen) return with(lying).copy(told = told + 1)

    return copy(lies = lies - piece, told = told + 1, falls = falls + 1, slip = if (piece == LoosePiece.CAGE) null else lying.slipping(piece))
}
