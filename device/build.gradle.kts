plugins {
    alias(libs.plugins.android.library)
    id("gamenight.android-module")
}

android {
    namespace = "com.sqftware.gamenight.device"

    sourceSets.named("main") { res.srcDir(rootDir.resolve("sounds")) }
}

dependencies {
    api(project(":transport:lan"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.play.app.update)
    implementation(libs.play.code.scanner)
}
