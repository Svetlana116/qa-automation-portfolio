plugins {
    `java-library`
    id("portfolio.test-conventions")
    alias(libs.plugins.test.retry)
}

dependencies {
    api(project(":core"))
    api(libs.selenide)

    implementation(libs.allure.selenide)
}

tasks.test {
    // Local debugging: ./gradlew :ui-tests:test -Pbrowser=firefox -Pheadless=false
    listOf("browser", "headless").forEach { name ->
        providers.gradleProperty(name).orNull?.let { systemProperty(name, it) }
    }

    // Browser tests are the only ones allowed a retry, and only one: a test that passes on the
    // second attempt is shown as flaky in the Allure report instead of being hidden.
    retry {
        maxRetries.set(1)
        maxFailures.set(3)
        failOnPassedAfterRetry.set(false)
    }
}
