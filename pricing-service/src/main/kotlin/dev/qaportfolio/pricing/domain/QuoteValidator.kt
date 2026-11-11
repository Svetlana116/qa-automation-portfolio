package dev.qaportfolio.pricing.domain

import dev.qaportfolio.pricing.api.QuoteRequest
import org.springframework.http.HttpStatus
import java.math.BigDecimal

data class ValidQuoteRequest(
    val region: String,
    val promoCode: String?,
    val items: List<Item>,
) {
    data class Item(
        val sku: String,
        val unitPrice: BigDecimal,
        val quantity: Int,
    )
}

/** Input limits of the quote API (README, "Validation"). All violations are reported at once. */
object QuoteValidator {
    const val MAX_ITEMS = 100
    const val MAX_QUANTITY = 1_000
    val MAX_UNIT_PRICE: BigDecimal = BigDecimal("1000000.00")

    fun validate(request: QuoteRequest): ValidQuoteRequest {
        val violations = mutableListOf<String>()

        if (request.region.isNullOrBlank()) violations += "region is required"
        if (request.promoCode != null && request.promoCode.isBlank()) violations += "promoCode must not be blank when present"

        val items = request.items.orEmpty()
        if (items.isEmpty()) violations += "items must contain at least one item"
        if (items.size > MAX_ITEMS) violations += "items must contain at most $MAX_ITEMS items"

        items.forEachIndexed { index, item ->
            val at = "items[$index]"
            if (item == null) {
                violations += "$at must not be null"
                return@forEachIndexed
            }
            if (item.sku.isNullOrBlank()) violations += "$at.sku is required"
            when {
                item.unitPrice == null -> violations += "$at.unitPrice is required"
                item.unitPrice.signum() < 0 -> violations += "$at.unitPrice must not be negative"
                item.unitPrice > MAX_UNIT_PRICE -> violations += "$at.unitPrice must not exceed $MAX_UNIT_PRICE"
                item.unitPrice.stripTrailingZeros().scale() > 2 -> violations += "$at.unitPrice must have at most 2 decimal places"
            }
            when {
                item.quantity == null -> violations += "$at.quantity is required"
                item.quantity < 1 -> violations += "$at.quantity must be at least 1"
                item.quantity > MAX_QUANTITY -> violations += "$at.quantity must not exceed $MAX_QUANTITY"
            }
        }

        if (violations.isNotEmpty()) {
            throw PricingException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Quote request is invalid", violations)
        }
        return ValidQuoteRequest(
            region = request.region!!,
            promoCode = request.promoCode,
            items = items.map { ValidQuoteRequest.Item(it!!.sku!!, it.unitPrice!!, it.quantity!!) },
        )
    }
}
