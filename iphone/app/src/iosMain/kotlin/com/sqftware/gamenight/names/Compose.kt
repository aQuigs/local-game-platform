package androidx.compose.ui.res

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.sqftware.gamenight.ui.phone.vectorIn

// What Compose has for Android alone, by the same names, so that the screens are the same on both

@Composable
@ReadOnlyComposable
fun stringResource(id: Int, vararg with: Any): String = Resources.getString(id, *with)

@Composable
@ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int, vararg with: Any): String = Resources.getQuantityString(id, count, *with)

@Composable
@ReadOnlyComposable
fun stringArrayResource(id: Int): Array<String> = Resources.getStringArray(id)

/** Each read once, since a list of games has the same few on every tile. */
private val icons = mutableMapOf<Int, ImageVector>()

@Composable
fun painterResource(id: Int): Painter =
    if (Resources.pathOf(id).endsWith(".xml")) rememberVectorPainter(icons.getOrPut(id) { vectorIn(Resources.read(id).decodeToString()) })
    else remember(id) { BitmapPainter(Resources.read(id).decodeToImageBitmap()) }
