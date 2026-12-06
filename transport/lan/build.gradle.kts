plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    api(project(":platform"))

    // One library for both ends: the host's server, and the client a guest's phone reaches it with
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.websockets)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.websockets)

    testImplementation(testFixtures(project(":platform")))
}
