package dev.qaportfolio.core.cleanup

import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.ExtensionContext
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Removes exactly what a test created, and nothing else.
 *
 * A test registers an undo action right after it creates something:
 * ```
 * @RegisterExtension
 * val cleanup = Cleanup()
 *
 * val pet = pets.create(newPet)
 * cleanup.defer("delete pet ${pet.id}") { pets.delete(pet.id) }
 * ```
 * Actions run after the test in reverse order, even if the test failed. There is deliberately
 * no "delete everything matching a name" helper: on a shared environment that removes other people's data.
 */
class Cleanup : AfterEachCallback {
    private val actions = ConcurrentLinkedDeque<Action>()

    fun defer(
        description: String,
        action: () -> Unit,
    ) {
        actions.push(Action(description, action))
    }

    override fun afterEach(context: ExtensionContext) = runAll()

    /** Runs every deferred action; a failing action does not stop the remaining ones. */
    fun runAll() {
        val failures = mutableListOf<Throwable>()
        while (true) {
            val next = actions.poll() ?: break
            runCatching(next.action).onFailure {
                log.warn("Cleanup step failed: {}", next.description, it)
                failures += IllegalStateException("Cleanup step failed: ${next.description}", it)
            }
        }
        if (failures.isNotEmpty()) {
            throw CleanupFailedException(failures)
        }
    }

    private class Action(
        val description: String,
        val action: () -> Unit,
    )

    private companion object {
        val log = LoggerFactory.getLogger(Cleanup::class.java)
    }
}

/** Leftover data makes later runs unreliable, so a failed cleanup fails the test instead of being swallowed. */
class CleanupFailedException(
    failures: List<Throwable>,
) : RuntimeException("${failures.size} cleanup step(s) failed: " + failures.joinToString("; ") { it.message.orEmpty() }) {
    init {
        failures.forEach(::addSuppressed)
    }
}
