package com.kelin.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelin.app.config.AppConfig
import com.kelin.app.config.AppConfigError
import com.kelin.app.config.ConfigException
import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import androidx.compose.ui.platform.LocalContext
import com.kelin.app.data.audio.AndroidTtsAudioPlayer
import com.kelin.app.data.audio.AndroidVoiceRecorder
import com.kelin.app.data.auth.SupabaseSessionManager
import com.kelin.app.data.chat.HttpChatServices
import com.kelin.app.data.chat.HttpSpeechService
import com.kelin.app.data.memory.HttpMemoryService
import com.kelin.app.debug.DebugPanelHost
import com.kelin.app.feature.launch.BootstrapStartupScreen
import com.kelin.app.feature.launch.RoomChatServices
import com.kelin.app.ui.ConfigurationErrorScreen
import com.kelin.app.ui.theme.KelinTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val kelin = application as KelinApplication
        setContent {
            KelinTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    kelin.configuration.fold(
                        onSuccess = { config ->
                            if (BuildConfig.DEBUG && config.usesSampleAuth) {
                                KelinPlaceholder(config = config)
                            } else {
                                AuthStartup(services = kelin.services)
                            }
                        },
                        onFailure = { throwable ->
                            val error = (throwable as? ConfigException)?.error
                                ?: AppConfigError.MissingValue("unknown")
                            ConfigurationErrorScreen(error = error)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthStartup(services: AppServices) {
    val context = LocalContext.current.applicationContext
    val auth: SupabaseSessionManager = services.auth
    val activeAccount by auth.activeAccountId.collectAsState()
    val chatServices = remember(services, context) {
        val httpChat = HttpChatServices(services.api)
        val httpSpeech = HttpSpeechService(services.api)
        RoomChatServices(
            chat = httpChat,
            messages = httpChat,
            cache = services.local.chatHistory,
            speech = httpSpeech,
            recorderFactory = { onInterrupt -> AndroidVoiceRecorder(context, onInterrupt) },
            ttsPlayerFactory = { onInterrupt ->
                AndroidTtsAudioPlayer(context, services.api.httpClient, onInterrupt)
            },
        )
    }
    val memoryService = remember(services) { HttpMemoryService(services.api) }
    var attempt by remember { mutableIntStateOf(0) }
    var opened by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AppError?>(null) }
    LaunchedEffect(auth, attempt) {
        opened = false
        failure = null
        try {
            auth.open()
            opened = true
        } catch (error: ApiRequestException) {
            failure = error.error
        }
    }

    val error = failure ?: AppError.Unauthenticated.takeIf { opened && activeAccount == null }
    val accountId = activeAccount
    when {
        error != null -> AuthStatusMessage {
            val copy = ErrorCopy.app(error)
            Text(copy.title, style = MaterialTheme.typography.titleLarge)
            Text(copy.message)
            Button(onClick = { attempt += 1 }) { Text("再试一次") }
        }
        opened && accountId != null -> BootstrapStartupScreen(
            startup = services.startup,
            accountId = accountId,
            chat = chatServices,
            memories = memoryService,
            wizardClient = services.api,
            craftClient = services.api,
            wizardPending = services.local.wizardPending,
            askClient = services.api,
            spiritChatClient = services.api,
            roomClient = services.api,
        )
        else -> AuthStatusMessage {
            CircularProgressIndicator()
            Text("正在连接…")
        }
    }
}

@Composable
private fun AuthStatusMessage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
internal fun KelinPlaceholder(
    config: AppConfig,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Text("请配置真实的 secrets.properties 以连接线上服务。", modifier = Modifier.align(Alignment.Center))
        DebugPanelHost(
            environment = config.environment.raw,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}
