package dev.qaportfolio.ui

import com.codeborne.selenide.Selenide.webdriver
import com.codeborne.selenide.WebDriverConditions.urlContaining
import dev.qaportfolio.ui.api.ShopApi
import dev.qaportfolio.ui.browser.BrowserExtension
import dev.qaportfolio.ui.pages.Header
import dev.qaportfolio.ui.pages.LoginPage
import dev.qaportfolio.ui.pages.Shop
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@Epic("UI")
@Feature("Login")
@Owner("qa-portfolio")
@ExtendWith(BrowserExtension::class)
class LoginTest {
    private val api = ShopApi()
    private val header = Header()

    @Test
    @Story("Successful login")
    @Severity(SeverityLevel.BLOCKER)
    fun `registered customer logs in through the form`() {
        val user = api.register()

        LoginPage.open().logIn(user)

        webdriver().shouldHave(urlContaining("/search"))
        header.shouldBeLoggedInAs(user.email)
    }

    @Test
    @Story("Rejected login")
    @Severity(SeverityLevel.CRITICAL)
    fun `wrong password shows an error and keeps the visitor anonymous`() {
        val user = api.register()
        val login = LoginPage.open()

        login.logIn(user.copy(password = "not-${user.password}"))

        login.shouldShowError("Invalid email or password.")
        webdriver().shouldHave(urlContaining(LoginPage.PATH))
        header.shouldBeAnonymous()
    }

    @Test
    @Story("Rejected login")
    @Severity(SeverityLevel.NORMAL)
    fun `login button stays disabled until a password is typed`() {
        val login = LoginPage.open()

        login.typeEmail(ShopApi.newUser().email)

        login.submitShouldBeDisabled()
    }

    @Test
    @Story("Logout")
    @Severity(SeverityLevel.CRITICAL)
    fun `logged-in customer can log out`() {
        val user = api.register()
        Shop.openLoggedIn(api.login(user))
        header.shouldBeLoggedInAs(user.email)

        header.logOut()

        header.shouldBeAnonymous()
    }
}
