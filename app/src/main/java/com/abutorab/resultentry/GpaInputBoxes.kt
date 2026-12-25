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
import com.abutorab.resultentry.ui.draftKey
import com.abutorab.resultentry.ui.evaluateEntrySaveRisk
import com.abutorab.resultentry.ui.isRowDraftIncomplete
import com.abutorab.resultentry.ui.theme.MyApplicationTheme
import com.abutorab.resultentry.ui.toAsciiDigits
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


internal fun formatGpaDigits(gpa: Double?): String {
    if (gpa == null || gpa <= 0.0) return ""
    return String.format(java.util.Locale.US, "%.2f", gpa).replace(".", "")
}

internal fun isGpaComplete(digits: String): Boolean {
    val normalized = digits.toAsciiDigits()
    return normalized.length == 3 && normalized.all { it in '0'..'9' }
}

internal fun parseCompleteGpa(digits: String): Double? {
    val normalized = digits.toAsciiDigits()
    if (!isGpaComplete(normalized)) return null
    return "${normalized[0]}.${normalized.substring(1, 3)}".toDoubleOrNull()
}

internal fun isGpaDigitsInvalid(digits: String): Boolean {
    val normalized = digits.toAsciiDigits()
    if (normalized.isEmpty()) return false
    val firstDigit = normalized.getOrNull(0)?.takeIf { it in '0'..'9' }?.digitToIntOrNull()
    if (firstDigit != null && (firstDigit == 0 || firstDigit > 5)) return true
    if (firstDigit == 5) {
        val d1 = normalized.getOrNull(1)?.takeIf { it in '0'..'9' }?.digitToIntOrNull()
        val d2 = normalized.getOrNull(2)?.takeIf { it in '0'..'9' }?.digitToIntOrNull()
        if ((d1 != null && d1 > 0) || (d2 != null && d2 > 0)) return true
    }
    if (isGpaComplete(normalized)) {
        val gpa = parseCompleteGpa(normalized) ?: return true
        return gpa !in EntrySafetyThresholds.MIN_GPA..EntrySafetyThresholds.MAX_GPA
    }
    return false
}

@Composable
fun GpaInputBoxes(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    firstBoxFocusRequester: FocusRequester? = null,
    onComplete: (Boolean) -> Unit = {}
) {
    val focusRequesters = remember { List(3) { FocusRequester() } }
    val box0Requester = firstBoxFocusRequester ?: focusRequesters[0]
    var pendingFocus by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val currentOnComplete by rememberUpdatedState(onComplete)
    var autoCompleteJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            autoCompleteJob?.cancel()
            autoCompleteJob = null
        }
    }

    if (pendingFocus != null) {
        LaunchedEffect(pendingFocus) {
            pendingFocus?.let { target ->
                try {
                    if (target == 0) box0Requester.requestFocus() else focusRequesters[target].requestFocus()
                } catch (_: Exception) {}
                pendingFocus = null
            }
        }
    }

    fun setDigit(index: Int, digit: Char): String {
        val currentArray = CharArray(3) { i -> value.getOrElse(i) { ' ' } }
        currentArray[index] = digit
        val updated = String(currentArray).trimEnd()
        autoCompleteJob?.cancel()
        autoCompleteJob = null
        onValueChange(updated)
        return updated
    }

    fun clearDigit(index: Int): String {
        val currentArray = CharArray(3) { i -> value.getOrElse(i) { ' ' } }
        currentArray[index] = ' '
        val updated = String(currentArray).trimEnd()
        autoCompleteJob?.cancel()
        autoCompleteJob = null
        onValueChange(updated)
        return updated
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GpaSingleBox(
            char = value.getOrNull(0),
            isError = isError,
            focusRequester = box0Requester,
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next,
            onValueChange = { newStr ->
                val normalized = newStr.toAsciiDigits()
                if (normalized.contains('.')) {
                    pendingFocus = 1
                } else {
                    val digit = normalized.replace(Regex("[^\\d]"), "").lastOrNull()
                    if (digit != null) {
                        setDigit(0, digit)
                        pendingFocus = 1
                    } else {
                        clearDigit(0)
                    }
                }
            },
            onImeAction = { pendingFocus = 1 },
            onBackspace = { /* box 0 has no earlier box */ }
        )
        Text(
            text = ".",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        GpaSingleBox(
            char = value.getOrNull(1),
            isError = isError,
            focusRequester = focusRequesters[1],
            imeAction = ImeAction.Next,
            onValueChange = { newStr ->
                val digit = newStr.toAsciiDigits().replace(Regex("[^\\d]"), "").lastOrNull()
                if (digit != null) {
                    setDigit(1, digit)
                    pendingFocus = 2
                } else {
                    clearDigit(1)
                    pendingFocus = 0
                }
            },
            onImeAction = { pendingFocus = 2 },
            onBackspace = { pendingFocus = 0 }
        )
        Spacer(modifier = Modifier.width(8.dp))
        GpaSingleBox(
            char = value.getOrNull(2),
            isError = isError,
            focusRequester = focusRequesters[2],
            imeAction = ImeAction.Done,
            onValueChange = { newStr ->
                val digit = newStr.toAsciiDigits().replace(Regex("[^\\d]"), "").lastOrNull()
                if (digit != null) {
                    val updated = setDigit(2, digit)
                    if (isGpaComplete(updated)) {
                        autoCompleteJob = scope.launch {
                            delay(250)
                            currentOnComplete(true)
                        }
                    }
                } else {
                    clearDigit(2)
                    pendingFocus = 1
                }
            },
            onImeAction = {
                autoCompleteJob?.cancel()
                autoCompleteJob = null
                currentOnComplete(false)
            },
            onBackspace = {
                autoCompleteJob?.cancel()
                autoCompleteJob = null
                pendingFocus = 1
            }
        )
    }
}

@Composable
fun GpaSingleBox(
    char: Char?,
    isError: Boolean,
    focusRequester: FocusRequester,
    onValueChange: (String) -> Unit,
    onBackspace: () -> Unit,
    keyboardType: KeyboardType = KeyboardType.Number,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {}
) {
    val hasValue = char != null && char != ' '
    BasicTextField(
        value = if (hasValue) char.toString() else "",
        onValueChange = { onValueChange(it) },
        modifier = Modifier
            .size(56.dp)
            .border(
                width = if (hasValue) 2.dp else 1.dp,
                color = if (isError) MaterialTheme.colorScheme.error
                        else if (hasValue) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                shape = MaterialTheme.shapes.small
            )
            .focusRequester(focusRequester)
            .onKeyEvent {
                if (it.key == Key.Backspace && (!hasValue)) {
                    onBackspace()
                    true
                } else false
            },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        textStyle = MaterialTheme.typography.headlineMedium.copy(
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        ),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.Center) {
                innerTextField()
            }
        }
    )
}
