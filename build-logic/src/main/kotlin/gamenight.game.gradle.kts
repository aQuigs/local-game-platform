// One game's rules, which know nothing but what rules are written in.

plugins {
    id("gamenight.shared-module")
    // A game that is under way is kept as its state, which an update can go on from
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies { api(project(":table")) }
        jvmTest.dependencies { implementation(project.dependencies.testFixtures(project(":table"))) }
    }
}

// See leaveToCiWhenQuick
tasks.withType<Test>().configureEach {
    systemProperty("quick", providers.gradleProperty("quick").isPresent)
}
