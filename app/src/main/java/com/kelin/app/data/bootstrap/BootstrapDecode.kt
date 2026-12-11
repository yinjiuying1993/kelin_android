package com.kelin.app.data.bootstrap

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot
import kotlinx.serialization.SerializationException

/**
 * Strict bootstrap decode. Callers must not catch this and invent an empty room.
 */
object BootstrapDecode {
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    fun decodeEnvelopeOrThrow(rawJson: String): BootstrapSnapshot {
        val envelope = try {
            KelinJson.api.decodeFromString(envelopeSerializer, rawJson)
        } catch (error: SerializationException) {
            throw BootstrapDecodeException("bootstrap json decode failed", error)
        }
        return try {
            BootstrapMapper.toDomain(envelope)
        } catch (error: IllegalArgumentException) {
            throw BootstrapDecodeException("bootstrap mapping failed", error)
        } catch (error: IllegalStateException) {
            throw BootstrapDecodeException("bootstrap mapping failed", error)
        }
    }
}

class BootstrapDecodeException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
