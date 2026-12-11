package com.kelin.app.feature.growth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.GrowthTraitsModel
import com.kelin.app.domain.model.TraitDisplayRow
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object GrowthTraitsTags {
    const val PANEL = "growth_traits_panel"
    const val COGNITION = "growth_traits_cognition"
    fun row(dimension: String): String = "growth_trait_row_$dimension"
}

/**
 * Read-only trait / cognition surface (A6-T02).
 * No sliders — scores are display text only.
 */
@Composable
fun GrowthTraitsPanel(
    model: GrowthTraitsModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(GrowthTraitsTags.PANEL),
    ) {
        Text(
            text = "性格",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.compact))
        for (row in model.rows) {
            TraitRow(row = row)
            Spacer(modifier = Modifier.height(KelinSpacing.small))
        }
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = "认知 · ${model.cognitionTitle}",
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            modifier = Modifier.testTag(GrowthTraitsTags.COGNITION),
        )
    }
}

@Composable
private fun TraitRow(row: TraitDisplayRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(GrowthTraitsTags.row(row.dimension.name.lowercase())),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = row.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
        )
        Text(
            text = "${row.bandTitle} · ${row.score}",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
        )
    }
}
