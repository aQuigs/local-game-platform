import java.time.Duration
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType

fun Project.limitTests() = tasks.withType<Test>().configureEach {
    // One that hangs would otherwise hold a CI run for hours. The app's take about six minutes on a slow runner
    timeout.set(Duration.ofMinutes(15))
    // Many test JVMs run at once, and the default collector would have each use every core
    jvmArgs("-XX:+UseSerialGC")
}
