package com.abutorab.resultentry

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import com.abutorab.resultentry.data.SyncState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import com.abutorab.resultentry.data.StudentResult
import com.abutorab.resultentry.ui.EntrySafetyThresholds
import com.abutorab.resultentry.ui.MainViewModel
import com.abutorab.resultentry.ui.MainViewModelFactory
import com.abutorab.resultentry.ui.PendingRowDraft
import com.abutorab.resultentry.ui.RosterGroupChip
import com.abutorab.resultentry.ui.RowSaveDecision
import com.abutorab.resultentry.ui.RowSaveInvalidReason
import com.abutorab.resultentry.ui.decideRowSave
import com.abutorab.resultentry.ui.draftKey
import com.abutorab.resultentry.ui.evaluateEntrySaveRisk
import com.abutorab.resultentry.ui.isMarksInputInvalid
import com.abutorab.resultentry.ui.isRowDraftIncomplete
import com.abutorab.resultentry.ui.theme.MyApplicationTheme
import com.abutorab.resultentry.ui.toAsciiDigits
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


private data class PendingRiskSave(
    val totalMarks: Int,
    val failedCount: Int,
    val gpa: Double?,
    val reasons: List<String>,
    val advanceAfter: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun QuickEditStudentRow(
    result: StudentResult,
    savedDraft: PendingRowDraft? = null,
    serialRank: Int? = null,
    isTargetFocus: Boolean = false,
    onFocusConsumed: () -> Unit = {},
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    onNavigatePrev: () -> Unit = {},
    onAutoAdvance: () -> Unit = {},
    onDraftChange: (PendingRowDraft) -> Unit = {},
    onClearDraft: () -> Unit = {},
    onSave: (Int, Int, Int, Double?) -> Unit,
    showSnackbar: (String) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    var isEdited by remember(result.roster.section, result.roster.roll) {
        mutableStateOf(savedDraft != null)
    }
    var saveStatus by remember(result.roster.section, result.roster.roll) { mutableStateOf("idle") } // "idle", "saving", "saved"
    var pendingRiskSave by remember(result.roster.section, result.roster.roll) { mutableStateOf<PendingRiskSave?>(null) }

    var totalMarks by remember(result.roster.section, result.roster.roll) {
        mutableStateOf(savedDraft?.totalMarks ?: result.entry?.totalMarks?.toString() ?: "")
    }
    var failedCount by remember(result.roster.section, result.roster.roll) {
        mutableStateOf(if (savedDraft != null) savedDraft.failedCount else result.entry?.failedCount)
    }
    var gpaDigits by remember(result.roster.section, result.roster.roll) {
        mutableStateOf(savedDraft?.gpaDigits ?: formatGpaDigits(result.entry?.gpa))
    }

    val marksFocusRequester = remember(result.roster.section, result.roster.roll) { FocusRequester() }
    val gpaFocusRequester = remember(result.roster.section, result.roster.roll) { FocusRequester() }
    var pendingGpaFocus by remember(result.roster.section, result.roster.roll) { mutableStateOf(false) }

    // Keep latest edit values synchronously updated for auto-complete, Done, Save & Next, and onDispose
    val latestValues = remember(result.roster.section, result.roster.roll) {
        object {
            var onSaveFn = onSave
            var onClearDraftFn = onClearDraft
            var existingEntry = result.entry
            var edited = savedDraft != null
            var tmStr = savedDraft?.totalMarks ?: result.entry?.totalMarks?.toString() ?: ""
            var fc: Int? = if (savedDraft != null) savedDraft.failedCount else result.entry?.failedCount
            var gpaDigits = savedDraft?.gpaDigits ?: formatGpaDigits(result.entry?.gpa)
        }
    }
    latestValues.onSaveFn = onSave
    latestValues.onClearDraftFn = onClearDraft
    latestValues.existingEntry = result.entry
    latestValues.edited = isEdited
    latestValues.tmStr = totalMarks
    latestValues.fc = failedCount
    latestValues.gpaDigits = gpaDigits

    fun syncDraftNow() {
        onDraftChange(
            PendingRowDraft(
                totalMarks = latestValues.tmStr,
                failedCount = latestValues.fc,
                gpaDigits = latestValues.gpaDigits
            )
        )
    }

    fun restorePreviousValues() {
        val prev = result.entry
        val restoredTm = prev?.totalMarks?.toString() ?: ""
        val restoredFc = prev?.failedCount
        val restoredGpa = formatGpaDigits(prev?.gpa)
        totalMarks = restoredTm
        failedCount = restoredFc
        gpaDigits = restoredGpa
        latestValues.tmStr = restoredTm
        latestValues.fc = restoredFc
        latestValues.gpaDigits = restoredGpa
        isEdited = false
        latestValues.edited = false
        saveStatus = "idle"
        pendingGpaFocus = false
        pendingRiskSave = null
        latestValues.onClearDraftFn()
    }

    LaunchedEffect(isTargetFocus) {
        if (isTargetFocus) {
            delay(60)
            try {
                marksFocusRequester.requestFocus()
            } catch (_: Exception) {}
            onFocusConsumed()
        }
    }

    LaunchedEffect(pendingGpaFocus, failedCount) {
        if (pendingGpaFocus && failedCount == 0) {
            // Wait briefly for AnimatedVisibility to compose/attach the GPA boxes before requesting focus
            repeat(8) {
                try {
                    gpaFocusRequester.requestFocus()
                    pendingGpaFocus = false
                    return@LaunchedEffect
                } catch (_: IllegalStateException) {
                    delay(40)
                } catch (_: Exception) {
                    pendingGpaFocus = false
                    return@LaunchedEffect
                }
            }
            pendingGpaFocus = false
        }
    }

    LaunchedEffect(result.entry) {
        if (!isEdited && savedDraft == null && result.entry != null) {
            val newTm = result.entry.totalMarks.toString()
            val newFc = result.entry.failedCount
            if (totalMarks != newTm) totalMarks = newTm
            if (failedCount != newFc) failedCount = newFc
            // Keep existing gpaDigits when failedCount > 0 saves gpa = null so 0 -> n -> 0 restores it; never pre-fill 0.0
            if (result.entry.gpa != null && result.entry.gpa > 0.0) {
                val newGpa = formatGpaDigits(result.entry.gpa)
                if (gpaDigits != newGpa) gpaDigits = newGpa
            }
        }
    }

    if (result.entry?.syncState == SyncState.ERROR) {
        LaunchedEffect(Unit) {
            showSnackbar("Failed to sync roll ${result.roster.roll} — will retry.")
        }
    }

    val isMarksInvalid = isMarksInputInvalid(totalMarks)

    val isGpaInvalid = isGpaDigitsInvalid(gpaDigits)
    val isRowIncomplete = isEdited && isRowDraftIncomplete(
        PendingRowDraft(totalMarks, failedCount, gpaDigits)
    )

    val performVerifiedSave: (Int, Int, Double?) -> Unit = { tm, fc, gpa ->
        latestValues.onSaveFn(result.roster.roll, tm, fc, gpa)
        latestValues.onClearDraftFn()
        latestValues.edited = false
        isEdited = false
        saveStatus = "saved"
    }

    val commitSaveNow: (Boolean) -> Boolean = { advanceAfter ->
        when (val decision = decideRowSave(
            existingEntry = latestValues.existingEntry,
            totalMarks = latestValues.tmStr,
            failedCount = latestValues.fc,
            gpaDigits = latestValues.gpaDigits
        )) {
            is RowSaveDecision.Ready -> {
                performVerifiedSave(decision.totalMarks, decision.failedCount, decision.gpa)
                true
            }
            is RowSaveDecision.Risky -> {
                saveStatus = "idle"
                pendingRiskSave = PendingRiskSave(
                    totalMarks = decision.totalMarks,
                    failedCount = decision.failedCount,
                    gpa = decision.gpa,
                    reasons = decision.reasons,
                    advanceAfter = advanceAfter
                )
                false
            }
            is RowSaveDecision.Invalid -> false
        }
    }

    pendingRiskSave?.let { risk ->
        val oldEntry = result.entry
        AlertDialog(
            onDismissRequest = { restorePreviousValues() },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "পরিবর্তনটি নিশ্চিত করুন",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (oldEntry != null) {
                        val oldGpaText = oldEntry.gpa?.takeIf { it > 0.0 }?.let {
                            String.format(java.util.Locale.US, "%.2f", it)
                        } ?: "—"
                        Text(
                            text = "আগে: নম্বর ${oldEntry.totalMarks}, ফেল ${oldEntry.failedCount}, GPA $oldGpaText",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val newGpaText = risk.gpa?.let {
                        String.format(java.util.Locale.US, "%.2f", it)
                    } ?: "—"
                    Text(
                        text = "নতুন: নম্বর ${risk.totalMarks}, ফেল ${risk.failedCount}, GPA $newGpaText",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    risk.reasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pending = pendingRiskSave ?: return@Button
                        pendingRiskSave = null
                        performVerifiedSave(pending.totalMarks, pending.failedCount, pending.gpa)
                        if (pending.advanceAfter) {
                            onAutoAdvance()
                        }
                    },
                    modifier = Modifier.testTag("confirm_risky_save_button_${result.roster.roll}")
                ) {
                    Text("সংরক্ষণ করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { restorePreviousValues() },
                    modifier = Modifier.testTag("cancel_risky_save_button_${result.roster.roll}")
                ) {
                    Text("বাতিল")
                }
            }
        )
    }

    fun requestMarksFocusSafely() {
        try {
            marksFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    fun handleAdvance(fromAutoComplete: Boolean = false) {
        if (fromAutoComplete && !latestValues.edited) {
            return
        }
        if (latestValues.edited) {
            when (val decision = decideRowSave(
                existingEntry = latestValues.existingEntry,
                totalMarks = latestValues.tmStr,
                failedCount = latestValues.fc,
                gpaDigits = latestValues.gpaDigits
            )) {
                is RowSaveDecision.Invalid -> {
                    when (decision.reason) {
                        RowSaveInvalidReason.INVALID_MARKS -> {
                            showSnackbar("সঠিক মোট নম্বর দিন (০-১১৫০)")
                            requestMarksFocusSafely()
                        }
                        RowSaveInvalidReason.MISSING_FAILED_COUNT -> {
                            failedCount = 0
                            latestValues.fc = 0
                            isEdited = true
                            latestValues.edited = true
                            syncDraftNow()
                            pendingGpaFocus = true
                            showSnackbar("ফেল বিষয় ০ (পাস) ধরা হয়েছে — জিপিএ দিন")
                        }
                        RowSaveInvalidReason.INVALID_GPA -> {
                            pendingGpaFocus = true
                            showSnackbar("জিপিএ ১.০০ থেকে ৫.০০ এর মধ্যে হতে হবে (০.xx গ্রহণযোগ্য নয়)")
                        }
                        RowSaveInvalidReason.INCOMPLETE_GPA -> {
                            pendingGpaFocus = true
                            showSnackbar("সম্পূর্ণ ৩ অঙ্কের জিপিএ দিন (যেমন ৪.৮০)")
                        }
                    }
                    return
                }
                is RowSaveDecision.Risky -> {
                    saveStatus = "idle"
                    pendingRiskSave = PendingRiskSave(
                        totalMarks = decision.totalMarks,
                        failedCount = decision.failedCount,
                        gpa = decision.gpa,
                        reasons = decision.reasons,
                        advanceAfter = true
                    )
                    return
                }
                is RowSaveDecision.Ready -> {
                    performVerifiedSave(decision.totalMarks, decision.failedCount, decision.gpa)
                }
            }
        }
        onAutoAdvance()
    }

    LaunchedEffect(saveStatus) {
        if (saveStatus == "saved") {
            delay(2000)
            if (saveStatus == "saved") {
                saveStatus = "idle"
            }
        }
    }

    // Debounced Auto-Save Loop (1.5s of no typing) - ONLY active when user has modified data
    if (isEdited && pendingRiskSave == null) {
        LaunchedEffect(totalMarks, failedCount, gpaDigits) {
            val canSave = decideRowSave(
                existingEntry = latestValues.existingEntry,
                totalMarks = totalMarks,
                failedCount = failedCount,
                gpaDigits = gpaDigits
            ) !is RowSaveDecision.Invalid

            if (!canSave) {
                if (saveStatus == "saving") {
                    saveStatus = "idle"
                }
                return@LaunchedEffect
            }

            saveStatus = "saving"
            delay(1500)
            commitSaveNow(false)
        }
    }

    DisposableEffect(result.roster.section, result.roster.roll) {
        onDispose {
            if (latestValues.edited) {
                val decision = decideRowSave(
                    existingEntry = latestValues.existingEntry,
                    totalMarks = latestValues.tmStr,
                    failedCount = latestValues.fc,
                    gpaDigits = latestValues.gpaDigits
                )
                if (decision is RowSaveDecision.Ready) {
                    latestValues.onSaveFn(result.roster.roll, decision.totalMarks, decision.failedCount, decision.gpa)
                    latestValues.onClearDraftFn()
                    latestValues.edited = false
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (serialRank != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "#$serialRank",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Roll ${result.roster.roll} — ${result.roster.name}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    // Status Indicator Badge + Group Chip + Auto-Advance Action Button
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when (saveStatus) {
                            "saving" -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.5.dp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            "Saving...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            "saved" -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFE8F5E9))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Saved",
                                            tint = Color(0xFF2E7D32),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            "Saved",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF2E7D32)
                                        )
                                    }
                                }
                            }
                            else -> {
                                val (bgColor, textColor, borderColor, dotColor, text) = when (result.entry?.syncState) {
                                    SyncState.SYNCED -> if (isDark) {
                                        Quint(Color(0xFF102A43), Color(0xFF93C5FD), Color(0xFF1D4ED8), Color(0xFF60A5FA), "Synced")
                                    } else {
                                        Quint(Color(0xFFE3F2FD), Color(0xFF0D47A1), Color(0xFF90CAF9), Color(0xFF1976D2), "Synced")
                                    }
                                    SyncState.DRAFT -> if (isDark) {
                                        Quint(Color(0xFF38230B), Color(0xFFFDE68A), Color(0xFFB45309), Color(0xFFFBBF24), "Draft")
                                    } else {
                                        Quint(Color(0xFFFFF3E0), Color(0xFFBF360C), Color(0xFFFFB74D), Color(0xFFF57C00), "Draft")
                                    }
                                    SyncState.ERROR -> if (isDark) {
                                        Quint(Color(0xFF3B1219), Color(0xFFFECDD3), Color(0xFFBE123C), Color(0xFFF43F5E), "Sync Error")
                                    } else {
                                        Quint(Color(0xFFFFEBEE), Color(0xFFB71C1C), Color(0xFFEF9A9A), Color(0xFFD32F2F), "Sync Error")
                                    }
                                    null -> Quint(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        MaterialTheme.colorScheme.outline,
                                        "Not Started"
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bgColor)
                                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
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
                                            text = text,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = textColor
                                        )
                                    }
                                }
                            }
                        }

                        if (isRowIncomplete) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("incomplete_row_tag_${result.roster.roll}")
                            ) {
                                Text(
                                    text = "অসম্পূর্ণ",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }

                        RosterGroupChip(
                            studentGroup = result.roster.studentGroup,
                            roll = result.roster.roll
                        )

                        // Auto-Advance Next Action Pill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isEdited) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.dp,
                                if (isEdited) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else Color.Transparent
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { handleAdvance(fromAutoComplete = false) }
                                .testTag("auto_advance_button_${result.roster.roll}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (isEdited) "Save & Next" else "Next",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isEdited) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Next Student",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isEdited) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                
                OutlinedTextField(
                    value = totalMarks,
                    onValueChange = {
                        val normalized = it.toAsciiDigits().filter { ch -> ch in '0'..'9' }
                        totalMarks = normalized
                        latestValues.tmStr = normalized
                        isEdited = true
                        latestValues.edited = true
                        syncDraftNow()
                    },
                    label = { Text("Total Marks") },
                    placeholder = { Text("0-1150") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = if (failedCount == null || failedCount == 0) ImeAction.Next else ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            if (latestValues.fc == null) {
                                failedCount = 0
                                latestValues.fc = 0
                                isEdited = true
                                latestValues.edited = true
                                syncDraftNow()
                                pendingGpaFocus = true
                            } else if (latestValues.fc == 0) {
                                pendingGpaFocus = true
                            } else {
                                handleAdvance(fromAutoComplete = false)
                            }
                        },
                        onDone = {
                            handleAdvance(fromAutoComplete = false)
                        }
                    ),
                    modifier = Modifier
                        .width(120.dp)
                        .focusRequester(marksFocusRequester)
                        .testTag("marks_input_${result.roster.roll}"),
                    singleLine = true,
                    isError = isMarksInvalid,
                    supportingText = if (isMarksInvalid) { { Text("0-1150") } } else null
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                "Failed Subjects:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))

            // Efficient 5x2 grid of numeric selectors (0-9) - avoids heavy dynamic FlowRow measure cycles
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    (0..4).forEach { number ->
                        FailedSubjectPill(
                            number = number,
                            isSelected = failedCount == number,
                            onClick = {
                                failedCount = number
                                latestValues.fc = number
                                if (number != 0) {
                                    pendingGpaFocus = false
                                }
                                isEdited = true
                                latestValues.edited = true
                                syncDraftNow()
                            }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    (5..9).forEach { number ->
                        FailedSubjectPill(
                            number = number,
                            isSelected = failedCount == number,
                            onClick = {
                                failedCount = number
                                latestValues.fc = number
                                pendingGpaFocus = false
                                isEdited = true
                                latestValues.edited = true
                                syncDraftNow()
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = failedCount == 0,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "GPA",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isGpaInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    GpaInputBoxes(
                        value = gpaDigits,
                        onValueChange = {
                            val normalized = it.toAsciiDigits()
                            gpaDigits = normalized
                            latestValues.gpaDigits = normalized
                            isEdited = true
                            latestValues.edited = true
                            syncDraftNow()
                        },
                        isError = isGpaInvalid,
                        firstBoxFocusRequester = gpaFocusRequester,
                        onComplete = { fromAutoComplete ->
                            handleAdvance(fromAutoComplete = fromAutoComplete)
                        }
                    )
                    if (isGpaInvalid) {
                        Text(
                            text = "বৈধ জিপিএ: ১.০০ থেকে ৫.০০ (০.xx গ্রহণযোগ্য নয়)",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 2.dp, start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FailedSubjectPill(
    number: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor = when {
        isSelected && number == 0 -> Color(0xFFE8F5E9)
        isSelected -> Color(0xFFFFEBEE)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val contentColor = when {
        isSelected && number == 0 -> Color(0xFF2E7D32)
        isSelected -> Color(0xFFC62828)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (isSelected) {
        if (number == 0) Color(0xFF2E7D32) else Color(0xFFC62828)
    } else Color.Transparent

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .then(
                if (isSelected) Modifier.border(1.5.dp, borderColor, CircleShape)
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = contentColor
        )
    }
}

