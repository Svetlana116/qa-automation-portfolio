package dev.qaportfolio.api

import dev.qaportfolio.api.petstore.PetController
import dev.qaportfolio.api.petstore.createTracked
import dev.qaportfolio.api.petstore.model.Pet
import dev.qaportfolio.core.cleanup.Cleanup
import dev.qaportfolio.core.http.bodyAs
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/**
 * Fails on purpose to show what a failed API test looks like in the Allure report
 * (steps, request and response attachments, assertion diff).
 * Excluded from every normal run; enable with `-PdemoFailure=true`.
 */
@Tag("demo-failure")
@Epic("API")
@Feature("Demo: intentional failure")
@Owner("qa-portfolio")
class DemoFailureTest {
    @JvmField
    @RegisterExtension
    val cleanup = Cleanup()

    private val pets = PetController()

    @Test
    fun `intentional failure - pet name is compared with a wrong value`() {
        val pet = pets.createTracked(cleanup)

        val found = pets.get(pet.id!!).statusCode(200).bodyAs<Pet>()

        assertThat(found.name).isEqualTo("a name this pet never had")
    }
}
