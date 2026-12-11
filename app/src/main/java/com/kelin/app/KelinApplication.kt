package com.kelin.app

import android.app.Application
import com.kelin.app.config.AppConfig
import com.kelin.app.data.auth.KeystoreAuthSessionStore
import com.kelin.app.data.auth.SupabaseAuthApi
import com.kelin.app.data.auth.SupabaseSessionManager
import com.kelin.app.data.local.AccountDiskStorage
import com.kelin.app.data.network.KelinApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.UUID

class KelinApplication : Application() {
    internal val configuration by lazy { AppConfig.loadFromBuildConfig() }
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal val services: AppServices by lazy {
        val config = configuration.getOrThrow()
        check(!config.usesSampleAuth)
        val namespace = UUID.nameUUIDFromBytes(
            "${config.environment.raw}:${config.supabaseUrl}:${config.apiBaseUrl}".encodeToByteArray(),
        )
        val local = AccountDiskStorage(File(noBackupFilesDir, "account-storage/$namespace"))
        val auth = SupabaseSessionManager(
            auth = SupabaseAuthApi(config.supabaseUrl, config.supabaseAnonKey),
            store = KeystoreAuthSessionStore(this, "${config.environment.raw}:${config.supabaseUrl.toString().trimEnd('/')}"),
            applicationScope = applicationScope,
            onAccountCleared = local::clearAccount,
        )
        AppServices(auth, KelinApiClient(config.apiBaseUrl, auth), local)
    }
}

internal class AppServices(
    val auth: SupabaseSessionManager,
    val api: KelinApiClient,
    val local: AccountDiskStorage,
)
