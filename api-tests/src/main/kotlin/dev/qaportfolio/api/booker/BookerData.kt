package dev.qaportfolio.api.booker

import dev.qaportfolio.core.data.IdSequence
import dev.qaportfolio.core.time.TestClock

/** Builds valid bookings. The guest name carries a unique number so searches by name match only this booking. */
object BookerData {
    fun booking(guestNumber: Long = IdSequence.default.next()) =
        Booking(
            firstname = "Guest$guestNumber",
            lastname = "Portfolio",
            totalprice = 150,
            depositpaid = true,
            bookingdates =
                BookingDates(
                    checkin = TestClock.todayPlusDays(10),
                    checkout = TestClock.todayPlusDays(15),
                ),
            additionalneeds = "Breakfast",
        )
}
