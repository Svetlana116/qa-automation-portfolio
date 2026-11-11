package dev.qaportfolio.api.booker

import dev.qaportfolio.core.cleanup.Cleanup
import dev.qaportfolio.core.http.bodyAs
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import io.restassured.response.ValidatableResponse
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

@Epic("API")
@Feature("Restful-Booker: authorization")
@Story("Write operations require a token")
@Owner("qa-portfolio")
@Severity(SeverityLevel.CRITICAL)
class BookingAuthorizationTest {
    @JvmField
    @RegisterExtension
    val cleanup = Cleanup()

    private val bookings = BookingController()
    private lateinit var created: CreatedBooking

    @BeforeEach
    fun createBooking() {
        created = bookings.createTracked(cleanup, AuthController().tokenOfConfiguredUser())
    }

    /** Every operation that changes a booking, parameterized by the token it is called with. */
    enum class WriteOperation(
        val call: (BookingController, Long, Booking, String?) -> ValidatableResponse,
    ) {
        REPLACE({ bookings, id, booking, token -> bookings.update(id, booking.copy(lastname = "Intruder"), token) }),
        PATCH({ bookings, id, _, token -> bookings.patch(id, mapOf("lastname" to "Intruder"), token) }),
        DELETE({ bookings, id, _, token -> bookings.delete(id, token) }),
    }

    @ParameterizedTest(name = "{0} without a token")
    @EnumSource(WriteOperation::class)
    fun `write operation without a token is forbidden and changes nothing`(operation: WriteOperation) {
        operation.call(bookings, created.bookingid, created.booking, null).statusCode(403)

        assertThat(bookings.get(created.bookingid).statusCode(200).bodyAs<Booking>()).isEqualTo(created.booking)
    }

    @ParameterizedTest(name = "{0} with a forged token")
    @EnumSource(WriteOperation::class)
    fun `write operation with a forged token is forbidden and changes nothing`(operation: WriteOperation) {
        operation.call(bookings, created.bookingid, created.booking, "forged-token").statusCode(403)

        assertThat(bookings.get(created.bookingid).statusCode(200).bodyAs<Booking>()).isEqualTo(created.booking)
    }
}
