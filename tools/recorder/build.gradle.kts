plugins {
    id("gamenight.kotlin-module")
    application
}

dependencies {
    implementation(project(":games:catalog"))
    implementation(libs.kotlinx.serialization.json)
}

application {
    mainClass = "com.sqftware.gamenight.tools.recorder.MainKt"
}
