package com.kelin.app

import android.app.Application
import com.kelin.app.config.AppConfig
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.auth.AuthApi
import com.kelin.app.data.auth.AuthSessionStore
import com.kelin.app.data.auth.KeystoreAuthSessionStore
import com.kelin.app.data.auth.SupabaseAuthApi
import com.kelin.app.data.auth.SupabaseSessionManager
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.bootstrap.HttpBootstrapService
import com.kelin.app.data.hatch.HttpHatchService
import com.kelin.app.data.local.AccountDiskStorage
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.feature.launch.BootstrapStartup
import com.kelin.app.feature.launch.ConsentDocuments
import com.kelin.app.feature.launch.HatchFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.io.File
import java.io.IOException
import java.net.URI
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
        AppServices.create(
            authApi = SupabaseAuthApi(config.supabaseUrl, config.supabaseAnonKey),
            authStore = KeystoreAuthSessionStore(this, "${config.environment.raw}:${config.supabaseUrl.toString().trimEnd('/')}"),
            apiBaseUrl = config.apiBaseUrl,
            local = AccountDiskStorage(File(noBackupFilesDir, "account-storage/$namespace")),
            applicationScope = applicationScope,
        )
    }
}

internal class AppServices(
    val auth: SupabaseSessionManager,
    val api: KelinApiClient,
    val local: AccountDiskStorage,
    val startup: BootstrapStartup,
    val hatch: HatchFlow,
) {
    companion object {
        internal fun create(
            authApi: AuthApi,
            authStore: AuthSessionStore,
            apiBaseUrl: URI,
            local: AccountDiskStorage,
            applicationScope: CoroutineScope,
            http: OkHttpClient = OkHttpClient(),
        ): AppServices {
            var bootstrapSession: BootstrapSession? = null
            val auth = SupabaseSessionManager(
                auth = authApi,
                store = authStore,
                applicationScope = applicationScope,
                onAccountCleared = { accountId ->
                    try {
                        bootstrapSession?.logout()
                    } catch (_: IOException) {
                        // Disk cleanup below still removes the account file.
                    } finally {
                        local.clearAccount(accountId)
                    }
                },
            )
            val api = KelinApiClient(apiBaseUrl, auth, http)
            val session = BootstrapSession(
                sessionStore = SessionStore(),
                localStore = local.bootstrap,
                coordinator = BootstrapCoordinator(),
                service = HttpBootstrapService(api),
            ).also { bootstrapSession = it }
            val hatch = HatchFlow(
                documents = ConsentDocuments.defaultHatchDocuments(),
                store = local.pendingHatch,
                service = HttpHatchService(api),
            )
            return AppServices(auth, api, local, BootstrapStartup(session), hatch)
        }
    }
}
