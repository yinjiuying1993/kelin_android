package com.kelin.app.feature.launch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

/**
 * Mirrors iOS `SpiritEggCard.swift`:
 * 238dp tall rounded card with 76x102dp layered oval egg shell, top highlight, inner colored core glow,
 * and title/subtitle typography.
 */
@Composable
internal fun SpiritEggCard(
    option: EggSelectionOption,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = option.accentColor
    val cardShape = RoundedCornerShape(KelinRadius.standard)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(238.dp)
            .clip(cardShape)
            .background(
                if (isSelected) KelinColor.accentSurface else KelinColor.surfacePrimary.copy(alpha = 0.95f),
            )
            .border(
                width = 1.dp,
                color = if (isSelected) KelinColor.accent else KelinColor.borderSubtle,
                shape = cardShape,
            )
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${option.title}，${option.subtitle}"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier.padding(top = KelinSpacing.standard),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(width = 76.dp, height = 102.dp)) {
                val ovalRect = Rect(Offset.Zero, size)
                val eggPath = Path().apply { addOval(ovalRect) }

                clipPath(eggPath) {
                    // Base shell fill
                    drawOval(
                        color = KelinColor.surfaceSecondary.copy(alpha = if (isSelected) 0.90f else 0.85f),
                        topLeft = Offset.Zero,
                        size = size,
                    )

                    // Vertical sheen + bottom depth gradient
                    drawOval(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.15f),
                                Color.Transparent,
                                KelinColor.backgroundEdge.copy(alpha = 0.85f),
                            ),
                            startY = 0f,
                            endY = size.height,
                        ),
                        topLeft = Offset.Zero,
                        size = size,
                    )

                    // Top-leading specular highlight
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.10f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.22f, size.height * 0.14f),
                            radius = 22.dp.toPx(),
                        ),
                        radius = 22.dp.toPx(),
                        center = Offset(size.width * 0.22f, size.height * 0.14f),
                    )

                    // Bottom outer accent glow
                    val glowCenter = Offset(size.width * 0.5f, size.height * 0.82f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.32f),
                                Color.Transparent,
                            ),
                            center = glowCenter,
                            radius = 28.dp.toPx(),
                        ),
                        radius = 28.dp.toPx(),
                        center = glowCenter,
                    )

                    // Bottom inner accent core ellipse
                    val coreWidth = 14.dp.toPx()
                    val coreHeight = 20.dp.toPx()
                    drawOval(
                        color = accent.copy(alpha = if (option == EggSelectionOption.VARIABLE) 0.90f else 0.80f),
                        topLeft = Offset(
                            x = (size.width - coreWidth) / 2f,
                            y = size.height - coreHeight - 2.dp.toPx(),
                        ),
                        size = Size(coreWidth, coreHeight),
                    )
                }

                // Shell outer stroke
                drawOval(
                    color = Color.White.copy(alpha = if (isSelected) 0.12f else 0.06f),
                    topLeft = Offset.Zero,
                    size = size,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        Column(
            modifier = Modifier.padding(
                top = KelinSpacing.compact,
                bottom = KelinSpacing.compact,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
        ) {
            Text(
                text = option.title,
                color = if (isSelected) accent else KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
                lineHeight = KelinTypography.cardTitle.lineHeight,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = option.subtitle,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                lineHeight = KelinTypography.label.lineHeight,
            )
        }
    }
}
