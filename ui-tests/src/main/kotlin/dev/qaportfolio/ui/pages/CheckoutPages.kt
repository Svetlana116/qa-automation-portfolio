package dev.qaportfolio.ui.pages

import com.codeborne.selenide.Condition.exactText
import com.codeborne.selenide.Condition.text
import com.codeborne.selenide.Condition.visible
import com.codeborne.selenide.Selenide.element
import com.codeborne.selenide.Selenide.elements
import com.codeborne.selenide.Selenide.webdriver
import com.codeborne.selenide.WebDriverConditions.urlContaining
import io.qameta.allure.Step

/** Checkout step 1: choose where the order goes. */
class AddressSelectPage {
    private val addresses = elements("tr.mat-mdc-row")
    private val next = element("button[aria-label='Continue']")

    @Step("Choose the address of '{fullName}'")
    fun choose(fullName: String): AddressSelectPage {
        addresses.findBy(text(fullName)).find("mat-radio-button input").click()
        return this
    }

    @Step("Continue to the delivery method")
    fun next(): DeliveryMethodPage {
        next.click()
        return DeliveryMethodPage()
    }
}

/** Checkout step 2: choose how fast the order is delivered. */
class DeliveryMethodPage {
    private val chosenAddress = element(".addressCont")
    private val methods = elements("mat-row")
    private val next = element("button[aria-label='Proceed to delivery method selection']")

    @Step("Check that the order will be delivered to '{fullName}'")
    fun shouldDeliverTo(fullName: String): DeliveryMethodPage {
        chosenAddress.shouldHave(text(fullName))
        return this
    }

    @Step("Choose the delivery method '{name}'")
    fun choose(name: String): DeliveryMethodPage {
        methods.findBy(text(name)).find("mat-radio-button input").click()
        return this
    }

    @Step("Continue to the payment")
    fun next(): PaymentPage {
        next.click()
        return PaymentPage()
    }
}

/** Checkout step 3: payment. The tests stop here; they do not enter payment details. */
class PaymentPage {
    private val title = element("mat-card h1")

    @Step("Check that the payment step is open")
    fun shouldBeOpen(): PaymentPage {
        webdriver().shouldHave(urlContaining("/payment/shop"))
        title.shouldBe(visible).shouldHave(exactText("My Payment Options"))
        return this
    }
}
