package dev.qaportfolio.pricing.api

import dev.qaportfolio.pricing.domain.PricingException
import dev.qaportfolio.pricing.domain.Quote
import dev.qaportfolio.pricing.domain.QuoteCalculator
import dev.qaportfolio.pricing.domain.QuoteValidator
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.math.BigDecimal

/** Wire format of a quote request. Everything is nullable so that missing fields reach the validator instead of failing in the JSON layer. */
data class QuoteRequest(
    val region: String? = null,
    val promoCode: String? = null,
    val items: List<ItemRequest?>? = null,
)

data class ItemRequest(
    val sku: String? = null,
    val unitPrice: BigDecimal? = null,
    val quantity: Int? = null,
)

data class ErrorResponse(
    val error: String,
    val message: String,
    val violations: List<String> = emptyList(),
)

@RestController
@RequestMapping("/api/v1/quotes")
class QuoteController(
    private val calculator: QuoteCalculator,
) {
    @PostMapping
    fun quote(
        @RequestBody request: QuoteRequest,
    ): Quote = calculator.quote(QuoteValidator.validate(request))
}

@RestControllerAdvice
class ErrorHandler {
    @ExceptionHandler(PricingException::class)
    fun pricingError(exception: PricingException): ResponseEntity<ErrorResponse> =
        ResponseEntity
            .status(exception.status)
            .body(ErrorResponse(exception.code, exception.message.orEmpty(), exception.violations))

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadableBody(): ResponseEntity<ErrorResponse> =
        ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ErrorResponse("MALFORMED_REQUEST", "Request body is not valid JSON for a quote request"))
}
