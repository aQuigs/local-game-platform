import org.gradle.api.Project
import org.gradle.api.file.CopySpec
import org.gradle.api.tasks.Copy
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTargetWithTests
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeHostTest
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest

/** What the modules have for the app, by its path there. */
private fun CopySpec.comesWithModules(project: Project) {
    from(project.rootProject.subprojects.filter { !it.path.startsWith(":tools:") && it.path != ":app" }.map { it.projectDir.resolve("src/main/resources") })
}

/** All that comes with the app on an iPhone: that, and the app's own pictures, fonts and sounds. */
fun CopySpec.comesWithApp(project: Project) {
    val root = project.rootProject

    comesWithModules(project)
    from(root.file("app/src/main/res")) {
        include("drawable/**", "drawable-nodpi/**", "raw/**", "font/**")
        into("res")
    }
    comesWithRecordings(project)
}

fun CopySpec.comesWithRecordings(project: Project) {
    from(project.rootProject.file("sounds/raw")) { into("res/raw") }
}

/** A test finds what comes with the app beside itself, as an app on an iPhone does: what the modules have, and whatever [more] it asks for. */
fun Project.putResourcesBesideTests(more: CopySpec.() -> Unit = {}) {
    extensions.getByType<KotlinMultiplatformExtension>().targets.withType<KotlinNativeTargetWithTests<*>>().all {
        val target = name.replaceFirstChar { it.uppercase() }
        val folder = layout.buildDirectory.dir("bin/$name/debugTest")
        val besideTest = tasks.register<Copy>("resourcesBeside${target}Test") {
            dependsOn("linkDebugTest$target")
            comesWithModules(project)
            more()
            into(folder)
        }

        tasks.named<KotlinNativeTest>("${name}Test") {
            dependsOn(besideTest)
            // On Linux, it looks where it was started
            if (this is KotlinNativeHostTest) workingDir = folder.get().asFile.path
        }
    }
}
