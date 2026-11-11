package dev.qaportfolio.api.booker

import dev.qaportfolio.core.cleanup.Cleanup
import dev.qaportfolio.core.http.bodyAs

/**
 * Creates [booking] and schedules its removal with [token].
 * The removal first checks that the booking still exists, because some tests delete it themselves
 * and the service answers a second delete with an error.
 */
fun BookingController.createTracked(
    cleanup: Cleanup,
    token: String,
    booking: Booking = BookerData.booking(),
): CreatedBooking {
    val created = create(booking).statusCode(200).bodyAs<CreatedBooking>()
    cleanup.defer("delete booking ${created.bookingid}") {
        if (get(created.bookingid).extract().statusCode() != 404) {
            delete(created.bookingid, token).statusCode(201)
        }
    }
    return created
}
