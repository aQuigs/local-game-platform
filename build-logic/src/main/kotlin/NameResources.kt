import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element

/**
 * Writes the class R for an iPhone from the app's own [resources], as Android's build does for itself: a number for each, by its
 * name. And what is behind each number: the text itself, or the file that it is in.
 */
abstract class NameResources : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resources: DirectoryProperty

    @get:OutputDirectory
    abstract val written: DirectoryProperty

    @TaskAction
    fun write() {
        val values = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(resources.get().file("values/strings.xml").asFile).documentElement
        val strings = values.all("string").map { it.name to listOf(it.text) }
        // For one alone, where that differs, and last for any other number: all that English has
        val plurals = values.all("plurals").map { each -> each.name to each.all("item").sortedBy { it.getAttribute("quantity") == "other" }.map { it.text } }
        val arrays = values.all("string-array").map { it.name to it.all("item").map { item -> item.text } }
        val files = listOf("drawable" to "drawable", "drawable" to "drawable-nodpi", "raw" to "raw", "font" to "font")
            .flatMap { (kind, folder) -> resources.get().dir(folder).asFile.listFiles().orEmpty().filter { !it.name.startsWith(".") }.sorted().map { kind to (it.nameWithoutExtension to "$folder/${it.name}") } }
            .groupBy({ (kind) -> kind }, { (_, file) -> file })
        val all = mapOf("string" to strings, "plurals" to plurals, "array" to arrays) + files.mapValues { (_, each) -> each.map { (name, path) -> name to listOf(path) } }

        val numbered = all.entries.flatMap { (kind, each) -> each.map { (name, behind) -> Triple(kind, name, behind) } }.withIndex()
        val classes = numbered.groupBy { it.value.first }.entries.joinToString("\n\n") { (kind, each) ->
            each.joinToString("\n", "    object $kind {\n", "\n    }") { (number, named) -> "        const val ${named.second} = $number" }
        }
        // In parts, as a function can only be so long
        val parts = numbered.map { (_, named) -> "    ${named.third.joinToString(prefix = "listOf(", postfix = ")") { "\"$it\"" }}," }.chunked(200)

        written.get().file("R.kt").asFile.writeText(
            "package com.sqftware.gamenight\n\nobject R {\n$classes\n}\n\ninternal val behind: List<List<String>> by lazy { ${parts.indices.joinToString(" + ") { "part$it()" }} }\n" +
                parts.withIndex().joinToString("") { (at, lines) -> "\nprivate fun part$at() = listOf(\n${lines.joinToString("\n")}\n)\n" },
        )
    }

    private fun Element.all(tag: String) = getElementsByTagName(tag).let { found -> List(found.length) { found.item(it) as Element } }

    private val Element.name get() = getAttribute("name")

    /** As Kotlin has it between quotes, which escapes as Android does, but for apostrophes. */
    private val Element.text get() = textContent.trim().replace(Regex("\\s+"), " ").replace("\\'", "'").replace("\\@", "@").replace("\\?", "?").replace("$", "\\$")
}
