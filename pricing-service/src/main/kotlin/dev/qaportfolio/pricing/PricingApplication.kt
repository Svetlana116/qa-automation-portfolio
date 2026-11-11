package dev.qaportfolio.pricing

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@SpringBootApplication
@ConfigurationPropertiesScan
class PricingApplication {
    /** "Today" for promo code validity. Fixed when `pricing.clock.fixed` is set, the system clock otherwise. */
    @Bean
    fun clock(properties: PricingProperties): Clock =
        properties.clock.fixed
            ?.let { Clock.fixed(it, ZoneOffset.UTC) }
            ?: Clock.systemUTC()
}

@ConfigurationProperties("pricing")
data class PricingProperties(
    val freeShippingThreshold: BigDecimal,
    val carrier: Carrier,
    val clock: FixedClock = FixedClock(),
) {
    data class Carrier(
        val baseUrl: String,
        val timeout: Duration,
    )

    data class FixedClock(
        val fixed: Instant? = null,
    )
}

fun main(args: Array<String>) {
    runApplication<PricingApplication>(*args)
}
