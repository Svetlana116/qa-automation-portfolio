package dev.qaportfolio.api.petstore

import dev.qaportfolio.api.petstore.model.Order
import dev.qaportfolio.core.cleanup.Cleanup
import dev.qaportfolio.core.data.IdSequence
import dev.qaportfolio.core.http.bodyAs
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@Epic("API")
@Feature("Petstore: store")
@Owner("qa-portfolio")
class StoreOrderTest {
    @JvmField
    @RegisterExtension
    val cleanup = Cleanup()

    private val pets = PetController()
    private val store = StoreController()

    @Test
    @Story("Place order")
    @Severity(SeverityLevel.BLOCKER)
    fun `placed order can be read back unchanged`() {
        val pet = pets.createTracked(cleanup)
        val order = store.placeTracked(cleanup, PetstoreData.order(petId = pet.id!!, quantity = 2))

        val found = store.getOrder(order.id!!).statusCode(200).bodyAs<Order>()

        assertThat(found).isEqualTo(order)
    }

    @ParameterizedTest(name = "quantity {0}")
    @Story("Place order")
    @Severity(SeverityLevel.NORMAL)
    // int32 boundaries of Order.quantity: smallest positive value and Int.MAX_VALUE
    @ValueSource(ints = [1, Int.MAX_VALUE])
    fun `quantity is stored at the boundaries of int32`(quantity: Int) {
        val pet = pets.createTracked(cleanup)
        val order = store.placeTracked(cleanup, PetstoreData.order(petId = pet.id!!, quantity = quantity))

        val found = store.getOrder(order.id!!).statusCode(200).bodyAs<Order>()

        assertThat(found.quantity).isEqualTo(quantity)
    }

    @Test
    @Story("Place order")
    @Severity(SeverityLevel.NORMAL)
    fun `quantity above int32 is rejected`() {
        val id = IdSequence.default.next()
        cleanup.defer("delete order $id") { store.deleteOrder(id).statusCode(200) }

        store
            // Int.MAX_VALUE + 1
            .placeOrderRaw(mapOf("id" to id, "petId" to 1, "quantity" to 2_147_483_648))
            .statusCode(400)
            .body("code", equalTo(400))
    }

    @Test
    @Story("Delete order")
    @Severity(SeverityLevel.CRITICAL)
    fun `deleted order can no longer be read`() {
        val pet = pets.createTracked(cleanup)
        val order = store.placeTracked(cleanup, PetstoreData.order(petId = pet.id!!))

        val orderId = requireNotNull(order.id)

        store.deleteOrder(orderId).statusCode(200)

        store.getOrder(orderId).statusCode(404)
    }

    @Test
    @Story("Inventory")
    @Severity(SeverityLevel.MINOR)
    fun `inventory maps statuses to non-negative counts`() {
        val inventory = store.inventory().statusCode(200).bodyAs<Map<String, Int>>()

        assertThat(inventory).isNotEmpty()
        assertThat(inventory.values).allSatisfy { count -> assertThat(count).isNotNegative() }
    }
}
