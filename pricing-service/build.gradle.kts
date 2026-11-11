import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("portfolio.kotlin-conventions")
    id("org.jetbrains.kotlin.plugin.spring")
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation(kotlin("reflect"))

    runtimeOnly("org.postgresql:postgresql")
}

// A fixed file name keeps the Dockerfile and the Testcontainers image build independent of the project version.
tasks.bootJar {
    archiveFileName.set("pricing-service.jar")
}

tasks.jar {
    enabled = false
}
