package dev.qaportfolio.core.data

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap

class IdSequenceTest {
    private fun clockAt(instant: String) = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)

    @Test
    fun `ids count up from the base`() {
        val sequence = IdSequence(base = 500)

        assertThat(List(3) { sequence.next() }).containsExactly(501, 502, 503)
    }

    @Test
    fun `same start time gives the same ids`() {
        val first = IdSequence.startingAt(clockAt("2030-01-15T10:00:00Z"))
        val second = IdSequence.startingAt(clockAt("2030-01-15T10:00:00Z"))

        assertThat(first.next()).isEqualTo(second.next())
    }

    @Test
    fun `runs started a second apart do not overlap`() {
        val earlier = IdSequence.startingAt(clockAt("2030-01-15T10:00:00Z"))
        val later = IdSequence.startingAt(clockAt("2030-01-15T10:00:01Z"))

        val lastIdOfEarlierRun = generateSequence { earlier.next() }.take(100_000).last()

        assertThat(later.next()).isGreaterThan(lastIdOfEarlierRun)
    }

    @Test
    fun `ids are unique under concurrent use`() {
        val sequence = IdSequence(base = 0)

        val ids = ConcurrentHashMap.newKeySet<Long>()

        val threads = List(8) { Thread { repeat(1_000) { ids += sequence.next() } }.apply { start() } }
        threads.forEach(Thread::join)

        assertThat(ids).hasSize(8_000)
    }
}
