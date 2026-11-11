package dev.qaportfolio.api.petstore

import dev.qaportfolio.core.cleanup.Cleanup
import dev.qaportfolio.core.data.IdSequence
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import org.hamcrest.Matchers.anyOf
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/**
 * Places where Petstore 1.0.29 does not follow its own specification.
 *
 * Expectations are never bent to fit the service. Each deviation is recorded twice:
 * - [AccordingToSpecification] states what the contract promises and is disabled with the reason,
 *   so the gap stays visible in the report as a skipped test instead of a false green;
 * - [ActualBehaviour] pins what the service really does, so an image upgrade that fixes
 *   (or changes) the behaviour fails here and prompts re-enabling the contract test.
 */
@Epic("API")
@Feature("Petstore: specification deviations")
@Owner("qa-portfolio")
@Severity(SeverityLevel.MINOR)
class PetstoreSpecDeviationsTest {
    @JvmField
    @RegisterExtension
    val cleanup = Cleanup()

    private val pets = PetController()
    private val store = StoreController()

    private fun petWithoutName(): Map<String, Any> {
        val id = IdSequence.default.next()
        cleanup.defer("delete pet $id") { pets.delete(id).statusCode(200) }
        return mapOf("id" to id, "photoUrls" to emptyList<String>())
    }

    private fun petWithUnknownStatus(): Map<String, Any> = petWithoutName() + mapOf("name" to "pet-of-unknown-status", "status" to "flying")

    @Nested
    @Story("Contract")
    inner class AccordingToSpecification {
        @Test
        @Disabled("Petstore 1.0.29 accepts a pet without the required 'name' (see ActualBehaviour)")
        fun `pet without the required name is rejected`() {
            pets.createRaw(petWithoutName()).statusCode(anyOf(equalTo(400), equalTo(422)))
        }

        @Test
        @Disabled("Petstore 1.0.29 accepts a status outside the enum (see ActualBehaviour)")
        fun `pet with a status outside the enum is rejected`() {
            pets.createRaw(petWithUnknownStatus()).statusCode(anyOf(equalTo(400), equalTo(422)))
        }

        @Test
        @Disabled("Petstore 1.0.29 answers 200 when the order does not exist (see ActualBehaviour)")
        fun `deleting an order that does not exist gives 404`() {
            store.deleteOrder(IdSequence.default.next()).statusCode(404)
        }
    }

    @Nested
    @Story("Actual behaviour")
    inner class ActualBehaviour {
        @Test
        fun `pet without the required name is accepted`() {
            pets.createRaw(petWithoutName()).statusCode(200)
        }

        @Test
        fun `pet with a status outside the enum is accepted and stored as is`() {
            pets
                .createRaw(petWithUnknownStatus())
                .statusCode(200)
                .body("status", equalTo("flying"))
        }

        @Test
        fun `deleting an order that does not exist gives 200`() {
            store.deleteOrder(IdSequence.default.next()).statusCode(200)
        }
    }
}
