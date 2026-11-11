package dev.qaportfolio.api.petstore

import dev.qaportfolio.api.petstore.model.Pet
import dev.qaportfolio.core.cleanup.Cleanup
import dev.qaportfolio.core.http.bodyAs
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@Epic("API")
@Feature("Petstore: pets")
@Owner("qa-portfolio")
class PetCrudTest {
    @JvmField
    @RegisterExtension
    val cleanup = Cleanup()

    private val pets = PetController()

    @Test
    @Story("Create")
    @Severity(SeverityLevel.BLOCKER)
    fun `created pet is returned exactly as it was sent`() {
        val pet = PetstoreData.pet()
        cleanup.defer("delete pet ${pet.id}") { pets.delete(pet.id!!).statusCode(200) }

        val created = pets.create(pet).statusCode(200).bodyAs<Pet>()

        assertThat(created).isEqualTo(pet)
    }

    @Test
    @Story("Read")
    @Severity(SeverityLevel.CRITICAL)
    fun `pet can be read by id after creation`() {
        val pet = pets.createTracked(cleanup)

        val found = pets.get(pet.id!!).statusCode(200).bodyAs<Pet>()

        assertThat(found).isEqualTo(pet)
    }

    @Test
    @Story("Read")
    @Severity(SeverityLevel.NORMAL)
    fun `pet response matches the schema from the specification`() {
        val pet = pets.createTracked(cleanup)

        pets
            .get(pet.id!!)
            .statusCode(200)
            .body(matchesJsonSchemaInClasspath("schemas/pet.schema.json"))
    }

    @Test
    @Story("Update")
    @Severity(SeverityLevel.CRITICAL)
    fun `replacing a pet changes its name and status`() {
        val pet = pets.createTracked(cleanup)
        val changed = pet.copy(name = "${pet.name}-renamed", status = Pet.Status.SOLD)

        pets.update(changed).statusCode(200)

        assertThat(pets.get(pet.id!!).statusCode(200).bodyAs<Pet>()).isEqualTo(changed)
    }

    @Test
    @Story("Update")
    @Severity(SeverityLevel.NORMAL)
    fun `form update changes only name and status`() {
        val pet = pets.createTracked(cleanup)

        val id = requireNotNull(pet.id)

        pets.updateWithForm(id, name = "${pet.name}-form", status = Pet.Status.PENDING).statusCode(200)

        val found = pets.get(id).statusCode(200).bodyAs<Pet>()
        assertThat(found.name).isEqualTo("${pet.name}-form")
        assertThat(found.status).isEqualTo(Pet.Status.PENDING)
        assertThat(found.photoUrls).isEqualTo(pet.photoUrls)
    }

    @Test
    @Story("Delete")
    @Severity(SeverityLevel.CRITICAL)
    fun `deleted pet can no longer be read`() {
        val pet = pets.createTracked(cleanup)

        val id = requireNotNull(pet.id)

        pets.delete(id).statusCode(200)

        pets.get(id).statusCode(404)
    }
}
