package com.kelin.app.feature.launch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinLayout
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private enum class HatchStep {
    AGREEMENT,
    EGG_SELECTION,
}

/**
 * Coordinates pre-room Launch -> Agreement -> Egg Selection -> Incubating / Transition -> Room.
 * Standalone `AgreementScreen` and `EggSelectionScreen` mirror iOS 1:1.
 */
@Composable
internal fun HatchScreen(
    flow: HatchFlow,
    accountId: UUID,
    refresh: suspend () -> BootstrapDestination,
    onEnterRoom: (BootstrapDestination.Room) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<PendingHatch?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var loadAttempt by remember { mutableIntStateOf(0) }
    var agreementAccepted by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf(HatchStep.AGREEMENT) }
    var selectedOption by remember { mutableStateOf(EggSelectionOption.DEFAULT) }
    var busy by remember { mutableStateOf(false) }
    var transitioning by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<HatchOutcome?>(null) }

    suspend fun reload() {
        loadFailed = false
        try {
            pending = flow.pending(accountId)
            loaded = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
        }
    }

    fun runAction(block: suspend () -> HatchOutcome) {
        if (busy || transitioning) return
        busy = true
        outcome = null
        scope.launch {
            try {
                val result = block()
                outcome = result
                val entered = result as? HatchOutcome.EnterRoom
                if (entered != null) {
                    transitioning = true
                    delay(650)
                    onEnterRoom(entered.destination)
                } else {
                    reload()
                }
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(loadAttempt) { reload() }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            loadFailed -> {
                LaunchGateScreen(
                    phase = LaunchGatePhase.RecoverableError(AppError.Unknown("")),
                    onRetry = { loadAttempt++ },
                )
            }
            !loaded -> {
                LaunchGateScreen(
                    phase = LaunchGatePhase.Loading,
                    onRetry = {},
                )
            }
            pending != null -> {
                val saved = checkNotNull(pending)
                PendingHatchResumeView(
                    pending = saved,
                    errorMessage = hatchErrorMessage(outcome),
                    isBusy = busy || transitioning,
                    onRetry = { runAction { flow.retry(accountId, refresh) } },
                )
            }
            step == HatchStep.AGREEMENT -> {
                AgreementScreen(
                    isAccepted = agreementAccepted,
                    onToggleAccepted = {
                        agreementAccepted = !agreementAccepted
                        outcome = null
                    },
                    onStartHatch = {
                        if (agreementAccepted) {
                            outcome = null
                            step = HatchStep.EGG_SELECTION
                        }
                    },
                    documentVersion = flow.documents.aiDisclosureVersion,
                )
            }
            else -> {
                val confirmedAgreement = HatchAgreement(
                    aiAccepted = agreementAccepted,
                    termsDisplayed = true,
                    noticeDisplayed = true,
                )
                val submitCurrentEgg: () -> Unit = {
                    runAction {
                        flow.submit(accountId, selectedOption.eggType, confirmedAgreement, refresh)
                    }
                }
                EggSelectionScreen(
                    selectedOption = selectedOption,
                    onSelectOption = {
                        selectedOption = it
                        outcome = null
                    },
                    onBackToAgreement = {
                        outcome = null
                        step = HatchStep.AGREEMENT
                    },
                    onSubmit = submitCurrentEgg,
                    isSubmitting = busy || transitioning,
                    errorMessage = hatchErrorMessage(outcome),
                    onRetry = submitCurrentEgg,
                )
            }
        }

        if (busy || transitioning) {
            HatchTransitionOverlay(fadingOut = transitioning)
        }
    }
}

@Composable
private fun PendingHatchResumeView(
    pending: PendingHatch,
    errorMessage: String?,
    isBusy: Boolean,
    onRetry: () -> Unit,
) {
    val option = EggSelectionOption.fromEggType(pending.request.egg)

    KelinScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .padding(bottom = KelinSpacing.standard),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.8f))

            IncubatingEggView()

            Text(
                text = "继续孵化",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.largeTitle.size,
                lineHeight = KelinTypography.largeTitle.lineHeight,
                modifier = Modifier.padding(top = KelinSpacing.section),
            )

            Text(
                text = "已选：${option.title}（${option.subtitle}）",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = KelinSpacing.small),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    color = KelinColor.danger,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = KelinSpacing.compact),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            val shape = RoundedCornerShape(KelinRadius.small)
            Box(
                modifier = Modifier
                    .widthIn(max = KelinLayout.standardContentWidth)
                    .fillMaxWidth()
                    .height(KelinSize.primaryButtonHeight)
                    .clip(shape)
                    .background(KelinColor.accent)
                    .clickable(enabled = !isBusy, role = Role.Button, onClick = onRetry),
                contentAlignment = Alignment.Center,
            ) {
                if (isBusy) {
                    KelinLoadingDots(color = KelinColor.textPrimary)
                } else {
                    Text(
                        text = if (pending.refreshOnly) "重新检查房间" else "重试原请求",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.body.size,
                        lineHeight = KelinTypography.body.lineHeight,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private fun hatchErrorMessage(outcome: HatchOutcome?): String? = when (outcome) {
    is HatchOutcome.Retry -> outcome.error?.let {
        when (it) {
            AppError.NetworkUnavailable, AppError.TimedOut -> "连不上，再试一次"
            else -> ErrorCopy.app(it).message
        }
    } ?: "连不上，再试一次"
    is HatchOutcome.Rejected -> ErrorCopy.app(outcome.error).message
    HatchOutcome.StorageUnavailable -> "无法保存孵化进度，请重试。"
    else -> null
}
