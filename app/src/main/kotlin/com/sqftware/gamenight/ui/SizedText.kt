package com.sqftware.gamenight.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit

/**
 * A [Text] that is always as large as [autoSize] has it fit. Compose's own keeps the size it once had for as long as it says the same: it
 * overlooks another [autoSize], as where what it is to match has changed, and another height, as once what squeezed it has gone.
 */
@Composable
internal fun SizedText(
    text: CharSequence,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    autoSize: TextAutoSize?,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    val onLaidOut by rememberUpdatedState(onTextLayout)
    // Compose does notice another one of these, and then takes the autoSize with it
    val laidOut = remember(autoSize) { { laid: TextLayoutResult -> onLaidOut(laid) } }

    Text(
        text as? AnnotatedString ?: AnnotatedString(text.toString()),
        modifier.then(SizedAnew),
        color,
        autoSize,
        fontWeight = fontWeight,
        letterSpacing = letterSpacing,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        onTextLayout = laidOut,
        style = style,
    )
}

/** Has the text it comes right before size itself anew as its height changes. */
private data object SizedAnew : ModifierNodeElement<SizingAnew>() {
    override fun create() = SizingAnew()

    override fun update(node: SizingAnew) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "sizedAnew"
    }
}

private class SizingAnew : Modifier.Node(), LayoutModifierNode {
    private var height = 0
    private var nudge = 0

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        if (constraints.maxHeight != height) nudge = 1 - nudge
        height = constraints.maxHeight

        // Another least width counts as another width, and a pixel of it cannot be seen
        val least = if (constraints.minWidth > 0) constraints.minWidth - nudge else nudge.coerceAtMost(constraints.maxWidth)
        val words = measurable.measure(constraints.copy(minWidth = least))

        return layout(words.width.coerceAtLeast(constraints.minWidth), words.height) { words.place(0, 0) }
    }
}
