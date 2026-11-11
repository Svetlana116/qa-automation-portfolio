package dev.qaportfolio.ui.browser

import com.codeborne.selenide.Configuration
import com.codeborne.selenide.Selenide
import com.codeborne.selenide.WebDriverRunner
import com.codeborne.selenide.logevents.SelenideLogger
import dev.qaportfolio.core.config.TestConfig
import io.qameta.allure.Allure
import io.qameta.allure.AttachmentOptions
import io.qameta.allure.selenide.AllureSelenide
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.AfterTestExecutionCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext
import org.openqa.selenium.OutputType
import java.io.ByteArrayInputStream

/**
 * Browser lifecycle of a UI test: configure Selenide, give every test a fresh browser,
 * and attach evidence to the report when the test fails.
 *
 * Evidence is collected here rather than by the Allure listener so that it is attached for
 * *any* failure, including a plain assertion that Selenide knows nothing about.
 */
class BrowserExtension :
    BeforeEachCallback,
    AfterTestExecutionCallback,
    AfterEachCallback {
    override fun beforeEach(context: ExtensionContext) {
        val config = TestConfig.default
        Configuration.baseUrl = config.string("ui.base.url")
        Configuration.browser = config.string("browser")
        Configuration.headless = config.boolean("headless")
        Configuration.timeout = config.duration("ui.timeout").toMillis()
        Configuration.browserSize = "1440x900"
        // Selenide's own screenshot files are not needed: evidence goes to Allure below.
        Configuration.screenshots = false
        Configuration.savePageSource = false

        if (!SelenideLogger.hasListener(ALLURE_LISTENER)) {
            SelenideLogger.addListener(ALLURE_LISTENER, AllureSelenide().screenshots(false).savePageSource(false))
        }
    }

    override fun afterTestExecution(context: ExtensionContext) {
        if (context.executionException.isPresent && WebDriverRunner.hasWebDriverStarted()) {
            Selenide.screenshot(OutputType.BYTES)?.let {
                Allure.attachment("Screenshot", "image/png", ByteArrayInputStream(it), AttachmentOptions.withFileExtension("png"))
            }
            Allure.attachment("Page source", "text/html", WebDriverRunner.source())
            Allure.attachment("URL", "text/plain", WebDriverRunner.url())
        }
    }

    override fun afterEach(context: ExtensionContext) {
        Selenide.closeWebDriver()
    }

    private companion object {
        const val ALLURE_LISTENER = "allure"
    }
}
