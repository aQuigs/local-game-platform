// Every plugin is named here once, so they all load together and the modules share one copy of each
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    id("gamenight.android-module") apply false
    id("gamenight.kotlin-module") apply false
}

// The unit tests in the parts that CI runs side by side: the games in as many as it lists, then the rest, but for the modules it names, and iphone, whose tests take a Mac
val parts = providers.fileContents(layout.projectDirectory.file(".github/android_ci_parts.json")).asText.get()
val gameParts = parts.split("testGames").size - 1
val (games, others) = subprojects.filter { it.buildFile.exists() && !it.path.startsWith(":iphone") && "${it.path}:testDebugUnitTest" !in parts }.partition { it.parent?.path == ":games" }

fun testsOf(part: String, modules: List<Project>, vararg tests: String) = tasks.register("test$part") {
    dependsOn(modules.flatMap { module -> tests.map { "${module.path}:$it" } })
}

// By its name alone, or a game added would move others to a part whose cache has none of their results. The number before it is one that spreads the slowest evenly
repeat(gameParts) { part -> testsOf("Games${part + 1}", games.filter { "9${it.name}".hashCode().mod(gameParts) == part }, "testDebugUnitTest", "testAcrossDevices") }
testsOf("Others", others, "testDebugUnitTest")

tasks.register("testOnIphone") {
    description = "Runs in the iPhone Simulator whatever has tests for it, which takes a Mac with Xcode, but for :iphone, whose tests take an iPhone that is on."
    dependsOn(subprojects.filter { it.path != ":iphone" }.filter { listOf("commonTest", "nativeTest", "iosTest").any { tests -> it.file("src/$tests").exists() } }.map { "${it.path}:iosSimulatorArm64Test" })
}
