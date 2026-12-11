package com.kelin.app.domain.model

import kotlinx.serialization.Serializable

/** Public preferences. No push_on / dnd_* notification fields. */
@Serializable
data class UserPreferences(
    val ttsOn: Boolean,
    val visitOn: Boolean,
    val timezone: String,
    val defaultCity: String?,
    val locationWeatherOn: Boolean,
    val remoteSearchOn: Boolean,
)

@Serializable
data class FeatureFlags(
    val remoteSearch: Boolean,
)
