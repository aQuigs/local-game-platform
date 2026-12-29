import org.gradle.api.Project
import org.gradle.api.file.CopySpec
import org.gradle.api.tasks.Copy
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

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

/** An iPhone finds what comes with an app beside it, as the Simulator does beside a test: what the modules have, and whatever [more] a test asks for. */
fun Project.putResourcesBesideTests(more: CopySpec.() -> Unit = {}) {
    val besideTest = tasks.register<Copy>("resourcesBesideTest") {
        dependsOn("linkDebugTestIosSimulatorArm64")
        comesWithModules(project)
        more()
        into(layout.buildDirectory.dir("bin/iosSimulatorArm64/debugTest"))
    }

    tasks.withType<KotlinNativeSimulatorTest>().configureEach { dependsOn(besideTest) }
}
