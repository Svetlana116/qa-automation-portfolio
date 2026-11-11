package dev.qaportfolio.core.cleanup

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class CleanupTest {
    @Test
    fun `actions run in reverse order of registration`() {
        val log = mutableListOf<String>()
        val cleanup = Cleanup()
        cleanup.defer("delete customer") { log += "customer" }
        cleanup.defer("delete order") { log += "order" }

        cleanup.runAll()

        assertThat(log).containsExactly("order", "customer")
    }

    @Test
    fun `a failing action does not stop the remaining ones and is reported`() {
        val log = mutableListOf<String>()
        val cleanup = Cleanup()
        cleanup.defer("delete customer") { log += "customer" }
        cleanup.defer("delete order") { error("order service is down") }

        assertThatThrownBy { cleanup.runAll() }
            .isInstanceOf(CleanupFailedException::class.java)
            .hasMessageContaining("delete order")

        assertThat(log).containsExactly("customer")
    }

    @Test
    fun `each action runs only once`() {
        var runs = 0
        val cleanup = Cleanup()
        cleanup.defer("delete order") { runs++ }

        cleanup.runAll()
        cleanup.runAll()

        assertThat(runs).isEqualTo(1)
    }
}
