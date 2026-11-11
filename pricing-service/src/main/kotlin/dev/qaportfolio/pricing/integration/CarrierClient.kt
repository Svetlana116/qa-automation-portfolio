package dev.qaportfolio.pricing.integration

import dev.qaportfolio.pricing.PricingProperties
import dev.qaportfolio.pricing.domain.PricingException
import org.springframework.http.HttpStatus
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.math.BigDecimal
import java.net.http.HttpClient

data class CarrierRate(
    val amount: BigDecimal? = null,
)

/** Client of the external carrier API that prices shipping per region: `GET /rates?region=XX` -> `{"amount": 4.99}`. */
@Component
class CarrierClient(
    builder: RestClient.Builder,
    properties: PricingProperties,
) {
    private val client: RestClient =
        builder
            .baseUrl(properties.carrier.baseUrl)
            .requestFactory(
                JdkClientHttpRequestFactory(
                    HttpClient
                        .newBuilder()
                        .connectTimeout(properties.carrier.timeout)
                        .build(),
                ).apply { setReadTimeout(properties.carrier.timeout) },
            ).build()

    /** Any failure of the carrier (error status, timeout, unusable answer) becomes one well-defined error for the caller. */
    fun rateFor(region: String): BigDecimal {
        val rate =
            try {
                client
                    .get()
                    .uri { it.path("/rates").queryParam("region", region).build() }
                    .retrieve()
                    .body(CarrierRate::class.java)
            } catch (exception: RestClientException) {
                throw unavailable("Carrier did not answer: ${exception.javaClass.simpleName}")
            }
        return rate?.amount?.takeIf { it.signum() >= 0 } ?: throw unavailable("Carrier answered without a usable amount")
    }

    private fun unavailable(message: String) = PricingException(HttpStatus.SERVICE_UNAVAILABLE, "CARRIER_UNAVAILABLE", message)
}
