plugins {
    id("org.jetbrains.kotlin.multiplatform")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

val nameResources = tasks.register<NameResources>("nameResources") {
    resources = rootDir.resolve("app/src/main/res")
    written = layout.buildDirectory.dir("generated/resources")
}

// The app on an iPhone, with its screens as they are on Android. Apart from the ports, for their tests not to wait for all of that to be linked
kotlin {
    for (phone in listOf(iosArm64(), iosSimulatorArm64())) phone.binaries.executable {
        baseName = "GameNight"
        entryPoint = "com.sqftware.gamenight.iphone.main"
        // Some of it came with iOS 26, and an iPhone of before would not open the app for want of that
        linkerOpts("-weak_framework", "BackgroundTasks")
    }

    sourceSets {
        iosMain {
            kotlin.srcDir(rootDir.resolve("app/src/main/kotlin"))
            kotlin.srcDir(nameResources)
        }

        commonMain.dependencies {
            implementation(project(":iphone"))
            implementation(project(":transport:internet"))
            implementation(project(":games:catalog"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(libs.compose.material3)
            implementation(compose.ui)
            implementation(libs.compose.ui.backhandler)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.lifecycle.runtime.compose)
        }
    }
}

// An app is a folder with its program and all its files, so it takes no Xcode project to make one
tasks.register<Sync>("simulatorApp") {
    val program = kotlin.iosSimulatorArm64().binaries.getExecutable("debug")

    dependsOn(program.linkTaskProvider)
    into(layout.buildDirectory.dir("GameNight.app"))
    from(program.outputDirectory) {
        include("GameNight.kexe")
        rename { "GameNight" }
    }
    from("src/iosMain/Info.plist") { expand("version" to "0.1.0", "build" to "1") }
    comesWithApp(project)
}
