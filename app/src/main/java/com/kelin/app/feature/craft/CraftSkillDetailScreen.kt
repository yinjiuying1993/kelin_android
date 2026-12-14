package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CraftSkillDetailScreen(
    model: CraftSkillDetailModel,
    spiritName: String = "寄灵",
    scope: CoroutineScope,
    offline: Boolean,
    onBack: () -> Unit,
    onSelfTest: (CraftSelfTestContext) -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val updates by model.updates.collectAsState()
    updates

    var title by remember(model) { mutableStateOf("") }
    var keywords by remember(model) { mutableStateOf<List<String>>(emptyList()) }
    var description by remember(model) { mutableStateOf("") }
    var linksText by remember(model) { mutableStateOf("") }
    var savedFlash by remember(model) { mutableStateOf(false) }
    var showsAddKeyword by remember(model) { mutableStateOf(false) }
    var newKeyword by remember(model) { mutableStateOf("") }
    var showsDeleteConfirm by remember(model) { mutableStateOf(false) }

    LaunchedEffect(model) {
        model.isOffline = offline
        model.load()
        model.detail?.let { detail ->
            title = detail.skill.title
            keywords = detail.keywords
            description = detail.description
            linksText = detail.referenceLinks.joinToString("\n")
        }
    }
    LaunchedEffect(offline) { model.isOffline = offline }
    BackHandler(enabled = !model.isMutating) { onBack() }

    if (showsAddKeyword) {
        AlertDialog(
            onDismissRequest = {
                showsAddKeyword = false
                newKeyword = ""
            },
            title = { Text(CraftDetailPresentation.ADD_KEYWORD) },
            text = {
                OutlinedTextField(
                    value = newKeyword,
                    onValueChange = { newKeyword = it },
                    placeholder = { Text(CraftDetailPresentation.ADD_KEYWORD_PLACEHOLDER) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newKeyword.trim()
                        if (trimmed.isNotEmpty() && trimmed !in keywords) {
                            keywords = keywords + trimmed
                        }
                        newKeyword = ""
                        showsAddKeyword = false
                    },
                ) { Text("添加") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        newKeyword = ""
                        showsAddKeyword = false
                    },
                ) { Text(CraftDetailPresentation.CANCEL) }
            },
        )
    }

    if (showsDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showsDeleteConfirm = false },
            title = { Text(CraftDetailPresentation.DELETE_TITLE) },
            text = { Text(CraftDetailPresentation.DELETE_MESSAGE) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showsDeleteConfirm = false
                        scope.launch {
                            if (model.delete { }) {
                                onDeleted()
                            }
                        }
                    },
                ) { Text(CraftDetailPresentation.DELETE, color = KelinColor.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showsDeleteConfirm = false }) {
                    Text(CraftDetailPresentation.CANCEL)
                }
            },
        )
    }

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .imePadding()
            .testTag("craft_detail"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val detail = model.detail
            CraftPageHeader(
                title = CraftDetailPresentation.PAGE_TITLE,
                onBack = onBack,
                backTitle = CraftDetailPresentation.BACK_TITLE,
                backEnabled = !model.isMutating,
                trailing = if (detail != null) {
                    {
                        Text(
                            text = if (detail.skill.isPublic) {
                                CraftDetailPresentation.MAKE_PRIVATE
                            } else {
                                CraftDetailPresentation.MAKE_PUBLIC
                            },
                            color = KelinColor.textSecondary.copy(alpha = if (model.canMutate) 1f else 0.45f),
                            fontSize = KelinTypography.secondary.size,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = model.canMutate, role = Role.Button) {
                                    scope.launch { model.setPublic(!detail.skill.isPublic) }
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("craft_detail_visibility"),
                        )
                        Text(
                            text = CraftDetailPresentation.DELETE,
                            color = KelinColor.danger.copy(alpha = if (model.canMutate) 1f else 0.45f),
                            fontSize = KelinTypography.secondary.size,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = model.canMutate, role = Role.Button) {
                                    showsDeleteConfirm = true
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("craft_detail_delete"),
                        )
                    }
                } else {
                    null
                },
            )

            when {
                detail == null && model.loadError == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(KelinSpacing.section),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
                        Text(
                            text = CraftDetailPresentation.LOADING,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                }
                detail == null -> {
                    val copy = ErrorCopy.app(requireNotNull(model.loadError))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(KelinSpacing.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = copy.title,
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = copy.message,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )
                        TextButton(onClick = { scope.launch { model.load() } }) {
                            Text(CraftHomePresentation.RETRY, color = KelinColor.accent)
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = KelinSpacing.pageHorizontal)
                            .padding(top = KelinSpacing.small, bottom = KelinSpacing.standard),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                    ) {
                        if (offline) {
                            Text(
                                text = CraftDetailPresentation.OFFLINE_BLOCK,
                                color = KelinColor.accentWarm,
                                fontSize = KelinTypography.secondary.size,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(KelinRadius.small))
                                    .background(KelinColor.surfaceSecondary)
                                    .padding(KelinSpacing.compact),
                            )
                        }
                        model.mutationError?.let { error ->
                            Text(
                                text = ErrorCopy.app(error).message,
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.secondary.size,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(KelinRadius.small))
                                    .background(KelinColor.surfaceSecondary)
                                    .padding(KelinSpacing.compact),
                            )
                        }

                        // Identity card
                        val titleInvalid = model.highlightedField == CraftWriteInvalidField.TITLE
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary)
                                .then(
                                    if (titleInvalid) {
                                        Modifier.border(
                                            1.5.dp,
                                            KelinColor.accentWarm.copy(alpha = 0.85f),
                                            RoundedCornerShape(KelinRadius.standard),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(KelinSpacing.standard),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusChip(
                                        title = CraftHomePresentation.visibilityLabel(detail.skill.isPublic),
                                        dotColor = if (detail.skill.isPublic) KelinColor.accentWarm else KelinColor.textSecondary,
                                        foreground = if (detail.skill.isPublic) KelinColor.accent else KelinColor.textSecondary,
                                        background = if (detail.skill.isPublic) KelinColor.accentSurface else KelinColor.surfaceSecondary,
                                    )
                                    Text(
                                        text = CraftHomePresentation.rankOrFallback(detail.skill.rankName),
                                        color = KelinColor.accentWarm,
                                        fontSize = KelinTypography.label.size,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF292500))
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "编号 · ${CraftDetailPresentation.skillCode(detail.skill.id)}",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }

                            BasicTextField(
                                value = title,
                                onValueChange = { title = TeachSkillPresentation.clampTitle(it) },
                                enabled = model.canMutate,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.largeTitle.size,
                                    lineHeight = KelinTypography.largeTitle.lineHeight,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                cursorBrush = SolidColor(KelinColor.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("craft_detail_title"),
                            )

                            Text(
                                text = "「${CraftDetailPresentation.RESONANCE_QUOTE}」",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.body.size,
                                lineHeight = KelinTypography.body.lineHeight,
                                fontStyle = FontStyle.Italic,
                            )
                        }

                        // Points card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary)
                                .padding(KelinSpacing.standard),
                            verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${detail.skill.points}",
                                        color = KelinColor.textPrimary,
                                        fontSize = KelinTypography.largeTitle.size,
                                        lineHeight = KelinTypography.largeTitle.lineHeight,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "艺力积分",
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.secondary.size,
                                        modifier = Modifier.padding(bottom = 3.dp),
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = CraftDetailPresentation.nextRankBadge(detail.skill),
                                    color = KelinColor.accentWarm,
                                    fontSize = KelinTypography.label.size,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(KelinColor.accentSurface)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }

                            CraftCapsuleProgressBar(
                                progress = CraftDetailPresentation.rankProgress(detail.skill),
                                height = 8.dp,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${CraftHomePresentation.rankOrFallback(detail.skill.rankName)} (0)",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.label.size,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = CraftDetailPresentation.recentTaughtLine(detail.skill.updatedAt),
                                    color = KelinColor.accentCold.copy(alpha = 0.9f),
                                    fontSize = KelinTypography.label.size,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "${CraftDetailPresentation.nextRankTitle(detail.skill)} (${CraftDetailPresentation.nextRankPoints(detail.skill)})",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.label.size,
                                )
                            }
                        }

                        // Owner scope bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = CraftDetailPresentation.OWNER_SCOPE_TITLE,
                                color = KelinColor.accent,
                                fontSize = KelinTypography.label.size,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = CraftDetailPresentation.OWNER_SCOPE_TRAILING,
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                            )
                        }

                        // Keywords section
                        val keywordsInvalid = model.highlightedField == CraftWriteInvalidField.KEYWORDS
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary)
                                .then(
                                    if (keywordsInvalid) {
                                        Modifier.border(
                                            1.5.dp,
                                            KelinColor.accentWarm.copy(alpha = 0.85f),
                                            RoundedCornerShape(KelinRadius.standard),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(KelinSpacing.standard)
                                .testTag("craft_detail_keywords"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = TeachSkillPresentation.KEYWORDS_LABEL,
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.cardTitle.size,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "${keywords.size} 个已挂载",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }
                            Text(
                                text = CraftDetailPresentation.KEYWORDS_HINT,
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.secondary.size,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                keywords.forEach { keyword ->
                                    Row(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .clip(CircleShape)
                                            .background(KelinColor.accentSurface)
                                            .padding(start = 12.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "# $keyword",
                                            color = KelinColor.textPrimary,
                                            fontSize = KelinTypography.secondary.size,
                                        )
                                        Text(
                                            text = "×",
                                            color = KelinColor.textSecondary,
                                            fontSize = KelinTypography.body.size,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable(enabled = model.canMutate, role = Role.Button) {
                                                    keywords = keywords.filterNot { it == keyword }
                                                }
                                                .padding(horizontal = 4.dp),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(CircleShape)
                                        .background(KelinColor.surfaceSecondary)
                                        .clickable(enabled = model.canMutate, role = Role.Button) {
                                            showsAddKeyword = true
                                        }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "+ ${CraftDetailPresentation.ADD_KEYWORD}",
                                        color = KelinColor.accent,
                                        fontSize = KelinTypography.secondary.size,
                                    )
                                }
                            }
                        }

                        // Teaching notes section
                        val detailInvalid = model.highlightedField == CraftWriteInvalidField.DETAIL
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary)
                                .then(
                                    if (detailInvalid) {
                                        Modifier.border(
                                            1.5.dp,
                                            KelinColor.accentWarm.copy(alpha = 0.85f),
                                            RoundedCornerShape(KelinRadius.standard),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(KelinSpacing.standard),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = CraftDetailPresentation.TEACHING_TITLE,
                                        color = KelinColor.textPrimary,
                                        fontSize = KelinTypography.cardTitle.size,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = CraftDetailPresentation.TEACHING_SUBTITLE,
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.label.size,
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "${description.trim().length} 字",
                                    color = KelinColor.accent,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }
                            BasicTextField(
                                value = description,
                                onValueChange = { description = it },
                                enabled = model.canMutate,
                                textStyle = TextStyle(
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.body.size,
                                    lineHeight = KelinTypography.body.lineHeight,
                                ),
                                cursorBrush = SolidColor(KelinColor.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp)
                                    .clip(RoundedCornerShape(KelinRadius.small))
                                    .background(KelinColor.backgroundBase)
                                    .padding(12.dp)
                                    .testTag("craft_detail_detail"),
                                decorationBox = { inner ->
                                    Box {
                                        if (description.isEmpty()) {
                                            Text(
                                                text = CraftDetailPresentation.TEACHING_PLACEHOLDER,
                                                color = KelinColor.textSecondary.copy(alpha = 0.65f),
                                                fontSize = KelinTypography.body.size,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }

                        // Reference links section
                        val primaryHost = CraftDetailPresentation.referenceHost(
                            linksText.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() },
                        )
                        val linksInvalid = model.highlightedField == CraftWriteInvalidField.REFERENCE_LINKS
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary)
                                .then(
                                    if (linksInvalid) {
                                        Modifier.border(
                                            1.5.dp,
                                            KelinColor.accentWarm.copy(alpha = 0.85f),
                                            RoundedCornerShape(KelinRadius.standard),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(KelinSpacing.standard),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = CraftDetailPresentation.REFERENCE_TITLE,
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.cardTitle.size,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = CraftDetailPresentation.REFERENCE_SUBTITLE,
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.label.size,
                                )
                            }
                            if (primaryHost != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(KelinRadius.small))
                                        .background(KelinColor.surfaceSecondary)
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(KelinColor.accentSurface),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "文",
                                            color = KelinColor.accent,
                                            fontSize = KelinTypography.secondary.size,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = primaryHost,
                                            color = KelinColor.textPrimary,
                                            fontSize = KelinTypography.body.size,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = CraftDetailPresentation.REFERENCE_LINK_LABEL,
                                            color = KelinColor.textSecondary,
                                            fontSize = KelinTypography.label.size,
                                        )
                                    }
                                    Text(
                                        text = "↗",
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.body.size,
                                    )
                                }
                            }
                            BasicTextField(
                                value = linksText,
                                onValueChange = { linksText = it },
                                enabled = model.canMutate,
                                textStyle = TextStyle(
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.secondary.size,
                                    lineHeight = KelinTypography.secondary.lineHeight,
                                ),
                                cursorBrush = SolidColor(KelinColor.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(KelinRadius.small))
                                    .background(KelinColor.backgroundBase)
                                    .padding(10.dp)
                                    .testTag("craft_detail_links"),
                                decorationBox = { inner ->
                                    Box {
                                        if (linksText.isEmpty()) {
                                            Text(
                                                text = TeachSkillPresentation.LINKS_HINT,
                                                color = KelinColor.textSecondary.copy(alpha = 0.65f),
                                                fontSize = KelinTypography.secondary.size,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                    }

                    // Bottom action bar (7:5 ratio matching iOS)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(KelinColor.backgroundBase),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.06f)),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KelinSpacing.pageHorizontal)
                                .padding(top = 8.dp, bottom = KelinSpacing.standard),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(7f)
                                    .height(KelinSize.primaryButtonHeight)
                                    .clip(RoundedCornerShape(KelinRadius.small))
                                    .background(KelinColor.surfaceSecondary)
                                    .clickable(enabled = !model.isMutating, role = Role.Button) {
                                        onSelfTest(
                                            CraftSelfTestContext(
                                                craftId = detail.skill.id,
                                                skillTitle = title.ifBlank { detail.skill.title },
                                                keywords = keywords,
                                                teachingNotes = description,
                                                isPublic = detail.skill.isPublic,
                                                spiritName = spiritName,
                                            ),
                                        )
                                    }
                                    .testTag("craft_detail_self_test"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = CraftDetailPresentation.SELF_TEST,
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.body.size,
                                    fontWeight = FontWeight.Medium,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(5f)
                                    .height(KelinSize.primaryButtonHeight)
                                    .clip(RoundedCornerShape(KelinRadius.small))
                                    .background(if (savedFlash) KelinColor.accentSurface else KelinColor.accent)
                                    .clickable(enabled = model.canMutate, role = Role.Button) {
                                        scope.launch {
                                            val saved = model.save(
                                                CraftCreateDraft(
                                                    title = title,
                                                    keywords = keywords.joinToString("\n"),
                                                    description = description,
                                                    referenceLinks = linksText,
                                                ),
                                            )
                                            if (saved != null) {
                                                title = saved.skill.title
                                                keywords = saved.keywords
                                                description = saved.description
                                                linksText = saved.referenceLinks.joinToString("\n")
                                                savedFlash = true
                                                delay(900)
                                                savedFlash = false
                                            }
                                        }
                                    }
                                    .testTag("craft_detail_save"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (savedFlash) {
                                        CraftDetailPresentation.SAVED
                                    } else {
                                        CraftDetailPresentation.SAVE
                                    },
                                    color = KelinColor.textPrimary.copy(alpha = if (model.canMutate || savedFlash) 1f else 0.5f),
                                    fontSize = KelinTypography.body.size,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    title: String,
    dotColor: Color,
    foreground: Color,
    background: Color,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dotColor, CircleShape),
        )
        Text(
            text = title,
            color = foreground,
            fontSize = KelinTypography.label.size,
        )
    }
}
