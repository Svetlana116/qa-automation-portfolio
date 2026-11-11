package dev.qaportfolio.core.data

import java.time.Clock
import java.util.concurrent.atomic.AtomicLong

/**
 * Generates numeric IDs that are unique within a run and do not collide between runs.
 *
 * Systems under test that keep data in memory survive between local test runs, so a plain
 * counter starting at 1 would hit records left by the previous run. The sequence therefore
 * starts from a run-scoped base and counts up: reproducible within a run, unique across runs.
 */
class IdSequence(
    private val base: Long,
) {
    private val counter = AtomicLong()

    fun next(): Long = base + counter.incrementAndGet()

    companion object {
        private const val IDS_PER_RUN = 100_000L
        private const val RUN_WINDOW_SECONDS = 1_000_000_000L

        /** Shared sequence of the current test JVM. */
        val default: IdSequence by lazy { startingAt(Clock.systemUTC()) }

        /** One base per second leaves room for [IDS_PER_RUN] IDs and stays far below `Long.MAX_VALUE`. */
        fun startingAt(clock: Clock): IdSequence = IdSequence((clock.instant().epochSecond % RUN_WINDOW_SECONDS) * IDS_PER_RUN)
    }
}
