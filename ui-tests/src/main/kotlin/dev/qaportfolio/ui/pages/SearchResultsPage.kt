package dev.qaportfolio.ui.pages

import com.codeborne.selenide.CollectionCondition.exactTextsCaseSensitiveInAnyOrder
import com.codeborne.selenide.CollectionCondition.size
import com.codeborne.selenide.Condition.exactText
import com.codeborne.selenide.Condition.text
import com.codeborne.selenide.Condition.visible
import com.codeborne.selenide.Selenide.element
import com.codeborne.selenide.Selenide.elements
import io.qameta.allure.Step

class SearchResultsPage {
    private val searchedValue = element("#searchValue")
    private val products = elements("article.product")
    private val productNames = elements("article.product .name")
    private val emptyStateTitle = element(".noResultText")
    private val notification = element("simple-snack-bar")

    @Step("Check that the results are for '{query}'")
    fun shouldBeFor(query: String): SearchResultsPage {
        searchedValue.shouldHave(exactText(query))
        return this
    }

    @Step("Check that exactly these products are found: {names}")
    fun shouldShowProducts(vararg names: String): SearchResultsPage {
        productNames.shouldHave(exactTextsCaseSensitiveInAnyOrder(*names))
        return this
    }

    @Step("Check that nothing is found")
    fun shouldShowNoResults(): SearchResultsPage {
        emptyStateTitle.shouldBe(visible).shouldHave(exactText("No results found"))
        products.shouldHave(size(0))
        return this
    }

    @Step("Add '{productName}' to the basket")
    fun addToBasket(productName: String): SearchResultsPage {
        products
            .findBy(text(productName))
            .find("button[aria-label='Add to Basket']")
            .click()
        // The confirmation appears when the server has stored the item; waiting for it replaces any sleep.
        notification.shouldHave(text(productName))
        return this
    }

    companion object {
        /** Address of the results page for [query], for tests that start there. */
        fun pathFor(query: String) = "/#/search?q=$query"
    }
}
