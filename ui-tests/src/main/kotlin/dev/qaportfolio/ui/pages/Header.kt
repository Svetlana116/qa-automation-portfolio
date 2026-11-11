package dev.qaportfolio.ui.pages

import com.codeborne.selenide.Condition.text
import com.codeborne.selenide.Condition.visible
import com.codeborne.selenide.Selenide.element
import com.codeborne.selenide.SelenideElement
import io.qameta.allure.Step

/** The navigation bar shown on every page. */
class Header {
    private val searchToggle = element("#searchQuery button[aria-label='Open search']")
    private val searchInput = element("#searchQuery input")
    private val accountButton = element("#navbarAccount")
    private val basketButton = element("button[aria-label='Show the shopping cart']")

    // Entries of the account menu, rendered only while the menu is open.
    private val profileEntry = element("button[aria-label='Go to user profile']")
    private val loginEntry = element("#navbarLoginButton")
    private val logoutEntry = element("#navbarLogoutButton")

    @Step("Search for '{query}'")
    fun search(query: String): SearchResultsPage {
        searchToggle.click()
        searchInput.setValue(query).pressEnter()
        return SearchResultsPage()
    }

    @Step("Open the basket")
    fun openBasket(): BasketPage {
        basketButton.click()
        return BasketPage()
    }

    @Step("Log out")
    fun logOut() {
        accountButton.click()
        logoutEntry.click()
    }

    @Step("Check that the account menu belongs to '{email}'")
    fun shouldBeLoggedInAs(email: String) {
        accountButton.click()
        profileEntry.shouldHave(text(email))
        closeMenu()
    }

    @Step("Check that nobody is logged in")
    fun shouldBeAnonymous() {
        accountButton.click()
        loginEntry.shouldBe(visible)
        closeMenu()
    }

    /** Number of items shown on the basket button. */
    fun basketCounter(): SelenideElement = basketButton

    private fun closeMenu() {
        element(".cdk-overlay-backdrop").click()
    }
}
