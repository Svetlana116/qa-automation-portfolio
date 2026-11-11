package dev.qaportfolio.microservice.env

import com.github.tomakehurst.wiremock.client.WireMock
import dev.qaportfolio.core.config.TestConfig
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.Network
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.images.builder.ImageFromDockerfile
import org.testcontainers.lifecycle.Startables
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.time.Duration

/**
 * The system under test with everything it talks to, started once per test JVM:
 *
 * ```
 * tests ──HTTP──> pricing-service ──JDBC──> PostgreSQL
 *   │                    └────────HTTP──> carrier API (WireMock)
 *   └── seed tables over JDBC, define carrier answers over the WireMock admin API
 * ```
 *
 * The service runs from the same Dockerfile that would ship it, so the tests exercise the real
 * artifact: HTTP layer, SQL, connection settings and the outbound client included.
 */
object PricingEnvironment {
    private const val DATABASE = "pricing"
    private const val DATABASE_ALIAS = "db"
    private const val CARRIER_ALIAS = "carrier"
    private const val HTTP_PORT = 8080

    private val config = TestConfig.default

    // Not named "network": inside a container's apply { } block that name resolves to the container's own property.
    private val sharedNetwork: Network = Network.newNetwork()

    private val postgres =
        PostgreSQLContainer(DockerImageName.parse(config.string("postgres.image")))
            .withNetwork(sharedNetwork)
            .withNetworkAliases(DATABASE_ALIAS)
            .withDatabaseName(DATABASE)
            .withUsername(DATABASE)
            .withPassword(DATABASE)

    private val carrier =
        GenericContainer<Nothing>(DockerImageName.parse(config.string("carrier.mock.image"))).apply {
            withNetwork(sharedNetwork)
            withNetworkAliases(CARRIER_ALIAS)
            withExposedPorts(HTTP_PORT)
            waitingFor(Wait.forHttp("/__admin/mappings").forStatusCode(200))
        }

    private val pricing =
        GenericContainer<Nothing>(pricingImage()).apply {
            withNetwork(sharedNetwork)
            withExposedPorts(HTTP_PORT)
            withEnv("SPRING_DATASOURCE_URL", "jdbc:postgresql://$DATABASE_ALIAS:5432/$DATABASE")
            withEnv("SPRING_DATASOURCE_USERNAME", DATABASE)
            withEnv("SPRING_DATASOURCE_PASSWORD", DATABASE)
            withEnv("PRICING_CARRIER_BASE_URL", "http://$CARRIER_ALIAS:$HTTP_PORT")
            withEnv("PRICING_CLOCK_FIXED", config.string("pricing.clock.fixed"))
            dependsOn(postgres, carrier)
            waitingFor(Wait.forHttp("/actuator/health").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(2)))
        }

    init {
        Startables.deepStart(pricing).join()
    }

    val baseUrl: String = "http://${pricing.host}:${pricing.getMappedPort(HTTP_PORT)}"

    /** Admin client of the WireMock container that plays the carrier API. */
    val carrierMock: WireMock = WireMock(carrier.host, carrier.getMappedPort(HTTP_PORT))

    /** Direct connection to the service database, used only to prepare test data. */
    fun databaseConnection(): Connection = DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password)

    /** The most recent service log lines, attached to the report when a scenario fails. */
    fun serviceLogTail(lines: Int = 200): String =
        pricing.logs
            .lines()
            .takeLast(lines)
            .joinToString("\n")

    private fun pricingImage(): ImageFromDockerfile {
        val serviceDir = Path.of(config.string("pricing.service.dir"))
        val jar = "build/libs/pricing-service.jar"
        check(serviceDir.resolve(jar).toFile().isFile) {
            "pricing-service jar not found. Build it first: ./gradlew :pricing-service:bootJar"
        }
        return ImageFromDockerfile()
            .withFileFromPath("Dockerfile", serviceDir.resolve("Dockerfile"))
            .withFileFromPath(jar, serviceDir.resolve(jar))
    }
}
