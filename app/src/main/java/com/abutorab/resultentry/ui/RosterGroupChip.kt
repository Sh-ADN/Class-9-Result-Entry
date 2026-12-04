package com.abutorab.resultentry.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun RosterGroupChip(
    studentGroup: String,
    roll: Int,
    modifier: Modifier = Modifier
) {
    val trimmed = studentGroup.trim()
    val isMissing = trimmed.isEmpty()
    val isDark = isSystemInDarkTheme()

    val label = if (isMissing) "গ্রুপ নেই" else canonicalGroup(trimmed)
    val bgColor = if (isMissing) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    } else {
        groupAccentColor(trimmed).copy(alpha = if (isDark) 0.22f else 0.12f)
    }
    val borderColor = if (isMissing) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        groupAccentColor(trimmed).copy(alpha = 0.45f)
    }
    val textColor = if (isMissing) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        groupAccentColor(trimmed)
    }
    val dotColor = if (isMissing) {
        MaterialTheme.colorScheme.outline
    } else {
        groupAccentColor(trimmed)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("student_group_chip_$roll")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isMissing) FontWeight.Medium else FontWeight.Bold
                ),
                color = textColor,
                maxLines = 1
            )
        }
    }
}
