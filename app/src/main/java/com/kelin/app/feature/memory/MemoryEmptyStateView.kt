package com.kelin.app.feature.memory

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinIconSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object MemoryEmptyTags {
    const val ROOT = "memory_empty_state"
    const val TITLE = "memory_empty_title"
    const val MESSAGE = "memory_empty_message"
    const val ACTION = "memory_empty_action"
    const val FILTER_EMPTY = "memory_filter_empty"
    const val OFFLINE_BANNER = "memory_offline_banner"
    const val ERROR_BANNER = "memory_error_banner"
}

@Composable
fun MemoryEmptyStateView(
    copy: ErrorCopy,
    onTalk: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .testTag(MemoryEmptyTags.ROOT),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "◇",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.largeTitle.size,
            modifier = Modifier.height(KelinIconSize.emptyState),
        )
        Spacer(modifier = Modifier.height(KelinSpacing.standard))
        Text(
            text = copy.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(MemoryEmptyTags.TITLE),
        )
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = copy.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(MemoryEmptyTags.MESSAGE),
        )
        val action = copy.recoveryActionTitle
        if (action != null && onTalk != null) {
            Spacer(modifier = Modifier.height(KelinSpacing.section))
            Box(
                modifier = Modifier
                    .widthIn(max = 180.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(KelinColor.accent)
                    .clickable(onClick = onTalk)
                    .testTag(MemoryEmptyTags.ACTION),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = action,
                    color = KelinColor.onPrimary,
                    fontSize = KelinTypography.body.size,
                )
            }
        }
    }
}

@Composable
fun MemoryFilterEmptyView(
    copy: ErrorCopy,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(KelinSpacing.section)
            .testTag(MemoryEmptyTags.FILTER_EMPTY),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = copy.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun MemoryBanner(
    copy: ErrorCopy,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(KelinColor.surfaceSecondary)
            .padding(
                horizontal = KelinSpacing.pageHorizontal,
                vertical = KelinSpacing.compact,
            )
            .testTag(testTag),
    ) {
        Text(
            text = copy.message,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.secondary.size,
        )
    }
}
