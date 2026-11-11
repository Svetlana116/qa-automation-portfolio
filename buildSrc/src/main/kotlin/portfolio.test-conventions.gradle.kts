// Shared test setup: JUnit Platform, Allure results per module, and the demo-failure switch.
plugins {
    id("portfolio.kotlin-conventions")
    id("io.qameta.allure-adapter")
}

val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    "testImplementation"(platform(libs.findLibrary("junit-bom").get()))
    "testImplementation"(libs.findLibrary("junit-jupiter").get())
    "testImplementation"(libs.findLibrary("assertj-core").get())
    "testRuntimeOnly"(libs.findLibrary("junit-platform-launcher").get())
    "testRuntimeOnly"(libs.findLibrary("logback-classic").get())
}

allure {
    adapter {
        allureJavaVersion.set(libs.findVersion("allureJava").get().requiredVersion)
        frameworks {
            jupiter {
                enabled.set(true)
            }
        }
    }
}

// Tests tagged "demo-failure" fail on purpose to showcase a red report.
// They run only when explicitly requested: ./gradlew test -PdemoFailure=true
val demoFailureRequested = providers.gradleProperty("demoFailure").map(String::toBoolean).getOrElse(false)

interface FileOperations {
    @get:Inject
    val fs: FileSystemOperations
}

val fileOperations = objects.newInstance<FileOperations>()
val allureResultsDir = layout.buildDirectory.dir("allure-results")

tasks.withType<Test>().configureEach {
    // These tests exercise running systems whose state Gradle cannot see, so a previous result
    // says nothing about now: asking for tests always runs them, never restores them from a cache.
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }

    // The Allure adapter appends to its results directory; without this a rerun
    // would report the previous run's tests a second time.
    doFirst {
        fileOperations.fs.delete { delete(allureResultsDir) }
    }
    useJUnitPlatform {
        if (!demoFailureRequested) {
            excludeTags("demo-failure")
        }
    }
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
