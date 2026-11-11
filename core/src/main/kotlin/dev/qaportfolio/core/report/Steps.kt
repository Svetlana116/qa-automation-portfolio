package dev.qaportfolio.core.report

import dev.qaportfolio.core.json.Json
import io.qameta.allure.Allure

/** Runs [block] as a named Allure step and returns its result. */
fun <T> step(
    name: String,
    block: () -> T,
): T = Allure.step(name, Allure.ThrowableRunnable { block() })

/** Attaches [value] to the current step as pretty-printed JSON. */
fun attachJson(
    name: String,
    value: Any?,
) {
    Allure.attachment(name, "application/json", Json.pretty(value))
}

/** Attaches plain text to the current step. */
fun attachText(
    name: String,
    content: String,
) {
    Allure.attachment(name, "text/plain", content)
}
