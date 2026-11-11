package dev.qaportfolio.api.booker

import dev.qaportfolio.core.http.Endpoint

enum class BookerEndpoint(
    override val path: String,
) : Endpoint {
    AUTH("/auth"),
    BOOKING("/booking"),
    BOOKING_BY_ID("/booking/{id}"),
}
