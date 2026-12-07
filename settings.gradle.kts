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
include(":app", ":platform", ":cards", ":games:war", ":games:shithead", ":transport:lan", ":device", ":tools:guest", ":tools:host", ":tools:nights")
