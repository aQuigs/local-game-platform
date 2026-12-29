import org.gradle.api.Project
import org.gradle.api.tasks.Copy
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

/** The folders of all that comes with the app but its own pictures and sounds, whichever module has it. */
private val Project.comesWithApp get() = rootProject.subprojects.filter { !it.path.startsWith(":tools:") && it.path != ":app" }.map { it.projectDir.resolve("src/main/resources") }

/** An iPhone finds what comes with an app beside it, as the Simulator does beside a test. */
fun Project.putResourcesBesideTests() {
    val besideTest = tasks.register<Copy>("resourcesBesideTest") {
        dependsOn("linkDebugTestIosSimulatorArm64")
        from(comesWithApp)
        into(layout.buildDirectory.dir("bin/iosSimulatorArm64/debugTest"))
    }

    tasks.withType<KotlinNativeSimulatorTest>().configureEach { dependsOn(besideTest) }
}
