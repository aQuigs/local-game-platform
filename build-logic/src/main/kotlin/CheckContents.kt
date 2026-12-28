import java.util.zip.ZipFile
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Fails where an [apk] holds a file twice, or more than [limit] megabytes besides its code, as nothing else tells how large an app has become. And where it holds much
 * less, for a limit left high after an app has shrunk lets the next few games grow it back without a word.
 */
abstract class CheckContents : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apk: DirectoryProperty

    @get:Input
    abstract val limit: Property<Int>

    @TaskAction
    fun checkApk() {
        // Not the licenses, of which many libraries have the same one
        val files = ZipFile(apk.asFileTree.matching { include("*.apk") }.singleFile).use { it.entries().toList() }.filterNot { it.name.endsWith(".dex") || it.name.startsWith("META-INF/") }
        val twice = files.groupBy { it.crc to it.size }.values.filter { it.size > 1 }
        val megabytes = files.sumOf { it.compressedSize } / 1e6
        val held = "The app holds %.1f MB besides its code, of the %d it may".format(megabytes, limit.get())

        logger.lifecycle(held)
        check(twice.isEmpty()) { "The app holds ${twice.size} files more than once, so have one copy read wherever it is needed:\n" + twice.take(10).joinToString("\n") { same -> same.joinToString(" = ") { it.name } } }
        check(megabytes <= limit.get()) { "$held. Shrink what was added, as the new-game skill says of art. For what is left, raise the limit, and say why in the PR" }
        check(megabytes > limit.get() - SPARE) { "$held. Lower the limit to ${megabytes.toInt() + 2}, for what was saved to stay so" }
    }

    private companion object {
        /** So many megabytes at most are there to grow into: a few games of drawings, or one of a few scans. */
        const val SPARE = 3
    }
}
