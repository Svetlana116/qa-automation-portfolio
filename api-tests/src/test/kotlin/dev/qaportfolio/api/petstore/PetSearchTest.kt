package dev.qaportfolio.api.petstore

import dev.qaportfolio.api.petstore.model.Pet
import dev.qaportfolio.core.cleanup.Cleanup
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

@Epic("API")
@Feature("Petstore: pets")
@Story("Search by status")
@Owner("qa-portfolio")
@Severity(SeverityLevel.NORMAL)
class PetSearchTest {
    @JvmField
    @RegisterExtension
    val cleanup = Cleanup()

    private val pets = PetController()

    @ParameterizedTest(name = "status {0}")
    @EnumSource(Pet.Status::class)
    fun `search returns the created pet and only pets with the requested status`(status: Pet.Status) {
        val pet = pets.createTracked(cleanup, PetstoreData.pet(status = status))

        // The result also holds pets this test does not own, so it is read field by field
        // instead of being mapped to DTOs that foreign records might not fit.
        val found =
            pets
                .findByStatus(status.value)
                .statusCode(200)
                .extract()
                .jsonPath()

        assertThat(found.getList<Number>("id").map(Number::toLong)).contains(pet.id)
        assertThat(found.getList<String>("status")).containsOnly(status.value)
    }
}
