plugins {
    `java-library`
    id("portfolio.test-conventions")
    alias(libs.plugins.openapi.generator)
}

val generatedModelsDir = layout.buildDirectory.dir("generated/openapi")

// DTOs are generated from the specification committed to this repository:
// the build never downloads a contract from a running service.
openApiGenerate {
    generatorName.set("kotlin")
    inputSpec.set(
        layout.projectDirectory
            .file("src/main/resources/openapi/petstore.json")
            .asFile.path,
    )
    outputDir.set(generatedModelsDir)
    modelPackage.set("dev.qaportfolio.api.petstore.model")
    globalProperties.set(mapOf("models" to "", "modelDocs" to "false", "modelTests" to "false"))
    configOptions.set(
        mapOf(
            "serializationLibrary" to "jackson",
            "dateLibrary" to "java8",
            "enumPropertyNaming" to "UPPERCASE",
        ),
    )
}

kotlin.sourceSets.main {
    kotlin.srcDir(tasks.openApiGenerate.flatMap { it.outputDir.dir("src/main/kotlin") })
}

ktlint {
    filter {
        exclude { it.file.startsWith(generatedModelsDir.get().asFile) }
    }
}

dependencies {
    api(project(":core"))

    testImplementation(libs.restAssured.json.schema.validator)
}
