plugins {
    id("gamenight.shared-module")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":transport:socket"))
            // The relay is spoken to over a socket of its own
            implementation(libs.ktor.network)
        }

        // Routers are spoken to over HTTP
        jvmMain.dependencies { implementation(libs.ktor.client.cio) }

        jvmTest.dependencies {
            implementation(project.dependencies.testFixtures(project(":platform")))
            // The page, which seals a line too
            implementation(project.dependencies.testFixtures(project(":transport:lan")))
            implementation(project.dependencies.testFixtures(project(":transport:socket")))
            implementation(libs.sshd.core)
        }
    }
}
