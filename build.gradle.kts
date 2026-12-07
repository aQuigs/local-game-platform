// Every plugin is named here once, so they all load together and the modules share one copy of each
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    id("gamenight.android-module") apply false
    id("gamenight.kotlin-module") apply false
}
