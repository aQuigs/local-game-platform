plugins {
    id("gamenight.kotlin-module")
    id("org.jetbrains.kotlin.plugin.serialization")
    application
}

dependencies {
    implementation(project(":games:catalog"))
    implementation(testFixtures(project(":platform")))
    implementation(libs.kotlinx.serialization.json)
}

application {
    mainClass = "com.sqftware.gamenight.tools.saves.MainKt"
}
