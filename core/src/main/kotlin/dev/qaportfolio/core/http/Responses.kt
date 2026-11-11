package dev.qaportfolio.core.http

import io.restassured.response.ValidatableResponse

/** Deserializes the response body with the shared Jackson mapper. */
inline fun <reified T> ValidatableResponse.bodyAs(): T = extract().body().`as`(T::class.java)

/** Response body as plain text, for endpoints that do not answer with JSON. */
fun ValidatableResponse.bodyText(): String = extract().body().asString()
