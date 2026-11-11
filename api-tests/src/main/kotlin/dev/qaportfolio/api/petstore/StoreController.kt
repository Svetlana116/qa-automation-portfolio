package dev.qaportfolio.api.petstore

import dev.qaportfolio.api.petstore.PetstoreEndpoint.STORE_INVENTORY
import dev.qaportfolio.api.petstore.PetstoreEndpoint.STORE_ORDER
import dev.qaportfolio.api.petstore.PetstoreEndpoint.STORE_ORDER_BY_ID
import dev.qaportfolio.api.petstore.model.Order
import dev.qaportfolio.core.config.TestConfig
import dev.qaportfolio.core.http.ApiClient
import io.qameta.allure.Step
import io.restassured.response.ValidatableResponse

/** Calls of the Petstore `/store` resource. */
class StoreController(
    baseUrl: String = TestConfig.default.string("petstore.base.url"),
) : ApiClient(baseUrl) {
    @Step("Place order")
    fun placeOrder(order: Order): ValidatableResponse = placeOrderRaw(order)

    @Step("Place order from a raw body")
    fun placeOrderRaw(body: Any): ValidatableResponse = request().body(body).post(STORE_ORDER.path).then()

    @Step("Get order {id}")
    fun getOrder(id: Long): ValidatableResponse = request().pathParam("orderId", id).get(STORE_ORDER_BY_ID.path).then()

    @Step("Delete order {id}")
    fun deleteOrder(id: Long): ValidatableResponse = request().pathParam("orderId", id).delete(STORE_ORDER_BY_ID.path).then()

    @Step("Get inventory")
    fun inventory(): ValidatableResponse = request().get(STORE_INVENTORY.path).then()
}
