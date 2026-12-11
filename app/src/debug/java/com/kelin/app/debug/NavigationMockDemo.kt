package com.kelin.app.debug

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.chat.ChatService
import com.kelin.app.data.chat.FakeChatService
import com.kelin.app.data.chat.MessagesService
import com.kelin.app.data.local.AccountDiskStorage
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.ChatTurnResult
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.MessagesPage
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.feature.launch.BootstrapStartup
import com.kelin.app.feature.launch.BootstrapStartupScreen
import com.kelin.app.feature.launch.RoomChatServices
import java.io.File
import java.util.UUID

/** Changes the simulated server snapshot, not the navigation gate. */
@Composable
internal fun NavigationMockDemo(
    onClose: () -> Unit,
    withChat: Boolean = false,
    withMemories: Boolean = false,
    withWizard: Boolean = false,
) {
    val context = LocalContext.current.applicationContext
    val disk = remember(context, withChat, withMemories, withWizard) {
        val directory = when {
            withChat -> "debug-chat-storage"
            withMemories -> "debug-memory-storage"
            withWizard -> "debug-wizard-storage"
            else -> "debug-navigation-storage"
        }
        AccountDiskStorage(File(context.cacheDir, directory))
    }
    val spirits = remember { mutableStateMapOf(0 to true, 1 to true) }
    var accountIndex by remember { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }
    var offline by remember { mutableStateOf(false) }
    val account = accountIndex
    val accountId = UUID(0, account.toLong() + 1)
    val accountLabel = if (account == 0) "甲" else "乙"
    val memories = remember(account, withMemories) { if (withMemories) memoryMockService(account) else null }
    val wizardAccounts = remember { mutableMapOf<Int, KelinApiClient>() }
    val wizard = remember(account, withWizard) {
        if (withWizard) wizardAccounts.getOrPut(account) {
            WizardFixtureApi(pageSize = 2, loseFirstWriteResponse = true).client()
        } else null
    }
    val chat = remember(disk, account, withChat) {
        if (!withChat) null else {
            var firstWrite = true
            val server = FakeChatService { key, content ->
                val turn = FakeChatService.defaultTurn(key, content)
                turn.copy(resource = turn.resource.copy(
                    userMessage = turn.resource.userMessage.copy(id = key),
                    spiritMessage = turn.resource.spiritMessage.copy(
                        id = UUID.nameUUIDFromBytes("reply-$key".encodeToByteArray()),
                        content = "这是一条 Mock 夹具回复。",
                    ),
                ))
            }
            val gateway = object : ChatService {
                override suspend fun sendMessage(
                    clientMessageId: UUID,
                    content: String,
                    context: ChatContext,
                    source: ChatSource,
                    overlay: ChatSessionOverlay,
                ): ChatTurnResult {
                    if (firstWrite) {
                        firstWrite = false
                        throw ChatMutationError.NetworkUnavailable
                    }
                    return server.sendMessage(clientMessageId, content, context, source, overlay)
                }
            }
            val history = object : MessagesService {
                override suspend fun fetchMessages(cursor: String?, limit: Int) =
                    MessagesPage(emptyList(), nextCursor = null, hasMore = false, snapshotAt = null)
            }
            RoomChatServices(gateway, history, disk.chatHistory)
        }
    }
    val startup = remember(account, offline) {
        BootstrapStartup(
            BootstrapSession(SessionStore(), disk.bootstrap, BootstrapCoordinator()) {
                if (offline) throw ApiRequestException(AppError.NetworkUnavailable)
                val spirit = if (spirits[account] == true) {
                    Spirit(
                        UUID(1, account.toLong() + 1), "演示精灵$accountLabel", EggType.WARM, "ABCD2345",
                        SpiritStage.WHELP, PresenceStatus.HOME, 1, MockTime, MockTime,
                    )
                } else {
                    null
                }
                mockBootstrapSnapshot(spirit)
            },
        )
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding()) {
                Row {
                    TextButton(onClick = onClose) { Text("关闭 Mock") }
                    TextButton(onClick = { accountIndex = 1 - account }) { Text("切换账号（$accountLabel）") }
                    TextButton(onClick = {
                        spirits[account] = spirits[account] != true
                        revision++
                    }) { Text(if (spirits[account] == true) "移除精灵" else "恢复精灵") }
                }
                TextButton(onClick = { offline = !offline }) {
                    Text(if (offline) "联机重开（Mock）" else "离线重开（从磁盘读取）")
                }
                if (withChat) Text("普通对话 Mock · 首次发送模拟断线")
                if (withMemories) Text("记忆 Mock · 首次纠正模拟断线")
                if (withWizard) Text("巫师 Mock · 首次写入模拟响应丢失")
                BootstrapStartupScreen(
                    startup = startup, accountId = accountId, refreshKey = revision, chat = chat, memories = memories,
                    wizardClient = wizard,
                    wizardPending = disk.wizardPending.takeIf { withWizard },
                )
            }
        }
    }
}
