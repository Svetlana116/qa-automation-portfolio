plugins {
    // Version comes from buildSrc, where the Allure plugin is already on the build classpath.
    id("io.qameta.allure-report")
}

allure {
    // 2.x selects the Java-based allure-commandline runtime: no Node.js needed locally or in CI.
    version.set(libs.versions.allureReport)
}

// One report for the four Gradle test modules. The task only reads results that already exist
// (locally: after `./gradlew test`; in CI: downloaded from the test jobs), it never runs tests itself.
dependencies {
    listOf("core", "api-tests", "ui-tests", "microservice-tests").forEach { module ->
        allureReport(files(layout.projectDirectory.dir("$module/build/allure-results")))
    }
}

// When tests and the report are requested in one command, the report is built last.
tasks.named<io.qameta.allure.gradle.report.tasks.AllureReport>("allureReport") {
    // Regenerate over a report left by an earlier run instead of refusing to overwrite it.
    clean.set(true)
    mustRunAfter(":core:test", ":api-tests:test", ":ui-tests:test", ":microservice-tests:test")
}
