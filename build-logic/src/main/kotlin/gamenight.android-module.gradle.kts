import com.android.build.api.dsl.CommonExtension
import java.time.Duration

// What the app and its Android libraries have in common.

pluginManager.withPlugin("com.android.base") {
    extensions.configure<CommonExtension>("android") {
        // Compose 1.13 compiles only against 37.1 or later; a minor SDK level adds APIs without changing runtime behavior
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }

        // Android 14: the first that can stop a lookup of a table that never answers, which otherwise blocks every later one
        defaultConfig.minSdk = 34

        // Takes as long as linting the app itself, and finds little
        lint.ignoreTestSources = true

        compileOptions.sourceCompatibility = JavaVersion.VERSION_17
        compileOptions.targetCompatibility = JavaVersion.VERSION_17
    }
}

// A test that hangs would otherwise hold a CI run for hours. The app's take about six minutes on a slow runner
tasks.withType<Test>().configureEach {
    timeout = Duration.ofMinutes(15)
    // Many test JVMs run at once, and the default collector would have each use every core
    jvmArgs("-XX:+UseSerialGC")
}
