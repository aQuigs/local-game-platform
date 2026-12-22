package com.sqftware.gamenight.ui.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.KeyValueStore

private const val FELT = "felt"
private const val BACK = "back"
private const val FACES = "faces"
private const val DICE = "dice"
private const val BLOCKS = "blocks"
private const val DISCS = "discs"

/** How this phone's player likes a table to look. Everyone at a table they host sees it their way. */
data class Look(
    val felt: Felt = Felt.GREEN,
    val back: CardBack = CardBack.LATTICE,
    val faces: FaceStyle = FaceStyle.STORYBOOK,
    val dice: DiceSet = DiceSet.IVORY,
    val blocks: BlockSet = BlockSet.WHITE,
    val discs: DiscSet = DiscSet.CLASSIC,
) {
    /** As it is kept, and sent to guests. */
    val written get() = mapOf(FELT to felt.name, BACK to back.name, FACES to faces.name, DICE to dice.name, BLOCKS to blocks.name, DISCS to discs.name)

    /** This look, but for each [written] choice of another that this app offers. */
    fun with(written: (String) -> String?) = Look(
        Felt.entries.find { it.name == written(FELT) } ?: felt,
        CardBack.entries.find { it.name == written(BACK) } ?: back,
        FaceStyle.entries.find { it.name == written(FACES) } ?: faces,
        DiceSet.entries.find { it.name == written(DICE) } ?: dice,
        BlockSet.entries.find { it.name == written(BLOCKS) } ?: blocks,
        DiscSet.entries.find { it.name == written(DISCS) } ?: discs,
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

/** Dice shaded from [light] at one corner to [dark] at the other. The [edge] sets them off from any felt. */
enum class DiceSet(@get:StringRes val title: Int, val light: Color, val dark: Color, val edge: Color, val spot: Color) {
    IVORY(R.string.dice_ivory, Color(0xFFFBF7EC), Color(0xFFFBF7EC), Color(0xFFB9B2A0), Color(0xFF1E1B16)),
    RUBY(R.string.dice_ruby, Color(0xFFE0454A), Color(0xFFA3121F), Color(0xFFF08A8A), Color(0xFFFFF4EA)),
    SAPPHIRE(R.string.dice_sapphire, Color(0xFF4A86E0), Color(0xFF1B469F), Color(0xFF93BBF5), Color(0xFFF4F8FF)),
    ONYX(R.string.dice_onyx, Color(0xFF45454D), Color(0xFF17171B), Color(0xFFB08D45), Color(0xFFE6B95C)),
    WOOD(R.string.dice_wood, Color(0xFFDBA871), Color(0xFFA86B38), Color(0xFFEBC79A), Color(0xFF3A1F0C)),
}

/** The blocks of two seats, by those of the first, in the order of their pictures. */
enum class BlockSet(@get:StringRes val title: Int) {
    WHITE(R.string.blocks_white),
    MAPLE(R.string.blocks_maple),
    RUBY(R.string.blocks_ruby),
    GOLD(R.string.blocks_gold),
}

/** The disks of the two sides that are slid down a lane, as its shader counts them. Classic ones are as each bed's are sold, and the rest alike on every bed. */
enum class DiscSet(@get:StringRes val title: Int) {
    CLASSIC(R.string.discs_classic),
    WOOD(R.string.discs_wood),
    MARBLE(R.string.discs_marble),
    NEON(R.string.discs_neon),
    GOLD(R.string.discs_gold),
}

/** The look kept in [store]: the app's own until a player chooses another, and for any choice it no longer offers. */
class SavedLook(private val store: KeyValueStore) {
    var current: Look
        get() = Look().with(store::get)
        set(look) = look.written.forEach(store::set)
}
