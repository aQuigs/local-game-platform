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
include(":app", ":platform", ":cards", ":transport:socket", ":transport:lan", ":transport:internet", ":device", ":tools:guest", ":tools:host", ":tools:nights")
include(":games:blackjack")
include(":games:bs")
include(":games:catalog")
include(":games:euchre")
include(":games:fs")
include(":games:gofish")
include(":games:golf")
include(":games:hearts")
include(":games:kings")
include(":games:liarsdice")
include(":games:oldmaid")
include(":games:open")
include(":games:ratscrew")
include(":games:rummy")
include(":games:shithead")
include(":games:slapjack")
include(":games:snap")
include(":games:spades")
include(":games:speed")
include(":games:spoons")
include(":games:war")
include(":games:whist")
include(":games:yahtzee")
