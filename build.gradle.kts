// Every plugin is named here once, so they all load together and the modules share one copy of each
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    id("gamenight.android-module") apply false
    id("gamenight.kotlin-module") apply false
}

// The unit tests in the parts that CI runs side by side: the games in as many as it lists, then the rest but for the app's and
// the catalog's. Those are listed there by name, the catalog's beside the build, which also has every game to compile
val gameParts = providers.fileContents(layout.projectDirectory.file(".github/android_ci_parts.json")).asText.get().split("testGames").size - 1
val (games, others) = subprojects.filter { it.buildFile.exists() && it.path !in listOf(":app", ":games:catalog") }.sortedBy { it.path }.partition { it.parent?.path == ":games" }

// Over a third of the games' test time is these ten's, slowest first, so they are dealt out before the rest
val slowest = listOf("roulette", "risk", "barrelofmonkeys", "baccarat", "craps", "spoons", "darktower", "phase10", "mahjong", "boggle").map { project(":games:$it") }
val dealt = slowest + (games - slowest)

fun testsOf(part: String, modules: List<Project>) = tasks.register("test$part") {
    dependsOn(modules.map { "${it.path}:testDebugUnitTest" })
}

repeat(gameParts) { part -> testsOf("Games${part + 1}", dealt.filterIndexed { index, _ -> index % gameParts == part }) }
testsOf("Others", others)
