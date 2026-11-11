package dev.qaportfolio.microservice.scenario

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.streams.asSequence

/** Finds and parses scenario files. Adding a file to the directory adds a test; no code changes are needed. */
object ScenarioLoader {
    private val yaml: ObjectMapper =
        ObjectMapper(YAMLFactory())
            .registerKotlinModule()
            .registerModule(JavaTimeModule())
            // Money must never pass through binary floating point.
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            // A misspelled key is an error, not a silently ignored expectation.
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)

    /** Loads every `*.yaml` under the classpath directory [root], sorted by path. */
    fun loadAll(root: String): List<ScenarioFile> {
        val url =
            Thread.currentThread().contextClassLoader.getResource(root)
                ?: error("Scenario directory '$root' is not on the classpath")
        val directory = Path.of(url.toURI())
        return Files.walk(directory).use { paths ->
            paths
                .asSequence()
                .filter { Files.isRegularFile(it) && it.extension == "yaml" }
                .sortedBy { it.invariantSeparatorsPathString }
                .map { load(it, it.relativeTo(directory).invariantSeparatorsPathString) }
                .toList()
        }
    }

    private fun load(
        file: Path,
        relativePath: String,
    ): ScenarioFile {
        val source = file.readText()
        val scenario =
            try {
                yaml.readValue(source, Scenario::class.java)
            } catch (exception: Exception) {
                throw IllegalArgumentException("Scenario file '$relativePath' is malformed: ${exception.message}", exception)
            }
        validate(scenario, relativePath)
        return ScenarioFile(relativePath, source, scenario)
    }

    /** Rejects scenario files that could not fail for the right reason. */
    private fun validate(
        scenario: Scenario,
        path: String,
    ) {
        val expect = scenario.expect
        if (expect.status == 200) {
            val quote = requireNotNull(expect.quote) { "'$path': a 200 scenario must state the expected quote" }
            // The total is derivable from the other amounts; checking it here catches arithmetic slips
            // in the file itself before they are blamed on the service.
            val derivedTotal = quote.subtotal - quote.discount + quote.tax + quote.shipping
            require(quote.total.compareTo(derivedTotal) == 0) {
                "'$path': expected total ${quote.total} is inconsistent with the other amounts " +
                    "(subtotal - discount + tax + shipping = $derivedTotal)"
            }
        } else {
            require(expect.quote == null) { "'$path': an error scenario must not state a quote" }
            requireNotNull(expect.error) { "'$path': an error scenario must state the expected error code" }
        }
    }
}
