package com.kelin.app.debug

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.FeatureFlags
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.feature.launch.BootstrapStartup
import com.kelin.app.feature.launch.BootstrapStartupScreen
import com.kelin.app.feature.launch.HatchDocument
import com.kelin.app.feature.launch.HatchDocuments
import com.kelin.app.feature.launch.HatchFlow
import com.kelin.app.feature.launch.HatchService
import com.kelin.app.feature.launch.PendingHatch
import com.kelin.app.feature.launch.PendingHatchStore
import java.util.UUID

/** Reachable only from the sample-auth Debug panel. No real credentials or network. */
@Composable
internal fun HatchMockDemo(onClose: () -> Unit) {
    val demo = remember {
        val accountId = UUID.randomUUID()
        var firstAttemptId: String? = null
        var spirit: Spirit? = null
        val startup = BootstrapStartup(
            BootstrapSession(SessionStore(), InMemoryBootstrapLocalStore(), BootstrapCoordinator()) {
                mockBootstrapSnapshot(spirit)
            },
        )
        val flow = HatchFlow(
            documents = HatchDocuments(
                "mock",
                HatchDocument("mock", "本说明仅用于检查用户说明的展示，不是正式用户协议。"),
                HatchDocument("mock", "本演示不访问网络，关闭后会清除演示进度。"),
            ),
            store = object : PendingHatchStore {
                private var pending: PendingHatch? = null
                override suspend fun read(accountId: UUID) = pending
                override suspend fun save(accountId: UUID, pending: PendingHatch) { this.pending = pending }
                override suspend fun clear(accountId: UUID) { pending = null }
            },
            service = HatchService { account, request ->
                check(account == accountId)
                if (firstAttemptId == null) {
                    firstAttemptId = request.clientId
                    throw ApiRequestException(AppError.TimedOut)
                }
                check(request.clientId == firstAttemptId)
                spirit = Spirit(
                    UUID.fromString(request.clientId), request.name, request.egg, "ABCD2345",
                    SpiritStage.WHELP, PresenceStatus.HOME, 1, MockTime, MockTime,
                )
            },
        )
        Triple(accountId, startup, flow)
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding()) {
                TextButton(onClick = onClose) { Text("关闭孵化 Mock（首次提交模拟超时）") }
                BootstrapStartupScreen(startup = demo.second, accountId = demo.first, hatch = demo.third)
            }
        }
    }
}

internal fun mockBootstrapSnapshot(spirit: Spirit?): BootstrapSnapshot = BootstrapSnapshot(
    schemaVersion = 2,
    snapshotVersion = if (spirit == null) 0 else 1,
    apiVersion = "mock",
    spirit = spirit,
    room = spirit?.let { RoomSnapshot(StageImageKey.WHELP_IMAGE, null, "在家", PresenceStatus.HOME) },
    latestMemories = emptyList(),
    unreadPostcards = emptyList(),
    quotas = emptyList(),
    featureFlags = FeatureFlags(remoteSearch = false),
    serverTime = MockTime,
    requestId = "debug-bootstrap",
)

internal const val MockTime = "2026-09-08T00:00:00Z"
