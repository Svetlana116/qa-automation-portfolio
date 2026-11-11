package dev.qaportfolio.core.config

import java.time.Duration
import java.util.Properties

/**
 * Single entry point for test configuration.
 *
 * A key such as `petstore.base.url` is resolved in a fixed, documented order:
 * 1. JVM system property `petstore.base.url`
 * 2. environment variable `PETSTORE_BASE_URL`
 * 3. `application.properties` on the test classpath
 *
 * There is no default hidden in code: a key that is missing everywhere fails fast
 * with a message naming all three places, instead of silently pointing tests somewhere else.
 */
class TestConfig internal constructor(
    private val systemProperty: (String) -> String?,
    private val environmentVariable: (String) -> String?,
    private val fileProperties: Properties,
) {
    fun find(key: String): String? =
        sequenceOf(
            systemProperty(key),
            environmentVariable(environmentName(key)),
            fileProperties.getProperty(key),
        ).firstOrNull { !it.isNullOrBlank() }?.trim()

    fun string(key: String): String =
        find(key) ?: throw MissingConfigException(
            "Config key '$key' is not set. Provide it as -D$key=..., as environment variable " +
                "${environmentName(key)}, or in $PROPERTIES_FILE.",
        )

    fun int(key: String): Int = parse(key, "an integer", String::toIntOrNull)

    fun boolean(key: String): Boolean = parse(key, "true or false", String::toBooleanStrictOrNull)

    fun duration(key: String): Duration =
        parse(key, "an ISO-8601 duration such as PT10S") { runCatching { Duration.parse(it) }.getOrNull() }

    private fun <T : Any> parse(
        key: String,
        expected: String,
        parser: (String) -> T?,
    ): T {
        val raw = string(key)
        return parser(raw) ?: throw InvalidConfigException("Config key '$key' must be $expected, but was '$raw'.")
    }

    companion object {
        const val PROPERTIES_FILE = "application.properties"

        /** Configuration of the current test JVM, loaded once. */
        val default: TestConfig by lazy {
            TestConfig(System::getProperty, System::getenv, loadProperties(PROPERTIES_FILE))
        }

        /** `petstore.base-url` -> `PETSTORE_BASE_URL` */
        fun environmentName(key: String): String = key.uppercase().replace('.', '_').replace('-', '_')

        private fun loadProperties(resource: String): Properties =
            Properties().apply {
                Thread
                    .currentThread()
                    .contextClassLoader
                    .getResourceAsStream(resource)
                    ?.use(::load)
            }
    }
}

class MissingConfigException(
    message: String,
) : IllegalStateException(message)

class InvalidConfigException(
    message: String,
) : IllegalStateException(message)
