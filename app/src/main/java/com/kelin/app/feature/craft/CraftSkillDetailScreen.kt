package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinSpacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CraftSkillDetailScreen(
    model: CraftSkillDetailModel,
    scope: CoroutineScope,
    offline: Boolean,
    onBack: () -> Unit,
    onSelfTest: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tick by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var links by remember { mutableStateOf("") }
    var savedFlash by remember { mutableStateOf(false) }

    LaunchedEffect(model) {
        model.isOffline = offline
        model.load()
        model.detail?.let { detail ->
            title = detail.skill.title
            keywords = detail.keywords.joinToString("\n")
            description = detail.description
            links = detail.referenceLinks.joinToString("\n")
        }
        tick++
    }
    LaunchedEffect(offline) { model.isOffline = offline }
    BackHandler(enabled = !model.isMutating) { onBack() }
    tick

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .imePadding()
            .testTag("craft_detail"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onBack, enabled = !model.isMutating) {
                Text(CraftDetailPresentation.BACK)
            }
            Text(
                CraftDetailPresentation.PAGE_TITLE,
                style = MaterialTheme.typography.titleLarge,
                color = KelinColor.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        when {
            model.detail == null && model.loadError == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(KelinSpacing.section),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator()
                    Text(CraftDetailPresentation.LOADING, color = KelinColor.textSecondary)
                }
            }
            model.detail == null -> {
                val copy = ErrorCopy.app(requireNotNull(model.loadError))
                Column(
                    modifier = Modifier.padding(KelinSpacing.pageHorizontal),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(copy.title, color = KelinColor.textPrimary)
                    Text(copy.message, color = KelinColor.textSecondary)
                    TextButton(onClick = { scope.launch { model.load(); tick++ } }) {
                        Text(CraftHomePresentation.RETRY)
                    }
                }
            }
            else -> {
                val detail = requireNotNull(model.detail)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = KelinSpacing.pageHorizontal),
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                ) {
                    if (offline) {
                        Text(CraftDetailPresentation.OFFLINE_BLOCK, color = KelinColor.accentWarm)
                    }
                    model.mutationError?.let {
                        Text(ErrorCopy.app(it).message, color = KelinColor.textPrimary)
                    }
                    if (savedFlash) {
                        Text(CraftDetailPresentation.SAVED, color = KelinColor.success)
                    }
                    Text(
                        "${CraftHomePresentation.visibilityLabel(detail.skill.isPublic)} · ${CraftHomePresentation.rankOrFallback(detail.skill.rankName)} · ${CraftHomePresentation.pointsLine(detail.skill.points)}",
                        color = KelinColor.textSecondary,
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = TeachSkillPresentation.clampTitle(it); tick++ },
                        label = { Text(TeachSkillPresentation.TITLE_LABEL) },
                        enabled = !model.isMutating && !offline,
                        modifier = Modifier.fillMaxWidth().testTag("craft_detail_title"),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = keywords,
                        onValueChange = { keywords = it; tick++ },
                        label = { Text(TeachSkillPresentation.KEYWORDS_LABEL) },
                        enabled = !model.isMutating && !offline,
                        modifier = Modifier.fillMaxWidth().height(96.dp).testTag("craft_detail_keywords"),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it; tick++ },
                        label = { Text(TeachSkillPresentation.DETAIL_LABEL) },
                        enabled = !model.isMutating && !offline,
                        modifier = Modifier.fillMaxWidth().height(120.dp).testTag("craft_detail_detail"),
                    )
                    OutlinedTextField(
                        value = links,
                        onValueChange = { links = it; tick++ },
                        label = { Text(TeachSkillPresentation.LINKS_LABEL) },
                        enabled = !model.isMutating && !offline,
                        modifier = Modifier.fillMaxWidth().height(72.dp).testTag("craft_detail_links"),
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val saved = model.save(
                                    CraftCreateDraft(title, keywords, description, links),
                                )
                                tick++
                                if (saved != null) {
                                    savedFlash = true
                                    delay(900)
                                    savedFlash = false
                                    tick++
                                }
                            }
                        },
                        enabled = !model.isMutating && !offline,
                        modifier = Modifier.fillMaxWidth().testTag("craft_detail_save"),
                    ) { Text(CraftDetailPresentation.SAVE) }
                    TextButton(
                        onClick = {
                            scope.launch {
                                model.setPublic(!detail.skill.isPublic)
                                tick++
                            }
                        },
                        enabled = !model.isMutating && !offline,
                        modifier = Modifier.testTag("craft_detail_visibility"),
                    ) {
                        Text(
                            if (detail.skill.isPublic) {
                                CraftDetailPresentation.MAKE_PRIVATE
                            } else {
                                CraftDetailPresentation.MAKE_PUBLIC
                            },
                        )
                    }
                    TextButton(
                        onClick = onSelfTest,
                        enabled = !model.isMutating,
                        modifier = Modifier.testTag("craft_detail_self_test"),
                    ) { Text(CraftDetailPresentation.SELF_TEST) }
                    TextButton(
                        onClick = {
                            scope.launch {
                                if (model.delete { }) {
                                    onDeleted()
                                }
                                tick++
                            }
                        },
                        enabled = !model.isMutating && !offline,
                        modifier = Modifier.testTag("craft_detail_delete"),
                    ) { Text(CraftDetailPresentation.DELETE) }
                }
            }
        }
    }
}
