package android.content.res

import com.sqftware.gamenight.behind
import com.sqftware.gamenight.table.fileAt
import com.sqftware.gamenight.table.twoDigits

/** The app's texts and files by their numbers in R, as Android has them. */
object Resources {
    fun getString(id: Int, vararg with: Any): String = behind[id].single().filled(with)

    /** As English has it, which is all that the app speaks: one alone may be put otherwise. */
    fun getQuantityString(id: Int, count: Int, vararg with: Any): String = behind[id].let { if (count == 1) it.first() else it.last() }.filled(with)

    fun getStringArray(id: Int): Array<String> = behind[id].toTypedArray()

    /** Where a file is among the app's. */
    internal fun pathOf(id: Int): String = "res/${behind[id].single()}"

    internal fun read(id: Int): ByteArray = pathOf(id).let { path -> checkNotNull(fileAt(path)) { "$path is not in the app" } }
}

private val Place = Regex("%(\\d+)\\$(02)?[ds]")

/** With what comes [with] it in each place that is numbered for it. */
private fun String.filled(with: Array<out Any>) = if (with.isEmpty()) this else replace(Place) { place ->
    val (number, digits) = place.destructured
    val filler = with[number.toInt() - 1]

    if (digits.isEmpty()) "$filler" else (filler as Int).twoDigits
}
