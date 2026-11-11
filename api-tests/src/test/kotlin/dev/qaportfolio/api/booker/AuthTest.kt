package dev.qaportfolio.api.booker

import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import org.hamcrest.Matchers.blankOrNullString
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.not
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test

@Epic("API")
@Feature("Restful-Booker: authorization")
@Story("Token")
@Owner("qa-portfolio")
class AuthTest {
    private val auth = AuthController()

    @Test
    @Severity(SeverityLevel.BLOCKER)
    fun `valid credentials give a token`() {
        auth
            .createToken(AuthController.configuredCredentials())
            .statusCode(200)
            .body("token", not(blankOrNullString()))
    }

    @Test
    @Severity(SeverityLevel.CRITICAL)
    fun `wrong password gives no token`() {
        val wrongPassword = AuthController.configuredCredentials().copy(password = "not-the-password")

        // The service reports bad credentials in the body of a 200 response; this is its documented behaviour.
        auth
            .createToken(wrongPassword)
            .statusCode(200)
            .body("token", nullValue())
            .body("reason", equalTo("Bad credentials"))
    }
}
