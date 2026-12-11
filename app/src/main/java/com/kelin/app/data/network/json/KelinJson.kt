package com.kelin.app.data.network.json

import kotlinx.serialization.json.Json

/** Strict API JSON: unknown keys and unknown enums fail observably. */
object KelinJson {
    val api: Json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        explicitNulls = true
        coerceInputValues = false
        encodeDefaults = true
    }
}
