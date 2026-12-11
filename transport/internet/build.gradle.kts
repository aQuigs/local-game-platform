plugins {
    id("gamenight.kotlin-module")
}

dependencies {
    api(project(":transport:socket"))

    // Routers are spoken to over HTTP
    implementation(libs.ktor.client.cio)
    // And the relay over SSH
    implementation(libs.jsch)

    testImplementation(testFixtures(project(":platform")))
    // The page, which seals a line too
    testImplementation(testFixtures(project(":transport:lan")))
    testImplementation(testFixtures(project(":transport:socket")))
    testImplementation(libs.sshd.core)
}
