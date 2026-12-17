package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.kelin.app.domain.model.RoomHostUiState
import kotlinx.coroutines.launch
import java.util.UUID

private sealed interface CraftPlace {
    data object Home : CraftPlace
    data object Teach : CraftPlace
    data object Redeem : CraftPlace
    data class Detail(val craftId: UUID) : CraftPlace
    data class SelfTest(val context: CraftSelfTestContext) : CraftPlace
}

/**
 * Craft tab host matching iOS `CraftHostView`.
 * Spirit gate clears the stack. Server scores / visibility stay authoritative.
 */
@Composable
internal fun CraftHostScreen(
    bundle: CraftBundle,
    roomState: RoomHostUiState,
    modifier: Modifier = Modifier,
    onRootChanged: (Boolean) -> Unit = {},
) {
    if (!bundle.hasSpirit()) {
        LaunchedEffect(Unit) { onRootChanged(true) }
        CraftSpiritRequiredScreen(modifier = modifier)
        return
    }

    val scope = rememberCoroutineScope()
    var place by remember(bundle) { mutableStateOf<CraftPlace>(CraftPlace.Home) }
    val teachForm = remember(bundle) { bundle.teachForm() }
    val offline = roomState !is RoomHostUiState.Ready || roomState.isRefreshing
    val spiritName = bundle.spiritName()
    val spiritStage = bundle.spiritStage()
    val atRoot = place is CraftPlace.Home

    LaunchedEffect(atRoot) { onRootChanged(atRoot) }

    LaunchedEffect(bundle, offline) {
        bundle.feature.isOffline = offline
        bundle.feature.refresh()
    }

    fun goHomeAndRefresh() {
        place = CraftPlace.Home
        scope.launch { bundle.feature.refresh() }
    }

    BackHandler(enabled = place !is CraftPlace.Home) {
        when (val current = place) {
            is CraftPlace.SelfTest -> {
                place = current.context.craftId?.let { CraftPlace.Detail(it) } ?: CraftPlace.Teach
            }
            CraftPlace.Teach -> {
                teachForm.resetDraft()
                place = CraftPlace.Home
            }
            is CraftPlace.Detail -> goHomeAndRefresh()
            CraftPlace.Redeem -> place = CraftPlace.Home
            CraftPlace.Home -> Unit
        }
    }

    when (val current = place) {
        CraftPlace.Home -> CraftHomeScreen(
            model = bundle.feature,
            spiritStage = spiritStage,
            scope = scope,
            onRedeem = { place = CraftPlace.Redeem },
            onTeach = {
                teachForm.resetDraft()
                place = CraftPlace.Teach
            },
            onSkill = { skill -> place = CraftPlace.Detail(skill.id) },
            modifier = modifier,
        )
        CraftPlace.Teach -> TeachSkillScreen(
            form = teachForm,
            scope = scope,
            onBack = {
                teachForm.resetDraft()
                place = CraftPlace.Home
            },
            onSelfTest = {
                place = CraftPlace.SelfTest(
                    CraftSelfTestContext.fromDraft(teachForm.draft, spiritName),
                )
            },
            onCreated = { goHomeAndRefresh() },
            modifier = modifier,
        )
        CraftPlace.Redeem -> {
            val redeem = remember(bundle) { bundle.redeem() }
            CraftRedeemScreen(
                model = redeem,
                scope = scope,
                offline = offline,
                onBack = { place = CraftPlace.Home },
                modifier = modifier,
            )
        }
        is CraftPlace.Detail -> {
            val detail = remember(bundle, current.craftId) { bundle.detail(current.craftId) }
            CraftSkillDetailScreen(
                model = detail,
                spiritName = spiritName,
                scope = scope,
                offline = offline,
                onBack = { goHomeAndRefresh() },
                onSelfTest = { context -> place = CraftPlace.SelfTest(context) },
                onDeleted = { goHomeAndRefresh() },
                modifier = modifier,
            )
        }
        is CraftPlace.SelfTest -> {
            val selfTest = remember(bundle, current.context.craftId) {
                bundle.selfTest(current.context.craftId)
            }
            val returnBack: () -> Unit = {
                place = current.context.craftId?.let { CraftPlace.Detail(it) } ?: CraftPlace.Teach
            }
            CraftSelfTestScreen(
                context = current.context,
                model = selfTest,
                scope = scope,
                offline = offline,
                onBack = returnBack,
                onFinish = returnBack,
                onTune = returnBack,
                modifier = modifier,
            )
        }
    }
}
