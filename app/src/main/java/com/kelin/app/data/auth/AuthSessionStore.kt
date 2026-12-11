package com.kelin.app.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal interface AuthSessionStore {
    suspend fun load(): AuthSession?
    suspend fun save(session: AuthSession)
    suspend fun clear()
}

/** One atomic ciphertext value per project and environment; the AES key never leaves Android Keystore. */
internal class KeystoreAuthSessionStore(context: Context, namespace: String) : AuthSessionStore {
    private val alias = "kelin.auth." + MessageDigest.getInstance("SHA-256")
        .digest(namespace.toByteArray()).joinToString("") { "%02x".format(it) }
    private val preferences = context.applicationContext.getSharedPreferences(alias, Context.MODE_PRIVATE)

    override suspend fun load(): AuthSession? = onDisk {
        val value = preferences.getString(SESSION, null) ?: return@onDisk null
        val encrypted = Base64.getDecoder().decode(value)
        require(encrypted.size > IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            requireNotNull(existingKey()),
            GCMParameterSpec(TAG_BITS, encrypted.copyOfRange(0, IV_BYTES)),
        )
        val plain = cipher.doFinal(encrypted, IV_BYTES, encrypted.size - IV_BYTES)
        Json.decodeFromString(AuthSession.serializer(), plain.decodeToString())
    }

    override suspend fun save(session: AuthSession) = onDisk {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val key = existingKey() ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
        cipher.init(Cipher.ENCRYPT_MODE, key)
        check(cipher.iv.size == IV_BYTES)
        val plain = Json.encodeToString(AuthSession.serializer(), session).toByteArray()
        val value = Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(plain))
        check(preferences.edit().putString(SESSION, value).commit())
    }

    override suspend fun clear() = onDisk {
        check(preferences.edit().remove(SESSION).commit())
    }

    private fun existingKey(): SecretKey? = KeyStore.getInstance(KEYSTORE).run {
        load(null)
        getKey(alias, null) as? SecretKey
    }

    private suspend fun <T> onDisk(action: () -> T): T = withContext(Dispatchers.IO) {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A storage failure is not equivalent to a new installation.
            throw ApiRequestException(AppError.Unknown(""))
        }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val SESSION = "session"
    }
}
