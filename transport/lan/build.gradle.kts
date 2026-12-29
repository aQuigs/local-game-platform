plugins {
    id("gamenight.shared-module")
    // A network of this machine alone, for whatever is tested over one, and what a host that is not the app sends the page
    `java-test-fixtures`
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":transport:socket"))
            implementation(libs.kotlinx.serialization.json)
        }

        commonTest.dependencies { implementation(libs.ktor.client.cio) }

        jvmTest.dependencies { implementation(project.dependencies.testFixtures(project(":platform"))) }
    }
}

dependencies {
    testFixturesApi(testFixtures(project(":transport:socket")))
    testFixturesImplementation(libs.junit)
}

putResourcesBesideTests()

// Never among the main resources, which the app would then have beside its own of the same files
tasks.processTestFixturesResources {
    from(listOf("app/src/main/res/font", "app/src/main/res/drawable-nodpi", "app/src/main/res/raw", "sounds/raw").map(rootDir::resolve)) {
        into("media")
    }
}
