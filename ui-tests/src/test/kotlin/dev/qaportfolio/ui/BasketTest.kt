package dev.qaportfolio.ui

import com.codeborne.selenide.Condition.text
import dev.qaportfolio.ui.Catalog.APPLE_JUICE
import dev.qaportfolio.ui.Catalog.APPLE_POMACE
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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.math.BigDecimal

@Epic("UI")
@Feature("Basket")
@Owner("qa-portfolio")
@ExtendWith(BrowserExtension::class)
class BasketTest {
    private val api = ShopApi()
    private val header = Header()
    private val results = SearchResultsPage()

    /** Every test gets its own customer, and with it an empty basket of its own. */
    @BeforeEach
    fun openCatalogAsNewCustomer() {
        val user = api.register()
        Shop.openLoggedIn(api.login(user), SearchResultsPage.pathFor("apple"))
    }

    @Test
    @Story("Add products")
    @Severity(SeverityLevel.BLOCKER)
    fun `added products are listed in the basket with their prices and total`() {
        results.addToBasket(APPLE_JUICE.name).addToBasket(APPLE_POMACE.name)
        header.basketCounter().shouldHave(text("2"))

        val basket = header.openBasket().shouldHaveRows(2)

        basket.row(APPLE_JUICE.name).shouldHaveQuantity(1).shouldHaveUnitPrice(APPLE_JUICE.price)
        basket.row(APPLE_POMACE.name).shouldHaveQuantity(1).shouldHaveUnitPrice(APPLE_POMACE.price)
        // 1.99 + 0.89
        basket.shouldHaveTotal(BigDecimal("2.88"))
    }

    @Test
    @Story("Change quantity")
    @Severity(SeverityLevel.CRITICAL)
    fun `changing the quantity recalculates the total`() {
        results.addToBasket(APPLE_JUICE.name).addToBasket(APPLE_POMACE.name)
        val basket = header.openBasket()

        basket.row(APPLE_JUICE.name).increase().shouldHaveQuantity(2)
        // 1.99 x 2 + 0.89
        basket.shouldHaveTotal(BigDecimal("4.87"))

        basket.row(APPLE_JUICE.name).decrease().shouldHaveQuantity(1)
        // 1.99 + 0.89
        basket.shouldHaveTotal(BigDecimal("2.88"))
    }

    @Test
    @Story("Remove products")
    @Severity(SeverityLevel.CRITICAL)
    fun `removing a product leaves the others and lowers the total`() {
        results.addToBasket(APPLE_JUICE.name).addToBasket(APPLE_POMACE.name)
        val basket = header.openBasket().shouldHaveRows(2)

        basket.row(APPLE_JUICE.name).remove()

        basket.shouldHaveRows(1).shouldHaveTotal(APPLE_POMACE.price)
        basket.row(APPLE_POMACE.name).shouldHaveQuantity(1)
    }
}
