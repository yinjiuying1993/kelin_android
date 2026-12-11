package com.kelin.app.feature.growth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.GrowthStageModel
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object GrowthStageTags {
    const val PANEL = "growth_stage_panel"
    const val TITLE = "growth_stage_title"
    const val IMAGE = "growth_stage_image"
    const val NAME = "growth_stage_name"
}

@Composable
fun GrowthStagePanel(
    model: GrowthStageModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(GrowthStageTags.PANEL),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = model.spiritName,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
            modifier = Modifier.testTag(GrowthStageTags.NAME),
        )
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = model.stageTitle,
            color = KelinColor.accent,
            fontSize = KelinTypography.label.size,
            modifier = Modifier.testTag(GrowthStageTags.TITLE),
        )
        Spacer(modifier = Modifier.height(KelinSpacing.compact))
        Text(
            text = model.stageImageName,
            color = if (model.stageImageIsPlaceholder) {
                KelinColor.textSecondary
            } else {
                KelinColor.primaryTint
            },
            fontSize = KelinTypography.pageTitle.size,
            modifier = Modifier
                .height(72.dp)
                .testTag(GrowthStageTags.IMAGE)
                .semantics {
                    contentDescription = if (model.stageImageIsPlaceholder) {
                        "stage_image_placeholder=${model.stageImageName}"
                    } else {
                        "stage_image=${model.stageImageName}"
                    }
                },
        )
    }
}
