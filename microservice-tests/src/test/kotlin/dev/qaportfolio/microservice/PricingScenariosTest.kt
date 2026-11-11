package dev.qaportfolio.microservice

import dev.qaportfolio.microservice.scenario.ScenarioFile
import dev.qaportfolio.microservice.scenario.ScenarioLoader
import dev.qaportfolio.microservice.scenario.ScenarioRunner
import io.qameta.allure.Allure
import io.qameta.allure.Epic
import io.qameta.allure.Owner
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * Resource-driven tests of pricing-service: one test per file under `src/test/resources/scenarios`.
 *
 * The expected amounts in the files are calculated by hand from the rules in pricing-service/README.md
 * (each file shows the arithmetic in comments); they are never copied from a service response.
 */
@Epic("Microservice")
@Owner("qa-portfolio")
class PricingScenariosTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    fun `quote follows the documented rule`(file: ScenarioFile) {
        Allure.feature("pricing-service: ${file.group}")
        Allure.story(file.content.rule)

        ScenarioRunner.run(file)
    }

    companion object {
        @JvmStatic
        fun scenarios(): List<ScenarioFile> = ScenarioLoader.loadAll("scenarios")
    }
}
