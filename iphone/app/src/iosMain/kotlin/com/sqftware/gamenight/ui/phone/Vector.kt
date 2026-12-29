package com.sqftware.gamenight.ui.phone

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.ui.Xml
import com.sqftware.gamenight.ui.colorOf

/** The icon that is drawn in an Android vector [file], of which this knows what the app's own have. */
internal fun vectorIn(file: String): ImageVector {
    val whole = Xml.of(file)
    val builder = ImageVector.Builder(
        defaultWidth = whole["android:width"].removeSuffix("dp").toFloat().dp,
        defaultHeight = whole["android:height"].removeSuffix("dp").toFloat().dp,
        viewportWidth = whole["android:viewportWidth"].toFloat(),
        viewportHeight = whole["android:viewportHeight"].toFloat(),
        autoMirror = whole["android:autoMirrored"] == "true",
    )

    return builder.apply { whole.parts.forEach { put(it) } }.build()
}

private fun ImageVector.Builder.put(part: Xml) {
    when (part.tag) {
        "group" -> {
            addGroup(
                rotate = part.number("android:rotation"),
                pivotX = part.number("android:pivotX"),
                pivotY = part.number("android:pivotY"),
                scaleX = part.number("android:scaleX", unsaid = 1f),
                scaleY = part.number("android:scaleY", unsaid = 1f),
                translationX = part.number("android:translateX"),
                translationY = part.number("android:translateY"),
            )
            part.parts.forEach { put(it) }
            clearGroup()
        }

        "path" -> addPath(
            addPathNodes(part["android:pathData"]),
            pathFillType = if (part["android:fillType"] == "evenOdd") PathFillType.EvenOdd else PathFillType.NonZero,
            fill = part.color("android:fillColor"),
            stroke = part.color("android:strokeColor"),
            strokeLineWidth = part.number("android:strokeWidth"),
            strokeLineCap = if (part["android:strokeLineCap"] == "round") StrokeCap.Round else StrokeCap.Butt,
            strokeLineJoin = if (part["android:strokeLineJoin"] == "round") StrokeJoin.Round else StrokeJoin.Miter,
        )

        else -> error("No icon has a ${part.tag}")
    }
}

private fun Xml.number(name: String, unsaid: Float = 0f) = this[name].toFloatOrNull() ?: unsaid

private fun Xml.color(name: String) = this[name].takeIf { it.isNotEmpty() }?.let { SolidColor(if (it == "@android:color/white") Color.White else colorOf(it)) }
