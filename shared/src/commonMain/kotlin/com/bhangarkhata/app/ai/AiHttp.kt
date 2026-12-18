package com.bhangarkhata.app.ai

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal val aiJson = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

/** An HTTP client for the yard's server and the weather: JSON both ways, errors left to the caller. */
internal fun aiHttpClient(requestTimeoutMillis: Long): HttpClient = HttpClient {
    install(ContentNegotiation) { json(aiJson) }
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        this.requestTimeoutMillis = requestTimeoutMillis
    }
    expectSuccess = false
}
