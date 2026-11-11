package dev.qaportfolio.api.petstore

import dev.qaportfolio.api.petstore.PetstoreEndpoint.PET
import dev.qaportfolio.api.petstore.PetstoreEndpoint.PET_BY_ID
import dev.qaportfolio.api.petstore.PetstoreEndpoint.PET_FIND_BY_STATUS
import dev.qaportfolio.api.petstore.model.Pet
import dev.qaportfolio.core.config.TestConfig
import dev.qaportfolio.core.http.ApiClient
import io.qameta.allure.Step
import io.restassured.response.ValidatableResponse

/** Calls of the Petstore `/pet` resource. Typed methods cover valid requests, `*Raw` ones let tests send invalid input. */
class PetController(
    baseUrl: String = TestConfig.default.string("petstore.base.url"),
) : ApiClient(baseUrl) {
    @Step("Create pet")
    fun create(pet: Pet): ValidatableResponse = createRaw(pet)

    @Step("Create pet from a raw body")
    fun createRaw(body: Any): ValidatableResponse = request().body(body).post(PET.path).then()

    @Step("Get pet {id}")
    fun get(id: Long): ValidatableResponse = getRaw(id.toString())

    @Step("Get pet by raw id '{id}'")
    fun getRaw(id: String): ValidatableResponse = request().pathParam("petId", id).get(PET_BY_ID.path).then()

    @Step("Replace pet")
    fun update(pet: Pet): ValidatableResponse = request().body(pet).put(PET.path).then()

    @Step("Update pet {id} with name '{name}' and status '{status}'")
    fun updateWithForm(
        id: Long,
        name: String,
        status: Pet.Status,
    ): ValidatableResponse =
        request()
            .pathParam("petId", id)
            .queryParam("name", name)
            .queryParam("status", status.value)
            .post(PET_BY_ID.path)
            .then()

    @Step("Delete pet {id}")
    fun delete(id: Long): ValidatableResponse = request().pathParam("petId", id).delete(PET_BY_ID.path).then()

    @Step("Find pets by status '{status}'")
    fun findByStatus(status: String?): ValidatableResponse =
        request()
            .apply { status?.let { queryParam("status", it) } }
            .get(PET_FIND_BY_STATUS.path)
            .then()
}
