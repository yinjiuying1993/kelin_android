package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Public preferences. Extra keys such as push_on / dnd_* fail under strict Json.
 */
@Serializable
data class UserPreferencesPublicDto(
    @SerialName("tts_on") val ttsOn: Boolean,
    @SerialName("visit_on") val visitOn: Boolean,
    val timezone: String,
    @SerialName("default_city") val defaultCity: String? = null,
    @SerialName("location_weather_on") val locationWeatherOn: Boolean,
    @SerialName("remote_search_on") val remoteSearchOn: Boolean,
)

@Serializable
data class PreferencesPatchDto(
    @SerialName("tts_on") val ttsOn: Boolean? = null,
    @SerialName("visit_on") val visitOn: Boolean? = null,
    val timezone: String? = null,
    @SerialName("default_city") val defaultCity: String? = null,
    @SerialName("location_weather_on") val locationWeatherOn: Boolean? = null,
    @SerialName("remote_search_on") val remoteSearchOn: Boolean? = null,
)

@Serializable
data class PatchSpiritRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("expected_version") val expectedVersion: Int,
    val name: String? = null,
    val preferences: PreferencesPatchDto? = null,
)

/**
 * Feature flags. image_feed is not public and must fail if present.
 */
@Serializable
data class FeatureFlagsDto(
    @SerialName("remote_search") val remoteSearch: Boolean,
)
