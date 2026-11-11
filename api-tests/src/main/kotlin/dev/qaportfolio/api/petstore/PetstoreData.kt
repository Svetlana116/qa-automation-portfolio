package dev.qaportfolio.api.petstore

import dev.qaportfolio.api.petstore.model.Category
import dev.qaportfolio.api.petstore.model.Order
import dev.qaportfolio.api.petstore.model.Pet
import dev.qaportfolio.api.petstore.model.Tag
import dev.qaportfolio.core.data.IdSequence
import dev.qaportfolio.core.time.TestClock
import java.time.OffsetDateTime

/**
 * Builds valid Petstore entities. Every value is derived from the ID, so a failed assertion
 * shows which entity it belongs to and two tests never share data.
 */
object PetstoreData {
    fun pet(
        id: Long = IdSequence.default.next(),
        status: Pet.Status = Pet.Status.AVAILABLE,
    ) = Pet(
        id = id,
        name = "pet-$id",
        photoUrls = listOf("https://example.com/pets/$id.png"),
        category = Category(id = 1, name = "Dogs"),
        tags = listOf(Tag(id = 1, name = "portfolio")),
        status = status,
    )

    fun order(
        petId: Long,
        id: Long = IdSequence.default.next(),
        quantity: Int = 1,
    ) = Order(
        id = id,
        petId = petId,
        quantity = quantity,
        shipDate = OffsetDateTime.now(TestClock.fixed),
        status = Order.Status.PLACED,
        complete = false,
    )
}
