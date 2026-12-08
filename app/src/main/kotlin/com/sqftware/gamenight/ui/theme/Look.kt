package com.sqftware.gamenight.ui.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.KeyValueStore

private const val FELT = "felt"
private const val BACK = "back"
private const val FACES = "faces"

/** How this phone's player likes a table to look. Everyone at a table they host sees it their way. */
data class Look(val felt: Felt = Felt.GREEN, val back: CardBack = CardBack.LATTICE, val faces: FaceStyle = FaceStyle.STORYBOOK) {
    /** As it is kept, and sent to guests. */
    val written get() = mapOf(FELT to felt.name, BACK to back.name, FACES to faces.name)

    /** This look, but for each [written] choice of another that this app offers. */
    fun with(written: (String) -> String?) = Look(
        Felt.entries.find { it.name == written(FELT) } ?: felt,
        CardBack.entries.find { it.name == written(BACK) } ?: back,
        FaceStyle.entries.find { it.name == written(FACES) } ?: faces,
    )
}

/** The cloth of the table, dark whatever its color, with what is laid on it lighter the more it has to stand out. */
enum class Felt(
    @get:StringRes val title: Int,
    val cloth: Color,
    val raised: Color,
    val highest: Color,
    val chosen: Color,
    val outline: Color,
    /** For words that matter less. */
    val soft: Color,
) {
    GREEN(R.string.felt_green, Color(0xFF14432E), Color(0xFF1C5A3F), Color(0xFF256B4C), Color(0xFF2F7354), Color(0xFF6FA287), Color(0xFFCFE3D6)),
    BLUE(R.string.felt_blue, Color(0xFF14304F), Color(0xFF1C4069), Color(0xFF254F80), Color(0xFF2F5C90), Color(0xFF7199C4), Color(0xFFCFDDEE)),
    BURGUNDY(R.string.felt_burgundy, Color(0xFF4A1626), Color(0xFF621F34), Color(0xFF752942), Color(0xFF83334E), Color(0xFFC08296), Color(0xFFF0D3DB)),
    PURPLE(R.string.felt_purple, Color(0xFF33204F), Color(0xFF442C68), Color(0xFF53377E), Color(0xFF60428F), Color(0xFFA48BC9), Color(0xFFE0D5F0)),
    CHARCOAL(R.string.felt_charcoal, Color(0xFF26292C), Color(0xFF35393D), Color(0xFF43484D), Color(0xFF50565C), Color(0xFF8E979F), Color(0xFFD9DDE1)),
}

enum class CardBack(@get:StringRes val title: Int, val color: Color, val ink: Color) {
    LATTICE(R.string.back_lattice, Color(0xFF2B3A67), Color(0xFF4A5C94)),
    DIAMONDS(R.string.back_diamonds, Color(0xFF8E2430), Color(0xFFC9737B)),
    STRIPES(R.string.back_stripes, Color(0xFF1F1F27), Color(0xFFB08D45)),
    DOTS(R.string.back_dots, Color(0xFF0F5C66), Color(0xFF6DB7BF)),
}

enum class FaceStyle(@get:StringRes val title: Int) {
    STORYBOOK(R.string.faces_storybook),
    TRADITIONAL(R.string.faces_traditional),
}

/** The look kept in [store]: the app's own until a player chooses another, and for any choice it no longer offers. */
class SavedLook(private val store: KeyValueStore) {
    var current: Look
        get() = Look().with(store::get)
        set(look) = look.written.forEach(store::set)
}
