package dev.qaportfolio.microservice.scenario

import com.fasterxml.jackson.databind.JsonNode
import java.math.BigDecimal
import java.time.LocalDate

/**
 * One scenario file: the state to prepare, the request to send and the documented outcome.
 *
 * ```yaml
 * scenario: Percent promo code is applied to the subtotal
 * rule: discount                 # section of pricing-service/README.md the expectation comes from
 * prepare:
 *   taxRates:   [{ region: DE, ratePercent: 19 }]
 *   promoCodes: [{ code: SAVE10, kind: PERCENT, amount: 10, validFrom: 2030-01-01, validUntil: 2030-12-31 }]
 *   carrier:    { DE: { amount: 4.99 } }
 * request:      # sent to POST /api/v1/quotes as is, so invalid input can be expressed too
 *   region: DE
 *   items: [{ sku: MUG, unitPrice: 12.50, quantity: 4 }]
 * expect:
 *   status: 200
 *   quote: { subtotal: 50.00, discount: 5.00, tax: 8.55, shipping: 4.99, total: 58.54 }
 * ```
 */
data class Scenario(
    val scenario: String,
    val rule: String,
    val prepare: Prepare = Prepare(),
    val request: JsonNode,
    val expect: Expect,
)

data class Prepare(
    val taxRates: List<TaxRate> = emptyList(),
    val promoCodes: List<PromoCode> = emptyList(),
    /** Carrier answer per region. A region that is not listed has no stub at all. */
    val carrier: Map<String, CarrierAnswer> = emptyMap(),
)

data class TaxRate(
    val region: String,
    val ratePercent: BigDecimal,
)

data class PromoCode(
    val code: String,
    val kind: String,
    val amount: BigDecimal,
    val minSubtotal: BigDecimal = BigDecimal.ZERO,
    val validFrom: LocalDate,
    val validUntil: LocalDate,
)

data class CarrierAnswer(
    val amount: BigDecimal? = null,
    val status: Int = 200,
    val delayMs: Int = 0,
)

data class Expect(
    val status: Int,
    val quote: ExpectedQuote? = null,
    val error: String? = null,
    val violations: List<String>? = null,
    /** How many times the service must have called the carrier API. Not checked when absent. */
    val carrierCalls: Int? = null,
)

/** Every amount is mandatory: a scenario cannot pass by leaving a field unchecked. */
data class ExpectedQuote(
    val subtotal: BigDecimal,
    val discount: BigDecimal,
    val tax: BigDecimal,
    val shipping: BigDecimal,
    val total: BigDecimal,
)

/** A scenario together with where it came from; its text form is the test name in the report. */
data class ScenarioFile(
    val path: String,
    val source: String,
    val content: Scenario,
) {
    /** Top-level directory of the file, e.g. `discounts`. */
    val group: String get() = path.substringBefore('/')

    override fun toString(): String = "${path.removeSuffix(".yaml")}: ${content.scenario}"
}
