plugins {
    `java-library`
    id("portfolio.test-conventions")
}

dependencies {
    api(platform(libs.junit.bom))
    api(platform(libs.jackson.bom))
    api(platform(libs.allure.bom))

    // Exposed to test modules: they build requests, steps and extensions on top of these.
    api(libs.restAssured)
    api(libs.allure.java.commons)
    api(libs.jackson.module.kotlin)
    api(libs.junit.jupiter.api)

    implementation(libs.allure.rest.assured)
    implementation(libs.jackson.datatype.jsr310)
    implementation(libs.slf4j.api)
}
