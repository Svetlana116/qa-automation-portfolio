package dev.qaportfolio.api.booker

import dev.qaportfolio.core.cleanup.Cleanup
import dev.qaportfolio.core.http.bodyAs
import dev.qaportfolio.core.report.step
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@Epic("API")
@Feature("Restful-Booker: bookings")
@Owner("qa-portfolio")
class BookingLifecycleTest {
    @JvmField
    @RegisterExtension
    val cleanup = Cleanup()

    private val bookings = BookingController()
    private lateinit var token: String

    @BeforeEach
    fun authorize() {
        token = AuthController().tokenOfConfiguredUser()
    }

    @Test
    @Story("Lifecycle")
    @Severity(SeverityLevel.BLOCKER)
    fun `booking goes through create, replace, patch and delete`() {
        val original = BookerData.booking()

        val id =
            step("Create the booking and read it back") {
                val created = bookings.createTracked(cleanup, token, original)
                assertThat(created.booking).isEqualTo(original)
                assertThat(bookings.get(created.bookingid).statusCode(200).bodyAs<Booking>()).isEqualTo(original)
                created.bookingid
            }

        val replaced = original.copy(lastname = "Replaced", totalprice = 200, depositpaid = false)
        step("Replace the whole booking") {
            assertThat(bookings.update(id, replaced, token).statusCode(200).bodyAs<Booking>()).isEqualTo(replaced)
        }

        step("Patch one field and check the others are untouched") {
            bookings.patch(id, mapOf("totalprice" to 175), token).statusCode(200)
            assertThat(bookings.get(id).statusCode(200).bodyAs<Booking>()).isEqualTo(replaced.copy(totalprice = 175))
        }

        step("Delete the booking") {
            // The service answers a successful delete with 201; this is its documented behaviour.
            bookings.delete(id, token).statusCode(201)
            bookings.get(id).statusCode(404)
        }
    }

    @Test
    @Story("Create")
    @Severity(SeverityLevel.NORMAL)
    fun `created booking response matches the documented schema`() {
        val booking = BookerData.booking()

        val response = bookings.create(booking).statusCode(200)
        val id = response.bodyAs<CreatedBooking>().bookingid
        cleanup.defer("delete booking $id") { bookings.delete(id, token).statusCode(201) }

        response.body(matchesJsonSchemaInClasspath("schemas/created-booking.schema.json"))
    }

    @Test
    @Story("Search")
    @Severity(SeverityLevel.NORMAL)
    fun `search by guest name finds exactly the created booking`() {
        val created = bookings.createTracked(cleanup, token)

        val ids =
            bookings
                .search(mapOf("firstname" to created.booking.firstname, "lastname" to created.booking.lastname))
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList<Number>("bookingid")
                .map(Number::toLong)

        assertThat(ids).containsExactly(created.bookingid)
    }

    @Test
    @Story("Read")
    @Severity(SeverityLevel.NORMAL)
    fun `booking that was deleted gives 404`() {
        val created = bookings.createTracked(cleanup, token)
        bookings.delete(created.bookingid, token).statusCode(201)

        bookings.get(created.bookingid).statusCode(404)
    }
}
