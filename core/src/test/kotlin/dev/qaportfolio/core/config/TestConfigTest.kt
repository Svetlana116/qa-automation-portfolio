package dev.qaportfolio.core.config

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.Properties

class TestConfigTest {
    private fun config(
        system: Map<String, String> = emptyMap(),
        environment: Map<String, String> = emptyMap(),
        file: Map<String, String> = emptyMap(),
    ) = TestConfig(system::get, environment::get, Properties().apply { putAll(file) })

    @Test
    fun `system property wins over environment variable and file`() {
        val config =
            config(
                system = mapOf("shop.base.url" to "http://from-system"),
                environment = mapOf("SHOP_BASE_URL" to "http://from-env"),
                file = mapOf("shop.base.url" to "http://from-file"),
            )

        assertThat(config.string("shop.base.url")).isEqualTo("http://from-system")
    }

    @Test
    fun `environment variable wins over file`() {
        val config =
            config(
                environment = mapOf("SHOP_BASE_URL" to "http://from-env"),
                file = mapOf("shop.base.url" to "http://from-file"),
            )

        assertThat(config.string("shop.base.url")).isEqualTo("http://from-env")
    }

    @Test
    fun `blank value is treated as not set`() {
        val config =
            config(
                environment = mapOf("SHOP_BASE_URL" to "  "),
                file = mapOf("shop.base.url" to "http://from-file"),
            )

        assertThat(config.string("shop.base.url")).isEqualTo("http://from-file")
    }

    @Test
    fun `missing key fails and names every place it can be set`() {
        assertThatThrownBy { config().string("shop.base-url") }
            .isInstanceOf(MissingConfigException::class.java)
            .hasMessageContaining("-Dshop.base-url")
            .hasMessageContaining("SHOP_BASE_URL")
            .hasMessageContaining("application.properties")
    }

    @Test
    fun `typed getters parse valid values`() {
        val config = config(file = mapOf("retries" to "3", "headless" to "true", "timeout" to "PT10S"))

        assertThat(config.int("retries")).isEqualTo(3)
        assertThat(config.boolean("headless")).isTrue()
        assertThat(config.duration("timeout")).isEqualTo(Duration.ofSeconds(10))
    }

    @Test
    fun `typed getters reject malformed values instead of guessing`() {
        val config = config(file = mapOf("retries" to "three", "headless" to "yes", "timeout" to "10s"))

        assertThatThrownBy { config.int("retries") }.isInstanceOf(InvalidConfigException::class.java)
        assertThatThrownBy { config.boolean("headless") }.isInstanceOf(InvalidConfigException::class.java)
        assertThatThrownBy { config.duration("timeout") }.isInstanceOf(InvalidConfigException::class.java)
    }
}
