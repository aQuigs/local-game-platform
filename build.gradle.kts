// Every plugin is named here once, so they all load together and the modules share one copy of each
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    id("gamenight.android-module") apply false
    id("gamenight.kotlin-module") apply false
}

// The unit tests in the parts that CI runs side by side: the games in as many as it lists, then all but the app's
val gameParts = providers.fileContents(layout.projectDirectory.file(".github/android_ci_parts.json")).asText.get().split("testGames").size - 1
val (games, others) = subprojects.filter { it.buildFile.exists() && it.path != ":app" }.sortedBy { it.path }.partition { it.parent?.path == ":games" }

fun testsOf(part: String, modules: List<Project>) = tasks.register("test$part") {
    dependsOn(modules.map { "${it.path}:testDebugUnitTest" })
}

repeat(gameParts) { part -> testsOf("Games${part + 1}", games.filterIndexed { index, _ -> index % gameParts == part }) }
testsOf("Others", others)
