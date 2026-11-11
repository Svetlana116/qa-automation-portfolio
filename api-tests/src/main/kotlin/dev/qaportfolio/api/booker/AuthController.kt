package dev.qaportfolio.api.booker

import dev.qaportfolio.core.config.TestConfig
import dev.qaportfolio.core.http.ApiClient
import io.qameta.allure.Step
import io.restassured.response.ValidatableResponse

class AuthController(
    baseUrl: String = TestConfig.default.string("booker.base.url"),
) : ApiClient(baseUrl) {
    @Step("Request an auth token")
    fun createToken(credentials: Credentials): ValidatableResponse = request().body(credentials).post(BookerEndpoint.AUTH.path).then()

    /** Token of the configured user; fails if the service does not issue one. */
    fun tokenOfConfiguredUser(): String =
        createToken(configuredCredentials())
            .statusCode(200)
            .extract()
            .path<String?>("token")
            ?: error("Restful-Booker did not issue a token for the configured user")

    companion object {
        fun configuredCredentials() =
            Credentials(
                username = TestConfig.default.string("booker.username"),
                password = TestConfig.default.string("booker.password"),
            )
    }
}
