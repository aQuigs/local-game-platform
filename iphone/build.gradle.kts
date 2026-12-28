plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

putResourcesBesideTests()

// The ports on an iPhone, as the module device has them on Android
kotlin {
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies { api(project(":transport:lan")) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
