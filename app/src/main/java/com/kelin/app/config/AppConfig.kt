package com.kelin.app.config

import com.kelin.app.BuildConfig
import java.net.URI

enum class AppRuntimeEnvironment(val raw: String) {
    DEVELOPMENT("dev"),
    PRODUCTION("prod"),
    ;

    companion object {
        fun fromRaw(value: String): AppRuntimeEnvironment? =
            entries.firstOrNull { it.raw == value }
    }
}

sealed class AppConfigError {
    data class MissingValue(val key: String) : AppConfigError()
    data class UnresolvedPlaceholder(val key: String) : AppConfigError()
    data class InvalidUrl(val key: String) : AppConfigError()
    data class HttpsRequired(val key: String) : AppConfigError()
    data object InvalidEnvironment : AppConfigError()
}

data class AppConfig(
    val supabaseUrl: URI,
    val supabaseAnonKey: String,
    val apiBaseUrl: URI,
    val environment: AppRuntimeEnvironment,
) {
    val usesSampleAuth: Boolean
        get() = supabaseUrl.host.equals(SAMPLE_AUTH_HOST, ignoreCase = true) || supabaseAnonKey == SAMPLE_AUTH_KEY

    companion object {
        const val KEY_SUPABASE_URL = "SUPABASE_URL"
        const val KEY_SUPABASE_ANON_KEY = "SUPABASE_ANON_KEY"
        const val KEY_API_BASE_URL = "API_BASE_URL"
        const val KEY_APP_ENV = "APP_ENV"
        private const val SAMPLE_AUTH_HOST = "example.supabase.co"
        private const val SAMPLE_AUTH_KEY = "debug-anon-key-not-for-production"

        fun loadFromBuildConfig(): Result<AppConfig> = runCatching {
            fromFields(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
                apiBaseUrl = BuildConfig.API_BASE_URL,
                appEnv = BuildConfig.APP_ENV,
            )
        }

        fun fromFields(
            supabaseUrl: String,
            supabaseAnonKey: String,
            apiBaseUrl: String,
            appEnv: String,
            isDebugBuild: Boolean = BuildConfig.DEBUG,
        ): AppConfig {
            val supabaseUrlValue = requiredValue(KEY_SUPABASE_URL, supabaseUrl)
            val anonKey = requiredValue(KEY_SUPABASE_ANON_KEY, supabaseAnonKey)
            val apiBaseUrlValue = requiredValue(KEY_API_BASE_URL, apiBaseUrl)
            val environmentValue = requiredValue(KEY_APP_ENV, appEnv)
            val environment = AppRuntimeEnvironment.fromRaw(environmentValue)
                ?: throw ConfigException(AppConfigError.InvalidEnvironment)
            val authUrl = parseHttpUrl(KEY_SUPABASE_URL, supabaseUrlValue, isDebugBuild)
            if (!isDebugBuild && authUrl.host.equals(SAMPLE_AUTH_HOST, ignoreCase = true)) {
                throw ConfigException(AppConfigError.UnresolvedPlaceholder(KEY_SUPABASE_URL))
            }
            if (!isDebugBuild && anonKey == SAMPLE_AUTH_KEY) {
                throw ConfigException(AppConfigError.UnresolvedPlaceholder(KEY_SUPABASE_ANON_KEY))
            }

            return AppConfig(
                supabaseUrl = authUrl,
                supabaseAnonKey = anonKey,
                apiBaseUrl = parseHttpUrl(KEY_API_BASE_URL, apiBaseUrlValue, isDebugBuild),
                environment = environment,
            )
        }

        private fun requiredValue(key: String, raw: String): String {
            val value = raw.trim()
            if (value.isEmpty()) {
                throw ConfigException(AppConfigError.MissingValue(key))
            }
            if (value.contains("\$(") || value.contains("REPLACE_WITH_")) {
                throw ConfigException(AppConfigError.UnresolvedPlaceholder(key))
            }
            return value
        }

        private fun parseHttpUrl(key: String, value: String, allowCleartext: Boolean): URI {
            val uri = try {
                URI(value)
            } catch (_: Exception) {
                throw ConfigException(AppConfigError.InvalidUrl(key))
            }
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") {
                throw ConfigException(AppConfigError.InvalidUrl(key))
            }
            if (uri.host.isNullOrBlank() || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
                throw ConfigException(AppConfigError.InvalidUrl(key))
            }
            if (!allowCleartext && scheme != "https") {
                throw ConfigException(AppConfigError.HttpsRequired(key))
            }
            return uri
        }
    }
}

class ConfigException(val error: AppConfigError) : Exception(error.toString())

fun AppConfigError.toUserMessage(): String = when (this) {
    is AppConfigError.MissingValue -> "缺少配置：$key"
    is AppConfigError.UnresolvedPlaceholder -> "配置仍是占位符：$key"
    is AppConfigError.InvalidUrl -> "配置不是合法 http(s) URL：$key"
    is AppConfigError.HttpsRequired -> "正式构建必须使用 HTTPS：$key"
    AppConfigError.InvalidEnvironment -> "APP_ENV 只能是 dev 或 prod"
}
