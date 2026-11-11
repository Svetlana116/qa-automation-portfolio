package dev.qaportfolio.api.petstore

import dev.qaportfolio.api.petstore.model.Order
import dev.qaportfolio.api.petstore.model.Pet
import dev.qaportfolio.core.cleanup.Cleanup

// Petstore keeps data in memory and ships with sample records. Tests never rely on those:
// each test creates what it needs and removes exactly that.

/** Creates [pet] and schedules its removal. Cleanup is registered first, so a half-failed creation is still undone. */
fun PetController.createTracked(
    cleanup: Cleanup,
    pet: Pet = PetstoreData.pet(),
): Pet {
    val id = requireNotNull(pet.id) { "A tracked pet needs an explicit id" }
    cleanup.defer("delete pet $id") { delete(id).statusCode(200) }
    create(pet).statusCode(200)
    return pet
}

/** Places [order] and schedules its removal. */
fun StoreController.placeTracked(
    cleanup: Cleanup,
    order: Order,
): Order {
    val id = requireNotNull(order.id) { "A tracked order needs an explicit id" }
    cleanup.defer("delete order $id") { deleteOrder(id).statusCode(200) }
    placeOrder(order).statusCode(200)
    return order
}
