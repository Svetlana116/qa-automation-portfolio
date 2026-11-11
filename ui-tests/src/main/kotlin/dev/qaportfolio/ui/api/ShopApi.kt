package dev.qaportfolio.ui.api

import dev.qaportfolio.core.config.TestConfig
import dev.qaportfolio.core.data.IdSequence
import dev.qaportfolio.core.http.ApiClient
import io.qameta.allure.Step

/** A shop customer created for one test. */
data class ShopUser(
    val email: String,
    val password: String,
) {
    /** Step parameters are rendered with toString(); the password must not reach the report. */
    override fun toString() = "ShopUser(email=$email)"
}

/** What the shop front end keeps after login: the JWT and the id of the user's basket. */
data class ShopSession(
    val token: String,
    val basketId: Long,
) {
    override fun toString() = "ShopSession(basketId=$basketId)"
}

data class Address(
    val fullName: String,
    val streetAddress: String,
    val city: String,
    val state: String,
    val zipCode: String,
    val country: String,
    val mobileNum: Long,
)

/**
 * Prepares state through the shop's REST API so that UI tests spend browser time only on what
 * they verify. Logging in through the form, for example, is exercised by the login tests alone.
 *
 * Requests and responses are not attached to the report: they contain passwords and session
 * tokens of the test customers, and the report is public. The steps themselves are still listed.
 */
class ShopApi(
    baseUrl: String = TestConfig.default.string("ui.base.url"),
) : ApiClient(baseUrl, attachToReport = false) {
    @Step("Register a new customer through the API")
    fun register(user: ShopUser = newUser()): ShopUser {
        request()
            .body(
                mapOf(
                    "email" to user.email,
                    "password" to user.password,
                    "passwordRepeat" to user.password,
                    "securityQuestion" to mapOf("id" to 1),
                    "securityAnswer" to "portfolio",
                ),
            ).post("/api/Users")
            .then()
            .statusCode(201)
        return user
    }

    @Step("Log in through the API")
    fun login(user: ShopUser): ShopSession {
        val authentication =
            request()
                .body(mapOf("email" to user.email, "password" to user.password))
                .post("/rest/user/login")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
        return ShopSession(
            token = authentication.getString("authentication.token"),
            basketId = authentication.getLong("authentication.bid"),
        )
    }

    @Step("Add a delivery address through the API")
    fun addAddress(
        session: ShopSession,
        address: Address,
    ): Address {
        request()
            .header("Authorization", "Bearer ${session.token}")
            .body(address)
            .post("/api/Addresss/")
            .then()
            .statusCode(201)
        return address
    }

    companion object {
        /**
         * A customer with a unique e-mail. The shop offers no way to delete an account, so users stay
         * in the (disposable) container; unique addresses keep tests and reruns independent.
         */
        fun newUser(number: Long = IdSequence.default.next()) =
            ShopUser(
                email = "buyer-$number@example.test",
                password = "Portfolio-test-$number",
            )

        fun newAddress(number: Long = IdSequence.default.next()) =
            Address(
                fullName = "Buyer $number",
                streetAddress = "1 Test Street",
                city = "Testville",
                state = "TS",
                zipCode = "10115",
                country = "Testland",
                mobileNum = 1234567890,
            )
    }
}
