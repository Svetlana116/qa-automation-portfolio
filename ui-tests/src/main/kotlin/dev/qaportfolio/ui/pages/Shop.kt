package dev.qaportfolio.ui.pages

import com.codeborne.selenide.Selenide
import com.codeborne.selenide.WebDriverRunner
import dev.qaportfolio.ui.api.ShopSession
import io.qameta.allure.Step
import org.openqa.selenium.Cookie
import org.openqa.selenium.JavascriptExecutor

/** Entry points into the shop: how a test gets a browser on the right page in the right state. */
object Shop {
    /** A tiny static resource of the same origin: enough to set cookies and storage before the application starts. */
    private const val BLANK_PAGE = "/robots.txt"

    @Step("Open the shop as an anonymous visitor at '{path}'")
    fun openAnonymous(path: String = "/") {
        Selenide.open(BLANK_PAGE)
        dismissOverlays()
        Selenide.open(path)
    }

    @Step("Open the shop as a logged-in customer at '{path}'")
    fun openLoggedIn(
        session: ShopSession,
        path: String = "/",
    ) {
        Selenide.open(BLANK_PAGE)
        dismissOverlays()
        // The same three places the front end writes to after a successful login.
        // Selenide's storage command interpolates its value into the public Allure step name.
        // Pass the session only as a WebDriver argument, never as reportable step text.
        val browser = WebDriverRunner.getWebDriver() as JavascriptExecutor
        browser.executeScript("window.localStorage.setItem('token', arguments[0]);", session.token)
        Selenide.sessionStorage().setItem("bid", session.basketId.toString())
        addCookie("token", session.token)
        Selenide.open(path)
    }

    /**
     * The welcome banner and the cookie notice cover the page on a first visit. They are not what
     * these tests verify, so they are switched off the way the application itself remembers them.
     */
    private fun dismissOverlays() {
        addCookie("welcomebanner_status", "dismiss")
        addCookie("cookieconsent_status", "dismiss")
    }

    private fun addCookie(
        name: String,
        value: String,
    ) {
        WebDriverRunner.getWebDriver().manage().addCookie(Cookie(name, value, "/"))
    }
}
