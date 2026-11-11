package dev.qaportfolio.ui.pages

import com.codeborne.selenide.CollectionCondition.size
import com.codeborne.selenide.Condition.exactText
import com.codeborne.selenide.Condition.text
import com.codeborne.selenide.Selenide.element
import com.codeborne.selenide.Selenide.elements
import com.codeborne.selenide.SelenideElement
import io.qameta.allure.Step
import java.math.BigDecimal

class BasketPage {
    private val rows = elements("mat-row")
    private val total = element("#price")
    private val checkout = element("#checkoutButton")

    /** The table row of [productName]. */
    fun row(productName: String) = BasketRow(rows.findBy(text(productName)))

    @Step("Check that the basket holds {count} different products")
    fun shouldHaveRows(count: Int): BasketPage {
        rows.shouldHave(size(count))
        return this
    }

    @Step("Check that the basket total is {amount}")
    fun shouldHaveTotal(amount: BigDecimal): BasketPage {
        // The shop renders the currency as a placeholder sign after the number, e.g. "Total Price: 4.87¤".
        total.shouldHave(text("Total Price: ${amount.toPlainString()}"))
        return this
    }

    @Step("Proceed to checkout")
    fun checkout(): AddressSelectPage {
        checkout.click()
        return AddressSelectPage()
    }

    /** One product line of the basket table. */
    class BasketRow(
        private val root: SelenideElement,
    ) {
        private val quantity = root.find(".mat-column-quantity span.cell-initial-font")
        private val price = root.find(".mat-column-price")
        private val increase = root.find(".fa-plus-square").closest("button")
        private val decrease = root.find(".fa-minus-square").closest("button")
        private val remove = root.find(".mat-column-remove button")

        @Step("Increase the quantity")
        fun increase(): BasketRow {
            increase.click()
            return this
        }

        @Step("Decrease the quantity")
        fun decrease(): BasketRow {
            decrease.click()
            return this
        }

        @Step("Remove the product from the basket")
        fun remove() {
            remove.click()
        }

        @Step("Check that the quantity is {expected}")
        fun shouldHaveQuantity(expected: Int): BasketRow {
            quantity.shouldHave(exactText(expected.toString()))
            return this
        }

        @Step("Check that the unit price is {expected}")
        fun shouldHaveUnitPrice(expected: BigDecimal): BasketRow {
            price.shouldHave(text(expected.toPlainString()))
            return this
        }
    }
}
