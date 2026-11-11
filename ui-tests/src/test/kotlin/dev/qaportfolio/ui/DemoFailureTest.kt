package dev.qaportfolio.ui

import dev.qaportfolio.ui.browser.BrowserExtension
import dev.qaportfolio.ui.pages.Header
import dev.qaportfolio.ui.pages.Shop
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

/**
 * Fails on purpose to show what a failed UI test looks like in the Allure report
 * (steps, screenshot, page source). Excluded from every normal run; enable with `-PdemoFailure=true`.
 */
@Tag("demo-failure")
@Epic("UI")
@Feature("Demo: intentional failure")
@Owner("qa-portfolio")
@ExtendWith(BrowserExtension::class)
class DemoFailureTest {
    @Test
    fun `intentional failure - search is expected to find a product that does not exist`() {
        Shop.openAnonymous()

        Header()
            .search("apple")
            .shouldShowProducts("A product this shop never sold")
    }
}
