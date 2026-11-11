package dev.qaportfolio.api.booker

import java.time.LocalDate

// Restful-Booker publishes no machine-readable contract, so its DTOs are written by hand
// from the service documentation. Field names follow the wire format.

data class Booking(
    val firstname: String,
    val lastname: String,
    val totalprice: Int,
    val depositpaid: Boolean,
    val bookingdates: BookingDates,
    val additionalneeds: String? = null,
)

data class BookingDates(
    val checkin: LocalDate,
    val checkout: LocalDate,
)

data class CreatedBooking(
    val bookingid: Long,
    val booking: Booking,
)

data class Credentials(
    val username: String,
    val password: String,
)
