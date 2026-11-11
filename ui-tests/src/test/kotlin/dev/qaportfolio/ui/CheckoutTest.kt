package dev.qaportfolio.ui

import dev.qaportfolio.ui.Catalog.APPLE_JUICE
import dev.qaportfolio.ui.api.ShopApi
import dev.qaportfolio.ui.browser.BrowserExtension
import dev.qaportfolio.ui.pages.Header
import dev.qaportfolio.ui.pages.SearchResultsPage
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
@Feature("Checkout")
@Owner("qa-portfolio")
@ExtendWith(BrowserExtension::class)
class CheckoutTest {
    private val api = ShopApi()

    @Test
    @Story("Address and delivery")
    @Severity(SeverityLevel.BLOCKER)
    fun `customer takes a basket through address and delivery to the payment step`() {
        val session = api.login(api.register())
        val address = api.addAddress(session, ShopApi.newAddress())
        Shop.openLoggedIn(session, SearchResultsPage.pathFor("apple"))
        SearchResultsPage().addToBasket(APPLE_JUICE.name)

        Header()
            .openBasket()
            .shouldHaveRows(1)
            .checkout()
            .choose(address.fullName)
            .next()
            .shouldDeliverTo(address.fullName)
            .choose("Standard Delivery")
            .next()
            .shouldBeOpen()
    }
}
