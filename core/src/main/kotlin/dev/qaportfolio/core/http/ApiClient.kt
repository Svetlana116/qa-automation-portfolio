package dev.qaportfolio.core.http

import dev.qaportfolio.core.json.Json
import io.qameta.allure.restassured.AllureRestAssured
import io.restassured.RestAssured
import io.restassured.builder.RequestSpecBuilder
import io.restassured.config.HttpClientConfig
import io.restassured.config.ObjectMapperConfig
import io.restassured.config.RestAssuredConfig
import io.restassured.http.ContentType
import io.restassured.specification.RequestSpecification
import java.time.Duration

/** A path of the system under test, relative to the client's base URL. */
interface Endpoint {
    val path: String
}

/**
 * Base class for API controllers.
 *
 * Every controller gets the same request specification: base URL, JSON by default,
 * explicit timeouts, the shared Jackson mapper, and request/response attached to the Allure report.
 * Controllers only describe *what* is called; assertions stay in tests.
 */
abstract class ApiClient(
    baseUrl: String,
    timeout: Duration = DEFAULT_TIMEOUT,
    /** Set to false for calls whose bodies carry session tokens: the report is published. */
    attachToReport: Boolean = true,
    customize: RequestSpecBuilder.() -> Unit = {},
) {
    private val specification: RequestSpecification =
        RequestSpecBuilder()
            .setBaseUri(baseUrl)
            .setContentType(ContentType.JSON)
            // Exactly "application/json": the ContentType.JSON constant expands to a list of legacy
            // media types, which stricter services answer with an error.
            .addHeader("Accept", "application/json")
            .setConfig(restAssuredConfig(timeout))
            .apply { if (attachToReport) addFilter(AllureRestAssured()) }
            .apply(customize)
            .build()

    /** Starts a new request; each call is independent of previous ones. */
    protected fun request(): RequestSpecification = RestAssured.given(specification)

    companion object {
        val DEFAULT_TIMEOUT: Duration = Duration.ofSeconds(15)

        private fun restAssuredConfig(timeout: Duration): RestAssuredConfig =
            RestAssuredConfig
                .config()
                .httpClient(
                    HttpClientConfig
                        .httpClientConfig()
                        .connectTimeout(timeout)
                        .readTimeout(timeout),
                ).objectMapperConfig(
                    ObjectMapperConfig.objectMapperConfig().jackson2ObjectMapperFactory { _, _ -> Json.mapper },
                )
    }
}
