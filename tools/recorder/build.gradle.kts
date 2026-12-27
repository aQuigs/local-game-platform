plugins {
    id("gamenight.kotlin-module")
    application
}

dependencies {
    implementation(project(":games:catalog"))
    implementation(testFixtures(project(":platform")))
    implementation(project(":transport:socket"))
    implementation(libs.kotlinx.serialization.json)
}

application {
    mainClass = "com.sqftware.gamenight.tools.recorder.MainKt"
    // Suits and quotes, wherever it is run from
    applicationDefaultJvmArgs = listOf("-Dstdout.encoding=UTF-8")
}
