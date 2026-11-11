package dev.qaportfolio.ui

import dev.qaportfolio.ui.browser.BrowserExtension
import dev.qaportfolio.ui.pages.Header
import dev.qaportfolio.ui.pages.Shop
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@Epic("UI")
@Feature("Product search")
@Owner("qa-portfolio")
@ExtendWith(BrowserExtension::class)
class SearchTest {
    private val header = Header()

    @ParameterizedTest(name = "query \"{0}\"")
    @Story("Matching products")
    @Severity(SeverityLevel.CRITICAL)
    @ValueSource(strings = ["apple", "APPLE"])
    fun `search finds every matching product regardless of letter case`(query: String) {
        Shop.openAnonymous()

        header
            .search(query)
            .shouldBeFor(query)
            .shouldShowProducts(*Catalog.MATCHING_APPLE.map { it.name }.toTypedArray())
    }

    @Test
    @Story("No matches")
    @Severity(SeverityLevel.NORMAL)
    fun `search without matches shows the empty state`() {
        Shop.openAnonymous()

        header
            .search("no-such-product")
            .shouldBeFor("no-such-product")
            .shouldShowNoResults()
    }
}
