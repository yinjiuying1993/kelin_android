package com.kelin.app.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppConfigTest {
    @Test
    fun validFieldsLoad() {
        val config = AppConfig.fromFields(
            supabaseUrl = "https://example.supabase.co",
            supabaseAnonKey = "anon-key",
            apiBaseUrl = "http://10.0.2.2:8000",
            appEnv = "dev",
        )
        assertEquals(AppRuntimeEnvironment.DEVELOPMENT, config.environment)
        assertEquals("10.0.2.2", config.apiBaseUrl.host)
    }

    @Test
    fun emptyValueIsMissing() {
        val error = runCatching {
            AppConfig.fromFields(
                supabaseUrl = "https://example.supabase.co",
                supabaseAnonKey = " ",
                apiBaseUrl = "http://10.0.2.2:8000",
                appEnv = "dev",
            )
        }.exceptionOrNull() as ConfigException
        assertTrue(error.error is AppConfigError.MissingValue)
        assertEquals(
            AppConfig.KEY_SUPABASE_ANON_KEY,
            (error.error as AppConfigError.MissingValue).key,
        )
    }

    @Test
    fun replaceWithPlaceholderRejected() {
        val error = runCatching {
            AppConfig.fromFields(
                supabaseUrl = "https://example.supabase.co",
                supabaseAnonKey = "REPLACE_WITH_SUPABASE_ANON_KEY",
                apiBaseUrl = "http://10.0.2.2:8000",
                appEnv = "dev",
            )
        }.exceptionOrNull() as ConfigException
        assertTrue(error.error is AppConfigError.UnresolvedPlaceholder)
    }

    @Test
    fun invalidUrlRejected() {
        val error = runCatching {
            AppConfig.fromFields(
                supabaseUrl = "not-a-url",
                supabaseAnonKey = "anon-key",
                apiBaseUrl = "http://10.0.2.2:8000",
                appEnv = "dev",
            )
        }.exceptionOrNull() as ConfigException
        assertTrue(error.error is AppConfigError.InvalidUrl)
    }

    @Test
    fun invalidEnvRejected() {
        val error = runCatching {
            AppConfig.fromFields(
                supabaseUrl = "https://example.supabase.co",
                supabaseAnonKey = "anon-key",
                apiBaseUrl = "http://10.0.2.2:8000",
                appEnv = "staging",
            )
        }.exceptionOrNull() as ConfigException
        assertEquals(AppConfigError.InvalidEnvironment, error.error)
    }

    @Test
    fun releaseRequiresHttpsEvenWhenConfiguredForDev() {
        assertEquals(
            AppConfigError.HttpsRequired(AppConfig.KEY_API_BASE_URL),
            releaseError(apiBaseUrl = "http://10.0.2.2:8000"),
        )
        assertEquals(
            AppConfigError.HttpsRequired(AppConfig.KEY_SUPABASE_URL),
            releaseError(supabaseUrl = "http://project.example.org"),
        )
    }

    @Test
    fun releaseRejectsCopiedDebugPlaceholders() {
        assertEquals(
            AppConfigError.UnresolvedPlaceholder(AppConfig.KEY_SUPABASE_URL),
            releaseError(supabaseUrl = "https://example.supabase.co"),
        )
        assertEquals(
            AppConfigError.UnresolvedPlaceholder(AppConfig.KEY_SUPABASE_ANON_KEY),
            releaseError(anonKey = "debug-anon-key-not-for-production"),
        )
    }

    @Test
    fun releaseWithValidHttpsConfigurationLoads() {
        val config = AppConfig.fromFields(
            supabaseUrl = "https://project.example.org",
            supabaseAnonKey = "test-key",
            apiBaseUrl = "https://api.example.org",
            appEnv = "prod",
            isDebugBuild = false,
        )
        assertEquals(AppRuntimeEnvironment.PRODUCTION, config.environment)
        assertEquals("https", config.apiBaseUrl.scheme)
    }

    private fun releaseError(
        supabaseUrl: String = "https://project.example.org",
        anonKey: String = "test-key",
        apiBaseUrl: String = "https://api.example.org",
    ): AppConfigError = (runCatching {
        AppConfig.fromFields(supabaseUrl, anonKey, apiBaseUrl, appEnv = "dev", isDebugBuild = false)
    }.exceptionOrNull() as ConfigException).error
}
