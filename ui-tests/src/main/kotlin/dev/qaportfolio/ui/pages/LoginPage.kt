package dev.qaportfolio.ui.pages

import com.codeborne.selenide.Condition.disabled
import com.codeborne.selenide.Condition.exactText
import com.codeborne.selenide.Condition.visible
import com.codeborne.selenide.Selenide.element
import com.codeborne.selenide.SetValueOptions.withText
import dev.qaportfolio.ui.api.ShopUser
import io.qameta.allure.Step

class LoginPage {
    private val email = element("#email")
    private val password = element("#password")
    private val submit = element("#loginButton")
    private val error = element(".error")

    /** The password never reaches the report: [ShopUser] prints without it and Selenide logs the typed value masked. */
    @Step("Log in as {user}")
    fun logIn(user: ShopUser) {
        email.setValue(user.email)
        password.setValue(withText(user.password).sensitive())
        submit.click()
    }

    @Step("Type only the e-mail '{email}'")
    fun typeEmail(email: String) {
        this.email.setValue(email)
    }

    @Step("Check the login error '{message}'")
    fun shouldShowError(message: String) {
        error.shouldBe(visible).shouldHave(exactText(message))
    }

    @Step("Check that the login button is disabled")
    fun submitShouldBeDisabled() {
        submit.shouldBe(disabled)
    }

    companion object {
        const val PATH = "/#/login"

        @Step("Open the login page")
        fun open(): LoginPage {
            Shop.openAnonymous(PATH)
            return LoginPage()
        }
    }
}
