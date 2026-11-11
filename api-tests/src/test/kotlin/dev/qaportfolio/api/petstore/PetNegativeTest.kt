package dev.qaportfolio.api.petstore

import dev.qaportfolio.core.data.IdSequence
import io.qameta.allure.Epic
import io.qameta.allure.Feature
import io.qameta.allure.Owner
import io.qameta.allure.Severity
import io.qameta.allure.SeverityLevel
import io.qameta.allure.Story
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@Epic("API")
@Feature("Petstore: pets")
@Story("Invalid requests")
@Owner("qa-portfolio")
@Severity(SeverityLevel.NORMAL)
class PetNegativeTest {
    private val pets = PetController()

    @Test
    fun `unknown id gives 404`() {
        pets.get(IdSequence.default.next()).statusCode(404)
    }

    @ParameterizedTest(name = "id \"{0}\" gives 400")
    @ValueSource(
        strings = [
            "abc",
            "1.5",
            // Long.MAX_VALUE + 1: the first value that no longer fits int64
            "9223372036854775808",
        ],
    )
    fun `id that is not an int64 is rejected`(id: String) {
        pets
            .getRaw(id)
            .statusCode(400)
            .body("code", equalTo(400))
            .body("message", containsString(id))
    }

    @Test
    fun `largest int64 is a valid id that simply does not exist`() {
        pets.get(Long.MAX_VALUE).statusCode(404)
    }

    @Test
    fun `replacing a pet that does not exist gives 404`() {
        pets.update(PetstoreData.pet()).statusCode(404)
    }

    @Test
    fun `malformed JSON body is rejected`() {
        pets
            .createRaw("""{"id": """)
            .statusCode(400)
            .body("code", equalTo(400))
    }

    @Test
    fun `search by a status outside the enum is rejected`() {
        pets
            .findByStatus("flying")
            .statusCode(400)
            .body("message", containsString("flying"))
    }

    @Test
    fun `search without the required status parameter is rejected`() {
        pets
            .findByStatus(null)
            .statusCode(400)
            .body("message", containsString("status"))
    }
}
