package com.kelin.app.feature.craft

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
internal fun CraftHomeScreen(
    model: CraftFeatureModel,
    scope: CoroutineScope,
    onRedeem: () -> Unit,
    onTeach: () -> Unit,
    onSkill: (CraftSkillSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(model, listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 2 && info.totalItemsCount > 0
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) model.loadMore()
        }
    }

    val treasury = model.treasury
    val empty = CraftHomePresentation.showEmptyTeach(model.listState, model.isLoading, model.loadError)
    val listed = CraftHomePresentation.showSkillList(model.listState, model.skills.size)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .testTag("craft_home"),
    ) {
        Text(
            CraftHomePresentation.PAGE_TITLE,
            style = MaterialTheme.typography.titleLarge,
            color = KelinColor.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = KelinSpacing.compact)
                .padding(horizontal = KelinSpacing.pageHorizontal),
        )
        model.loadError?.let { error ->
            val copy = ErrorCopy.app(error)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.surfacePrimary)
                    .padding(KelinSpacing.compact)
                    .testTag("craft_home_error"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier = Modifier.weight(1f)) {
                    Text(copy.title, color = KelinColor.textPrimary)
                    Text(copy.message, color = KelinColor.textSecondary)
                }
                TextButton(onClick = { scope.launch { model.refresh() } }) {
                    Text(CraftHomePresentation.RETRY)
                }
            }
        }
        Box(Modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = KelinSpacing.pageHorizontal,
                    vertical = KelinSpacing.small,
                ),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
            ) {
                item {
                    TreasuryCard(treasury = treasury, onClick = onRedeem)
                }
                if (empty) {
                    item {
                        SkillsHeader(
                            count = 0,
                            trailing = CraftHomePresentation.EMPTY_BADGE,
                        )
                    }
                    item {
                        EmptyTeachSection(onTeach = onTeach)
                    }
                } else if (listed) {
                    item {
                        SkillsHeader(
                            count = model.skills.size,
                            trailing = CraftHomePresentation.LIST_SORT_HINT,
                        )
                    }
                    items(model.skills, key = { it.id }) { skill ->
                        SkillCard(skill = skill, onClick = { onSkill(skill) })
                    }
                    item {
                        Text(
                            CraftHomePresentation.FOOTER_HINT,
                            color = KelinColor.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = KelinSpacing.compact),
                        )
                    }
                }
            }
            if (CraftHomePresentation.showLoadingOverlay(model.isLoading, model.skills.size)) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag("craft_home_loading"),
                )
            }
        }
        if (listed) {
            Button(
                onClick = onTeach,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.standard)
                    .testTag("craft_home_teach"),
            ) {
                Text(CraftHomePresentation.TEACH_ACTION)
            }
        }
    }
}

@Composable
private fun TreasuryCard(
    treasury: com.kelin.app.domain.model.CraftTreasury,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .clickable(onClick = onClick)
            .padding(KelinSpacing.standard)
            .testTag("craft_treasury_card")
            .semantics {
                contentDescription =
                    "${CraftHomePresentation.TREASURY_TITLE} ${treasury.points} ${CraftHomePresentation.POINTS_UNIT}，${CraftHomePresentation.redeemGapLine(treasury.redeemGap)}"
            },
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(CraftHomePresentation.TREASURY_TITLE, color = KelinColor.textSecondary)
            Spacer(Modifier.weight(1f))
            Text(CraftHomePresentation.TREASURY_ACTION, color = KelinColor.textSecondary)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${treasury.points}",
                style = MaterialTheme.typography.headlineMedium,
                color = KelinColor.textPrimary,
            )
            Spacer(Modifier.width(6.dp))
            Text(CraftHomePresentation.POINTS_UNIT, color = KelinColor.textSecondary)
            Spacer(Modifier.weight(1f))
            Text(
                CraftHomePresentation.redeemGapLine(treasury.redeemGap),
                color = KelinColor.accentCold,
            )
        }
        LinearProgressIndicator(
            progress = { CraftHomePresentation.treasuryProgress(treasury) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = KelinColor.accent,
            trackColor = KelinColor.surfaceSecondary,
        )
    }
}

@Composable
private fun SkillsHeader(count: Int, trailing: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(CraftHomePresentation.SKILLS_HEADER, color = KelinColor.textPrimary)
        Spacer(Modifier.width(8.dp))
        Text(
            CraftHomePresentation.itemsLabel(count),
            color = KelinColor.textSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(KelinColor.surfaceSecondary)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Spacer(Modifier.weight(1f))
        Text(trailing, color = KelinColor.textSecondary.copy(alpha = 0.85f))
    }
}

@Composable
private fun EmptyTeachSection(onTeach: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .padding(KelinSpacing.section)
            .testTag("craft_empty_teach"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
    ) {
        Text(CraftHomePresentation.EMPTY_BODY, color = KelinColor.textSecondary)
        Button(onClick = onTeach, modifier = Modifier.testTag("craft_empty_teach_button")) {
            Text(CraftHomePresentation.TEACH_ACTION)
        }
    }
}

@Composable
private fun SkillCard(skill: CraftSkillSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .clickable(onClick = onClick)
            .padding(KelinSpacing.standard)
            .testTag("craft_skill_${skill.id}")
            .semantics { contentDescription = CraftHomePresentation.skillAccessibility(skill) },
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(skill.title, color = KelinColor.textPrimary, modifier = Modifier.weight(1f))
            Text(
                CraftHomePresentation.visibilityLabel(skill.isPublic),
                color = if (skill.isPublic) KelinColor.accent else KelinColor.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (skill.isPublic) KelinColor.accentSurface else KelinColor.surfaceSecondary,
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                CraftHomePresentation.rankOrFallback(skill.rankName),
                color = if (skill.isPublic) KelinColor.accentWarm else KelinColor.textSecondary,
            )
            Text(CraftHomePresentation.pointsLine(skill.points), color = KelinColor.textSecondary)
        }
        Row {
            Text(
                CraftHomePresentation.lastTaughtLine(skill.updatedAt),
                color = KelinColor.textSecondary,
                modifier = Modifier.weight(1f),
            )
            CraftHomePresentation.nextRankGapLine(skill.pointsToNext)?.let {
                Text(it, color = KelinColor.accentCold)
            }
        }
    }
}

@Composable
internal fun CraftSpiritRequiredScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .padding(KelinSpacing.section)
            .testTag("craft_spirit_required"),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            CraftHomePresentation.SPIRIT_GATE_TITLE,
            style = MaterialTheme.typography.titleLarge,
            color = KelinColor.textPrimary,
        )
        Text(
            com.kelin.app.domain.rules.V3SpiritGateCopy.craftBlocked.message,
            color = KelinColor.textSecondary,
        )
    }
}
