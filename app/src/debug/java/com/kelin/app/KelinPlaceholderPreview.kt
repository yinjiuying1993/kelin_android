package com.kelin.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.kelin.app.config.AppConfig
import com.kelin.app.ui.theme.KelinTheme

/** Debug preview only. Release does not compile this file. */
@Preview(showBackground = true)
@Composable
private fun KelinPlaceholderPreview() {
    val previewConfig = AppConfig.fromFields(
        supabaseUrl = "https://example.supabase.co",
        supabaseAnonKey = "preview-anon-key",
        apiBaseUrl = "http://10.0.2.2:8000",
        appEnv = "dev",
    )
    KelinTheme {
        KelinPlaceholder(config = previewConfig)
    }
}
