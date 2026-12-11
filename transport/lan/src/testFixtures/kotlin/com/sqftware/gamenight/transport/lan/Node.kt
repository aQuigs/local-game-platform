package com.sqftware.gamenight.transport.lan

import java.io.IOException
import org.junit.Assume.assumeTrue
import org.junit.rules.TemporaryFolder

/**
 * Starts Node in this folder with [arguments], as [set]. It has [files] there: each a resource, by what it is called there,
 * since a module outside a package must be named as one. Where there is no Node, the test is skipped, except on CI.
 */
fun TemporaryFolder.node(files: Map<String, String>, vararg arguments: String, set: ProcessBuilder.() -> Unit = {}): Process {
    for ((name, resource) in files) {
        newFile(name).writeText(checkNotNull(Browsers::class.java.getResource(resource)).readText())
    }

    return try {
        ProcessBuilder("node", *arguments).directory(root).redirectError(ProcessBuilder.Redirect.INHERIT).apply(set).start()
    } catch (missing: IOException) {
        assumeTrue("Node is not here", System.getenv("CI") == "true")
        throw missing
    }
}
