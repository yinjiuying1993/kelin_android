package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
    data class SelfTest(val craftId: UUID?) : CraftPlace
}

/**
 * Craft tab host (A15-T02).
 * Spirit gate clears the stack. Server scores / visibility stay authoritative.
 */
@Composable
internal fun CraftHostScreen(
    bundle: CraftBundle,
    roomState: RoomHostUiState,
    modifier: Modifier = Modifier,
) {
    if (!bundle.hasSpirit()) {
        CraftSpiritRequiredScreen(modifier = modifier)
        return
    }

    val scope = rememberCoroutineScope()
    var place by remember(bundle) { mutableStateOf<CraftPlace>(CraftPlace.Home) }
    var revision by remember(bundle) { mutableIntStateOf(0) }
    val offline = roomState !is RoomHostUiState.Ready || roomState.isRefreshing
    LaunchedEffect(bundle, offline) {
        bundle.feature.isOffline = offline
        bundle.feature.refresh()
        revision++
    }
    revision

    fun goHomeAndRefresh() {
        place = CraftPlace.Home
        scope.launch { bundle.feature.refresh() }
        revision++
    }

    BackHandler(enabled = place !is CraftPlace.Home) {
        place = CraftPlace.Home
        revision++
    }

    when (val current = place) {
        CraftPlace.Home -> CraftHomeScreen(
            model = bundle.feature,
            scope = scope,
            onRedeem = {
                place = CraftPlace.Redeem
                revision++
            },
            onTeach = {
                place = CraftPlace.Teach
                revision++
            },
            onSkill = { skill ->
                place = CraftPlace.Detail(skill.id)
                revision++
            },
            modifier = modifier,
        )
        CraftPlace.Teach -> {
            val form = remember(bundle) { bundle.teachForm() }
            TeachSkillScreen(
                form = form,
                scope = scope,
                onBack = {
                    form.resetDraft()
                    place = CraftPlace.Home
                    revision++
                },
                onSelfTest = {
                    place = CraftPlace.SelfTest(craftId = null)
                    revision++
                },
                onCreated = { goHomeAndRefresh() },
                modifier = modifier,
            )
        }
        CraftPlace.Redeem -> {
            val redeem = remember(bundle) { bundle.redeem() }
            CraftRedeemScreen(
                model = redeem,
                scope = scope,
                offline = offline,
                onBack = {
                    place = CraftPlace.Home
                    revision++
                },
                modifier = modifier,
            )
        }
        is CraftPlace.Detail -> {
            val detail = remember(bundle, current.craftId) { bundle.detail(current.craftId) }
            CraftSkillDetailScreen(
                model = detail,
                scope = scope,
                offline = offline,
                onBack = {
                    place = CraftPlace.Home
                    revision++
                },
                onSelfTest = {
                    place = CraftPlace.SelfTest(current.craftId)
                    revision++
                },
                onDeleted = { goHomeAndRefresh() },
                modifier = modifier,
            )
        }
        is CraftPlace.SelfTest -> {
            val selfTest = remember(bundle, current.craftId) { bundle.selfTest(current.craftId) }
            CraftSelfTestScreen(
                model = selfTest,
                scope = scope,
                offline = offline,
                onBack = {
                    place = current.craftId?.let { CraftPlace.Detail(it) } ?: CraftPlace.Teach
                    revision++
                },
                onFinish = {
                    place = current.craftId?.let { CraftPlace.Detail(it) } ?: CraftPlace.Teach
                    revision++
                },
                onTune = {
                    place = current.craftId?.let { CraftPlace.Detail(it) } ?: CraftPlace.Teach
                    revision++
                },
                modifier = modifier,
            )
        }
    }
}
