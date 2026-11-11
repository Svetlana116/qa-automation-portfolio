package dev.qaportfolio.pricing.domain

import dev.qaportfolio.pricing.PricingProperties
import dev.qaportfolio.pricing.integration.CarrierClient
import dev.qaportfolio.pricing.persistence.PromoCode
import dev.qaportfolio.pricing.persistence.PromoCodeRepository
import dev.qaportfolio.pricing.persistence.PromoKind
import dev.qaportfolio.pricing.persistence.TaxRateRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDate

data class Quote(
    val subtotal: BigDecimal,
    val discount: BigDecimal,
    val tax: BigDecimal,
    val shipping: BigDecimal,
    val total: BigDecimal,
)

class PricingException(
    val status: HttpStatus,
    val code: String,
    message: String,
    val violations: List<String> = emptyList(),
) : RuntimeException(message)

/** Implements the calculation rules documented in the module README, in the order they are listed there. */
@Service
class QuoteCalculator(
    private val taxRates: TaxRateRepository,
    private val promoCodes: PromoCodeRepository,
    private val carrier: CarrierClient,
    private val properties: PricingProperties,
    private val clock: Clock,
) {
    fun quote(request: ValidQuoteRequest): Quote {
        val subtotal = request.items.sumOf { it.unitPrice * it.quantity.toBigDecimal() }.toMoney()

        val taxRatePercent =
            taxRates.ratePercentFor(request.region)
                ?: throw unprocessable("UNKNOWN_REGION", "No tax rate is configured for region '${request.region}'")

        val discount = request.promoCode?.let { discountFor(it, subtotal) } ?: ZERO
        val discounted = subtotal - discount

        val tax = (discounted * taxRatePercent / HUNDRED).toMoney()

        // Free shipping never calls the carrier, so a carrier outage cannot break large orders.
        val shipping = if (discounted >= properties.freeShippingThreshold) ZERO else carrier.rateFor(request.region).toMoney()

        return Quote(subtotal, discount, tax, shipping, total = discounted + tax + shipping)
    }

    private fun discountFor(
        code: String,
        subtotal: BigDecimal,
    ): BigDecimal {
        val promo = promoCodes.find(code) ?: throw unprocessable("PROMO_NOT_FOUND", "Promo code '$code' does not exist")
        ensureActive(promo)
        if (subtotal < promo.minSubtotal) {
            throw unprocessable("PROMO_MIN_SUBTOTAL_NOT_REACHED", "Promo code '$code' needs a subtotal of at least ${promo.minSubtotal}")
        }
        return when (promo.kind) {
            PromoKind.PERCENT -> (subtotal * promo.amount / HUNDRED).toMoney()
            // A fixed discount never makes the order negative.
            PromoKind.FIXED -> promo.amount.min(subtotal).toMoney()
        }
    }

    private fun ensureActive(promo: PromoCode) {
        val today = LocalDate.now(clock)
        if (today < promo.validFrom || today > promo.validUntil) {
            throw unprocessable("PROMO_NOT_ACTIVE", "Promo code '${promo.code}' is valid from ${promo.validFrom} to ${promo.validUntil}")
        }
    }

    private fun unprocessable(
        code: String,
        message: String,
    ) = PricingException(HttpStatus.UNPROCESSABLE_CONTENT, code, message)

    private companion object {
        val ZERO: BigDecimal = BigDecimal("0.00")
        val HUNDRED: BigDecimal = BigDecimal(100)

        /** Money is kept with 2 decimal places, rounded half up. */
        fun BigDecimal.toMoney(): BigDecimal = setScale(2, RoundingMode.HALF_UP)
    }
}
