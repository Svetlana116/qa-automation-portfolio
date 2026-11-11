package dev.qaportfolio.api.petstore

import dev.qaportfolio.core.http.Endpoint

enum class PetstoreEndpoint(
    override val path: String,
) : Endpoint {
    PET("/pet"),
    PET_BY_ID("/pet/{petId}"),
    PET_FIND_BY_STATUS("/pet/findByStatus"),
    STORE_INVENTORY("/store/inventory"),
    STORE_ORDER("/store/order"),
    STORE_ORDER_BY_ID("/store/order/{orderId}"),
}
