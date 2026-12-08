plugins {
    alias(libs.plugins.android.library)
    id("gamenight.android-module")
}

android {
    namespace = "com.sqftware.gamenight.device"
}

dependencies {
    api(project(":transport:lan"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.play.app.update)
}
