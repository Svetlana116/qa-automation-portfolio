package dev.qaportfolio.core.json

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

/** One Jackson mapper for requests, responses and test resources, so dates and nulls serialize the same way everywhere. */
object Json {
    val mapper: ObjectMapper =
        jacksonObjectMapper()
            .registerModule(JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            // An absent optional field is omitted rather than sent as an explicit null.
            .setDefaultPropertyInclusion(JsonInclude.Include.NON_NULL)

    fun pretty(value: Any?): String = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(value)
}
