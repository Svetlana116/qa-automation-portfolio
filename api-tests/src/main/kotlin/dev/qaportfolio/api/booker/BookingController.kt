package dev.qaportfolio.api.booker

import dev.qaportfolio.api.booker.BookerEndpoint.BOOKING
import dev.qaportfolio.api.booker.BookerEndpoint.BOOKING_BY_ID
import dev.qaportfolio.core.config.TestConfig
import dev.qaportfolio.core.http.ApiClient
import io.qameta.allure.Step
import io.restassured.response.ValidatableResponse
import io.restassured.specification.RequestSpecification

/** Calls of the Restful-Booker `/booking` resource. Write operations take an optional token so tests can omit or forge it. */
class BookingController(
    baseUrl: String = TestConfig.default.string("booker.base.url"),
) : ApiClient(baseUrl) {
    @Step("Create booking")
    fun create(booking: Booking): ValidatableResponse = createRaw(booking)

    @Step("Create booking from a raw body")
    fun createRaw(body: Any): ValidatableResponse = request().body(body).post(BOOKING.path).then()

    @Step("Get booking {id}")
    fun get(id: Long): ValidatableResponse = request().pathParam("id", id).get(BOOKING_BY_ID.path).then()

    @Step("Search bookings by {filter}")
    fun search(filter: Map<String, String>): ValidatableResponse = request().queryParams(filter).get(BOOKING.path).then()

    @Step("Replace booking {id}")
    fun update(
        id: Long,
        booking: Booking,
        token: String?,
    ): ValidatableResponse =
        request()
            .authorizedWith(token)
            .pathParam("id", id)
            .body(booking)
            .put(BOOKING_BY_ID.path)
            .then()

    @Step("Patch booking {id} with {fields}")
    fun patch(
        id: Long,
        fields: Map<String, Any>,
        token: String?,
    ): ValidatableResponse =
        request()
            .authorizedWith(token)
            .pathParam("id", id)
            .body(fields)
            .patch(BOOKING_BY_ID.path)
            .then()

    @Step("Delete booking {id}")
    fun delete(
        id: Long,
        token: String?,
    ): ValidatableResponse =
        request()
            .authorizedWith(token)
            .pathParam("id", id)
            .delete(BOOKING_BY_ID.path)
            .then()

    private fun RequestSpecification.authorizedWith(token: String?): RequestSpecification = apply { token?.let { cookie("token", it) } }
}
