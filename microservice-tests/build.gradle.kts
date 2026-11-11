plugins {
    `java-library`
    id("portfolio.test-conventions")
}

dependencies {
    api(project(":core"))

    implementation(platform(libs.testcontainers.bom))
    implementation(libs.testcontainers.core)
    implementation(libs.testcontainers.postgresql)
    implementation(libs.wiremock)
    implementation(libs.jackson.dataformat.yaml)
    implementation(libs.assertj.core)

    runtimeOnly(libs.postgresql)
}

val pricingService = project(":pricing-service")

tasks.test {
    // The tests build the service image from this jar and Dockerfile.
    dependsOn(":pricing-service:bootJar")
    systemProperty("pricing.service.dir", pricingService.projectDir.absolutePath)
}
