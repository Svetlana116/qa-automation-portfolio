package dev.qaportfolio.ui

import java.math.BigDecimal

/**
 * Products of the pinned Juice Shop image (docker-compose.yml) that the tests rely on.
 * The catalogue is part of the image, so these values change only when the image tag does.
 */
object Catalog {
    data class Product(
        val name: String,
        val price: BigDecimal,
    )

    val APPLE_JUICE = Product("Apple Juice (1000ml)", BigDecimal("1.99"))
    val APPLE_POMACE = Product("Apple Pomace", BigDecimal("0.89"))
    val PINEAPPLE_JUICE = Product("Pineapple Juice (1000ml)", BigDecimal("2.99"))

    /** Every product whose name or description matches "apple". */
    val MATCHING_APPLE = listOf(APPLE_JUICE, APPLE_POMACE, PINEAPPLE_JUICE)
}
