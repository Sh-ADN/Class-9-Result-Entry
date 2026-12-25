package com.abutorab.resultentry.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.resultentry.R
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.SummaryStudent


internal data class CategoryColors(
    val container: Color,
    val content: Color
)

@Composable
internal fun categoryColors(category: String): CategoryColors {
    val isDark = isSystemInDarkTheme()
    return when (canonicalCategory(category)) {
        CATEGORY_MERIT -> if (isDark) {
            CategoryColors(Color(0xFF163622), Color(0xFF81C784))
        } else {
            CategoryColors(Color(0xFFE8F5E9), Color(0xFF1B5E20))
        }

        CATEGORY_SPECIAL_CONSIDERATION -> if (isDark) {
            CategoryColors(Color(0xFF2E163B), Color(0xFFCE93D8))
        } else {
            CategoryColors(Color(0xFFF3E5F5), Color(0xFF6A1B9A))
        }

        CATEGORY_NOT_PASSED -> if (isDark) {
            CategoryColors(Color(0xFF3B181A), Color(0xFFEF9A9A))
        } else {
            CategoryColors(Color(0xFFFFEBEE), Color(0xFFB71C1C))
        }

        else -> CategoryColors(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun groupAccentColor(group: String): Color {
    val isDark = isSystemInDarkTheme()
    return when (canonicalGroup(group)) {
        GROUP_SCIENCE -> MaterialTheme.colorScheme.primary
        GROUP_BUSINESS -> MaterialTheme.colorScheme.secondary
        GROUP_HUMANITIES -> if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
        GROUP_UNASSIGNED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }
}

@Composable
internal fun groupRollTagColors(group: String): CategoryColors {
    val isDark = isSystemInDarkTheme()
    return when (canonicalGroup(group)) {
        GROUP_SCIENCE -> CategoryColors(
            container = MaterialTheme.colorScheme.primary,
            content = MaterialTheme.colorScheme.onPrimary
        )

        GROUP_BUSINESS -> CategoryColors(
            container = MaterialTheme.colorScheme.secondary,
            content = MaterialTheme.colorScheme.onSecondary
        )

        GROUP_HUMANITIES -> if (isDark) {
            CategoryColors(Color(0xFFFBBF24), Color(0xFF1F1600))
        } else {
            CategoryColors(Color(0xFFB45309), Color.White)
        }

        else -> CategoryColors(
            container = groupAccentColor(group),
            content = MaterialTheme.colorScheme.onPrimary
        )
    }
}

