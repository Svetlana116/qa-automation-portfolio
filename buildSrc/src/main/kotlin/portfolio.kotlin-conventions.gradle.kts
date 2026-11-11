// Shared Kotlin/JVM setup: toolchain from the version catalog and a single code style check.
plugins {
    kotlin("jvm")
    id("org.jlleitschuh.gradle.ktlint")
}

val libs = the<VersionCatalogsExtension>().named("libs")

kotlin {
    jvmToolchain(libs.findVersion("jdk").get().requiredVersion.toInt())
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}
