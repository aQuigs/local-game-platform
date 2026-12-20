package com.sqftware.gamenight.transport.lan

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.rules.TemporaryFolder

/**
 * Starts Node in this folder with [arguments], as [set]. It has [files] there, each a resource by what it is called there, and what of the page they import, in a
 * package whose scripts are modules, as the page's are. Where there is no Node, the test is skipped, except on CI.
 */
fun TemporaryFolder.node(files: Map<String, String>, vararg arguments: String, set: ProcessBuilder.() -> Unit = {}): Process {
    File(root, "package.json").writeText("""{ "type": "module" }""")

    fun write(name: String, resource: String) {
        val text = WRITTEN[resource.substringAfterLast('/')] ?: checkNotNull(Browsers::class.java.getResource(resource)).readText()

        newFile(name).writeText(text)
        Regex("""from '\./([a-z]+\.js)'""").findAll(text).map { it.groupValues[1] }.filter { it !in files && !File(root, it).exists() }.forEach { write(it, "/browser/$it") }
    }
    files.forEach(::write)

    return try {
        ProcessBuilder("node", *arguments).directory(root).redirectError(ProcessBuilder.Redirect.INHERIT).apply(set).start()
    } catch (missing: IOException) {
        assumeTrue("Node is not here", System.getenv("CI") == "true")
        throw missing
    }
}

/** What [script], one of [files] as for [node], answers to each line of [questions]. */
fun TemporaryFolder.answers(questions: File, files: Map<String, String>, script: String): File {
    val answers = newFile()

    val node = node(files, script) {
        redirectInput(questions)
        redirectOutput(answers)
    }
    // Long enough for a machine that is busy with much else
    val ended = node.waitFor(4, TimeUnit.MINUTES)
    if (!ended) node.destroyForcibly().waitFor()

    val unanswered = questions.useLines { lines -> lines.drop(answers.useLines { it.count() }).firstOrNull() }
    assertTrue("Node ${if (ended) "failed" else "was too slow"} at $unanswered", node.exitValue() == 0 && unanswered == null)

    return answers
}
