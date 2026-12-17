plugins {
    id("gamenight.kotlin-module")
    application
}

dependencies {
    implementation(project(":games:catalog"))
    // It plays as the players in tests do
    implementation(testFixtures(project(":table")))
    implementation(libs.kotlinx.serialization.json)
}

application {
    mainClass = "com.sqftware.gamenight.tools.recorder.MainKt"
}
