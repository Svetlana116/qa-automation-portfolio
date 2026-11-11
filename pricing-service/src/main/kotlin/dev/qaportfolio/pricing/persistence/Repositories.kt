package dev.qaportfolio.pricing.persistence

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.LocalDate

enum class PromoKind { PERCENT, FIXED }

data class PromoCode(
    val code: String,
    val kind: PromoKind,
    val amount: BigDecimal,
    val minSubtotal: BigDecimal,
    val validFrom: LocalDate,
    val validUntil: LocalDate,
)

@Repository
class TaxRateRepository(
    private val jdbc: JdbcClient,
) {
    fun ratePercentFor(region: String): BigDecimal? =
        jdbc
            .sql("SELECT rate_percent FROM tax_rate WHERE region = :region")
            .param("region", region)
            .query(BigDecimal::class.java)
            .optional()
            .orElse(null)
}

@Repository
class PromoCodeRepository(
    private val jdbc: JdbcClient,
) {
    fun find(code: String): PromoCode? =
        jdbc
            .sql("SELECT code, kind, amount, min_subtotal, valid_from, valid_until FROM promo_code WHERE code = :code")
            .param("code", code)
            .query { row, _ ->
                PromoCode(
                    code = row.getString("code"),
                    kind = PromoKind.valueOf(row.getString("kind")),
                    amount = row.getBigDecimal("amount"),
                    minSubtotal = row.getBigDecimal("min_subtotal"),
                    validFrom = row.getObject("valid_from", LocalDate::class.java),
                    validUntil = row.getObject("valid_until", LocalDate::class.java),
                )
            }.optional()
            .orElse(null)
}
