package dev.qaportfolio.core.time

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Fixed point in time for test data.
 *
 * Tests never call `LocalDate.now()`: a date that moves with the calendar makes a test pass today
 * and fail on the last day of the month. All dates are derived from this clock instead.
 */
object TestClock {
    val fixed: Clock = Clock.fixed(Instant.parse("2030-01-15T10:00:00Z"), ZoneOffset.UTC)

    fun today(): LocalDate = LocalDate.now(fixed)

    fun todayPlusDays(days: Long): LocalDate = today().plusDays(days)
}
