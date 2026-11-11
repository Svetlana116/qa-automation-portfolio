package dev.qaportfolio.microservice.scenario

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import dev.qaportfolio.core.config.TestConfig
import dev.qaportfolio.core.http.ApiClient
import dev.qaportfolio.core.http.bodyText
import dev.qaportfolio.core.json.Json
import dev.qaportfolio.core.report.attachText
import dev.qaportfolio.core.report.step
import dev.qaportfolio.microservice.env.PricingEnvironment
import io.qameta.allure.Allure
import io.restassured.response.ValidatableResponse
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.SoftAssertions
import java.sql.Date

/**
 * Runs one scenario file against pricing-service: reset state, prepare, call, compare.
 *
 * Every scenario starts from empty tables and no carrier stubs, so the `prepare` section is the
 * complete description of the state and scenarios cannot influence each other.
 */
object ScenarioRunner {
    private const val CARRIER_RATES_PATH = "/rates"

    private val client = PricingClient(PricingEnvironment.baseUrl)
    private val exactDecimals = Json.mapper.reader().with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)

    fun run(file: ScenarioFile) {
        val scenario = file.content
        Allure.link("Rule: ${scenario.rule}", "${TestConfig.default.string("rules.doc.url")}#${scenario.rule}")
        attachText("Scenario file ${file.path}", file.source)

        step("Reset database and carrier mock") { reset() }
        step("Prepare tax rates, promo codes and carrier answers") { prepare(scenario.prepare) }
        val response = step("Request a quote") { client.quote(scenario.request) }
        try {
            step("Compare the response with the documented outcome") { verify(scenario.expect, response) }
        } catch (failure: AssertionError) {
            attachText("pricing-service log", PricingEnvironment.serviceLogTail())
            throw failure
        }
    }

    private fun reset() {
        PricingEnvironment.databaseConnection().use { connection ->
            connection.createStatement().use { it.execute("TRUNCATE TABLE tax_rate, promo_code") }
        }
        PricingEnvironment.carrierMock.resetMappings()
        PricingEnvironment.carrierMock.resetRequests()
    }

    private fun prepare(prepare: Prepare) {
        PricingEnvironment.databaseConnection().use { connection ->
            connection.prepareStatement("INSERT INTO tax_rate (region, rate_percent) VALUES (?, ?)").use { insert ->
                prepare.taxRates.forEach {
                    insert.setString(1, it.region)
                    insert.setBigDecimal(2, it.ratePercent)
                    insert.executeUpdate()
                }
            }
            connection
                .prepareStatement(
                    "INSERT INTO promo_code (code, kind, amount, min_subtotal, valid_from, valid_until) VALUES (?, ?, ?, ?, ?, ?)",
                ).use { insert ->
                    prepare.promoCodes.forEach {
                        insert.setString(1, it.code)
                        insert.setString(2, it.kind)
                        insert.setBigDecimal(3, it.amount)
                        insert.setBigDecimal(4, it.minSubtotal)
                        insert.setDate(5, Date.valueOf(it.validFrom))
                        insert.setDate(6, Date.valueOf(it.validUntil))
                        insert.executeUpdate()
                    }
                }
        }
        prepare.carrier.forEach { (region, answer) ->
            PricingEnvironment.carrierMock.register(
                get(urlPathEqualTo(CARRIER_RATES_PATH))
                    .withQueryParam("region", equalTo(region))
                    .willReturn(
                        aResponse()
                            .withStatus(answer.status)
                            .withHeader("Content-Type", "application/json")
                            .withBody(answer.amount?.let { """{"amount": ${it.toPlainString()}}""" } ?: "{}")
                            .withFixedDelay(answer.delayMs),
                    ),
            )
        }
    }

    private fun verify(
        expect: Expect,
        response: ValidatableResponse,
    ) {
        val body = response.bodyText()
        assertThat(response.extract().statusCode()).describedAs("HTTP status, body: %s", body).isEqualTo(expect.status)
        val json = exactDecimals.readTree(body)

        // Soft assertions: one run shows every amount that is off, not only the first one.
        SoftAssertions.assertSoftly { soft ->
            expect.quote?.let { quote ->
                soft.assertThat(json.amount("subtotal")).describedAs("subtotal").isEqualByComparingTo(quote.subtotal)
                soft.assertThat(json.amount("discount")).describedAs("discount").isEqualByComparingTo(quote.discount)
                soft.assertThat(json.amount("tax")).describedAs("tax").isEqualByComparingTo(quote.tax)
                soft.assertThat(json.amount("shipping")).describedAs("shipping").isEqualByComparingTo(quote.shipping)
                soft.assertThat(json.amount("total")).describedAs("total").isEqualByComparingTo(quote.total)
            }
            expect.error?.let { soft.assertThat(json.path("error").asText()).describedAs("error code").isEqualTo(it) }
            expect.violations?.let { violations ->
                soft
                    .assertThat(json.path("violations").map(JsonNode::asText))
                    .describedAs("violations")
                    .containsExactlyInAnyOrderElementsOf(violations)
            }
        }
        expect.carrierCalls?.let { calls ->
            PricingEnvironment.carrierMock.verifyThat(calls, getRequestedFor(urlPathEqualTo(CARRIER_RATES_PATH)))
        }
    }

    private fun JsonNode.amount(field: String) =
        path(field).takeIf(JsonNode::isNumber)?.decimalValue()
            ?: throw AssertionError("Response field '$field' is missing or not a number: $this")

    private class PricingClient(
        baseUrl: String,
    ) : ApiClient(baseUrl) {
        fun quote(body: JsonNode): ValidatableResponse = request().body(Json.mapper.writeValueAsString(body)).post("/api/v1/quotes").then()
    }
}
