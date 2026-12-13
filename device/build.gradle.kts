plugins {
    alias(libs.plugins.android.library)
    id("gamenight.android-module")
}

android {
    namespace = "com.sqftware.gamenight.device"

    sourceSets.named("main") { res.srcDirs(rootDir.resolve("sounds"), rootDir.resolve("games/quickhands/skin/sounds")) }
}

dependencies {
    api(project(":transport:lan"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.play.app.update)
}
