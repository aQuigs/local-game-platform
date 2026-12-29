pluginManagement {
    includeBuild("build-logic")

    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "local-game-platform"
include(":app", ":platform", ":table", ":transport:socket", ":transport:lan", ":transport:internet", ":device", ":iphone", ":iphone:app", ":tools:alike", ":tools:guest", ":tools:host", ":tools:nights", ":tools:recorder", ":tools:saves")

// Every game is a folder of its own, so that a new one need not be listed
rootDir.resolve("games").list { games, name -> games.resolve("$name/build.gradle.kts").exists() }?.forEach { include(":games:$it") }
