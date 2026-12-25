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


fun Int.toBengaliDigits(): String {
    val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    return this.toString().map { if (it in '0'..'9') bengaliDigits[it - '0'] else it }.joinToString("")
}

enum class ConsiderationCategory {
    MERIT,
    SPECIAL
}

data class Quint<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

@Composable
fun CategoryCounterBadge(
    title: String,
    count: Int,
    isSelected: Boolean,
    containerColor: Color,
    contentColor: Color,
    selectedContainerColor: Color,
    selectedContentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (isSelected) selectedContainerColor else containerColor
    val textCol = if (isSelected) selectedContentColor else contentColor
    val borderCol = if (isSelected) selectedContentColor.copy(alpha = 0.85f) else contentColor.copy(alpha = 0.35f)

    Box(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = borderCol,
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                color = textCol,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = count.toBengaliDigits(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                color = textCol,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RosterScreen(
    viewModel: MainViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToCombinedResult: () -> Unit
) {
    val results by viewModel.studentResults.collectAsState()
    val sectionResults by viewModel.sectionResults.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val unsentCount by viewModel.unsentCount.collectAsState()
    val incompleteCount by viewModel.incompleteCount.collectAsState()
    val rowDrafts by viewModel.rowDrafts.collectAsState()
    val syncError by viewModel.syncError.collectAsState()
    val lastSuccessfulSyncAt by viewModel.lastSuccessfulSyncAt.collectAsState()
    val offRosterRolls by viewModel.offRosterRolls.collectAsState()
    val currentSection by viewModel.section.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val lastSyncLabel = remember(lastSuccessfulSyncAt) {
        val ts = lastSuccessfulSyncAt
        if (ts == null || ts <= 0L) {
            "never"
        } else {
            val now = Date()
            val syncDate = Date(ts)
            val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.US)
            val fmt = if (dayFmt.format(now) == dayFmt.format(syncDate)) {
                SimpleDateFormat("HH:mm", Locale.US)
            } else {
                SimpleDateFormat("dd MMM, HH:mm", Locale.US)
            }
            fmt.format(syncDate)
        }
    }
    
    val syncedCount = remember(sectionResults) { sectionResults.count { it.entry?.syncState == SyncState.SYNCED } }
    val draftCount = remember(sectionResults) { sectionResults.count { it.entry?.syncState == SyncState.DRAFT } }
    val notStartedCount = remember(sectionResults) { sectionResults.count { it.entry == null } }
    
    val meritCount = remember(sectionResults) { sectionResults.count { it.entry != null && it.entry.failedCount == 0 } }
    val specialCount = remember(sectionResults) { sectionResults.count { it.entry != null && it.entry.failedCount > 0 } }

    var showOnlyNotStarted by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<ConsiderationCategory?>(null) }
    var focusedStudentRoll by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(currentSection) {
        selectedCategory = null
        showOnlyNotStarted = false
        focusedStudentRoll = null
    }

    val meritComparator = remember {
        compareByDescending<StudentResult> { it.entry?.gpa ?: 0.0 }
            .thenByDescending { it.entry?.totalMarks ?: 0 }
            .thenBy { it.roster.roll }
    }
    val specialComparator = remember {
        compareBy<StudentResult> {
            val fc = it.entry?.failedCount ?: Int.MAX_VALUE
            if (fc >= 4) 4 else fc
        }
            .thenByDescending { it.entry?.totalMarks ?: 0 }
            .thenBy { it.entry?.failedCount ?: Int.MAX_VALUE }
            .thenBy { it.roster.roll }
    }

    val rankMap = remember(sectionResults, selectedCategory) {
        val rankedStudents = when (selectedCategory) {
            ConsiderationCategory.MERIT -> sectionResults
                .filter { it.entry != null && it.entry.failedCount == 0 }
                .sortedWith(meritComparator)
            ConsiderationCategory.SPECIAL -> sectionResults
                .filter { it.entry != null && it.entry.failedCount > 0 }
                .sortedWith(specialComparator)
            null -> emptyList()
        }
        rankedStudents.mapIndexed { index, student ->
            student.roster.roll to (index + 1)
        }.toMap()
    }

    val displayResults = remember(results, showOnlyNotStarted, selectedCategory) {
        when {
            showOnlyNotStarted -> results.filter { it.entry == null }
            selectedCategory == ConsiderationCategory.MERIT -> results
                .filter { it.entry != null && it.entry.failedCount == 0 }
                .sortedWith(meritComparator)
            selectedCategory == ConsiderationCategory.SPECIAL -> results
                .filter { it.entry != null && it.entry.failedCount > 0 }
                .sortedWith(specialComparator)
            else -> results
        }
    }

    val isDark = isSystemInDarkTheme()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showSnackbarMsg: (String) -> Unit = remember {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    }
    
    var showExitDialog by remember { mutableStateOf(false) }
    var isActionsExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    BackHandler {
        showExitDialog = true
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Exit App") },
            text = { Text("Are you sure you want to exit the app?") },
            confirmButton = { 
                TextButton(
                    onClick = { 
                        showExitDialog = false
                        (context as? android.app.Activity)?.finish() 
                    }
                ) {
                    Text("Exit")
                }
            },
            dismissButton = { 
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Class 9 Result Entry",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            if (currentSection != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Section $currentSection",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Synced badge
                            Surface(
                                color = if (isDark) Color(0xFF102A43) else Color(0xFFE3F2FD),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFF1D4ED8) else Color(0xFF90CAF9))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(if (isDark) Color(0xFF60A5FA) else Color(0xFF1976D2), CircleShape)
                                    )
                                    Text(
                                        text = stringResource(R.string.badge_synced_count, syncedCount),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDark) Color(0xFF93C5FD) else Color(0xFF0D47A1)
                                    )
                                }
                            }
                            
                            // Draft badge
                            Surface(
                                color = if (isDark) Color(0xFF38230B) else Color(0xFFFFF3E0),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFFB45309) else Color(0xFFFFB74D))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(if (isDark) Color(0xFFFBBF24) else Color(0xFFF57C00), CircleShape)
                                    )
                                    Text(
                                        text = stringResource(R.string.badge_drafts_count, draftCount),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDark) Color(0xFFFDE68A) else Color(0xFFE65100)
                                    )
                                }
                            }

                            // Pending badge
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.badge_pending_count, notStartedCount),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Collapsible arrow button (‹ when hidden, › when expanded)
                        Surface(
                            shape = CircleShape,
                            color = if (isActionsExpanded) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isActionsExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else Color.Transparent
                            ),
                            tonalElevation = 2.dp,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            IconButton(
                                onClick = { isActionsExpanded = !isActionsExpanded },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("toggle_actions_arrow_button")
                            ) {
                                Icon(
                                    imageVector = if (isActionsExpanded) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                                    contentDescription = if (isActionsExpanded) "Hide tools" else "Show tools",
                                    tint = if (isActionsExpanded) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Smoothly animated action icons
                        AnimatedVisibility(
                            visible = isActionsExpanded,
                            enter = fadeIn(animationSpec = tween(220)) + expandHorizontally(
                                expandFrom = Alignment.Start,
                                animationSpec = tween(260)
                            ),
                            exit = fadeOut(animationSpec = tween(180)) + shrinkHorizontally(
                                shrinkTowards = Alignment.Start,
                                animationSpec = tween(220)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val csvBuilder = java.lang.StringBuilder()
                                        csvBuilder.append("Roll,Name,Total Marks,Failed Count,GPA\n")
                                        results.forEach { res ->
                                            val entry = res.entry
                                            if (entry != null) {
                                                val gpaStr = entry.gpa?.toString() ?: ""
                                                csvBuilder.append("${res.roster.roll},\"${res.roster.name}\",${entry.totalMarks},${entry.failedCount},$gpaStr\n")
                                            }
                                        }
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TITLE, "Section $currentSection Results")
                                            putExtra(Intent.EXTRA_TEXT, csvBuilder.toString())
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Export Section $currentSection"))
                                    },
                                    modifier = Modifier.size(38.dp).testTag("action_export_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = stringResource(R.string.label_export), modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = onNavigateToCombinedResult,
                                    modifier = Modifier.size(38.dp).testTag("action_combined_button")
                                ) {
                                    Icon(Icons.Default.Assessment, contentDescription = stringResource(R.string.label_combined_result), modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.refreshData() },
                                    modifier = Modifier.size(38.dp).testTag("action_refresh_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.label_refresh_roster), modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.syncNow() },
                                    modifier = Modifier.size(38.dp).testTag("action_sync_button")
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = stringResource(R.string.label_sync_now), modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = onNavigateToSettings,
                                    modifier = Modifier.size(38.dp).testTag("action_settings_button")
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.label_settings), modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isRefreshing || isSyncing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            AnimatedVisibility(visible = syncError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "সিঙ্ক ব্যর্থ",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (unsentCount > 0) {
                                "সিঙ্ক ব্যর্থ — $unsentCount টি এন্ট্রি পাঠানো হয়নি"
                            } else {
                                "সিঙ্ক ব্যর্থ — সার্ভারের সাথে সংযোগ হয়নি"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.retrySync() },
                            enabled = !isRefreshing && !isSyncing,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sync_retry_button")
                        ) {
                            Text(
                                text = "Retry",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Interactive Compact Header for Section Selection, Live Consideration Summary & Search
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                    // Unsent count + last successful sync timestamp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (unsentCount > 0) {
                                    if (isDark) Color(0xFF422006) else Color(0xFFFFF3E0)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                shape = RoundedCornerShape(6.dp),
                                border = if (unsentCount > 0) {
                                    BorderStroke(1.dp, if (isDark) Color(0xFFF59E0B) else Color(0xFFE65100))
                                } else {
                                    null
                                },
                                modifier = Modifier.testTag("unsent_count_badge")
                            ) {
                                Text(
                                    text = stringResource(R.string.badge_unsent_count, unsentCount),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (unsentCount > 0) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (unsentCount > 0) {
                                        if (isDark) Color(0xFFFCD34D) else Color(0xFFBF360C)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }

                            if (incompleteCount > 0) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("incomplete_count_badge")
                                ) {
                                    Text(
                                        text = "Incomplete: $incompleteCount",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "last successful sync: $lastSyncLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.testTag("last_sync_text")
                        )
                    }

                    // Row 1: Teacher Name + Compact Missing Filter Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val teacherName = if (currentSection == "A") "জনাব মেজবা উদ্দিন" else if (currentSection == "B") "জনাব অনন্য দেবনাথ" else ""
                        if (teacherName.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "শ্রেণি শিক্ষক: $teacherName",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        Box(
                            modifier = Modifier
                                .height(22.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (showOnlyNotStarted) MaterialTheme.colorScheme.errorContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (showOnlyNotStarted) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else Color.Transparent,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clickable {
                                    showOnlyNotStarted = !showOnlyNotStarted
                                    if (showOnlyNotStarted) selectedCategory = null
                                }
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .background(
                                            if (showOnlyNotStarted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            CircleShape
                                        )
                                )
                                Text(
                                    text = stringResource(R.string.badge_missing_count, notStartedCount),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                                    color = if (showOnlyNotStarted) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    // Row 2: Fixed Live Consideration Category Summary Bar (মেধা, বিশেষ)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategoryCounterBadge(
                            title = "মেধাতালিকা",
                            count = meritCount,
                            isSelected = selectedCategory == ConsiderationCategory.MERIT,
                            containerColor = if (isDark) Color(0xFF1B3822) else Color(0xFFE8F5E9),
                            contentColor = if (isDark) Color(0xFFA5D6A7) else Color(0xFF1B5E20),
                            selectedContainerColor = Color(0xFF2E7D32),
                            selectedContentColor = Color.White,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                selectedCategory = if (selectedCategory == ConsiderationCategory.MERIT) null else ConsiderationCategory.MERIT
                                if (selectedCategory != null) showOnlyNotStarted = false
                            }
                        )
                        CategoryCounterBadge(
                            title = "বিশেষ বিবেচনা",
                            count = specialCount,
                            isSelected = selectedCategory == ConsiderationCategory.SPECIAL,
                            containerColor = if (isDark) Color(0xFF2E163B) else Color(0xFFF3E5F5),
                            contentColor = if (isDark) Color(0xFFCE93D8) else Color(0xFF6A1B9A),
                            selectedContainerColor = Color(0xFF7B1FA2),
                            selectedContentColor = Color.White,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                selectedCategory = if (selectedCategory == ConsiderationCategory.SPECIAL) null else ConsiderationCategory.SPECIAL
                                if (selectedCategory != null) showOnlyNotStarted = false
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    // Row 3: Compact Instant Search Bar
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                "Search Roll or Name...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                            )
                                        }
                                        innerTextField()
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { viewModel.setSearchQuery("") },
                                            modifier = Modifier.size(22.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Clear Search",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    )

                    AnimatedVisibility(
                        visible = selectedCategory != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val catTitle = when (selectedCategory) {
                                    ConsiderationCategory.MERIT -> "মেধাতালিকা (০ ফেল) • জিপিএ/নম্বর অনুসারে সাজানো (Rank #)"
                                    ConsiderationCategory.SPECIAL -> "বিশেষ বিবেচনা (১+ ফেল) • ১F→২F→৩F→৪+F ও নম্বর অনুসারে (Rank #)"
                                    null -> ""
                                }
                                Text(
                                    text = catTitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "✕ রিসেট",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { selectedCategory = null }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (displayResults.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = when {
                                        selectedCategory != null -> "এই বিবেচনা ক্যাটাগরিতে কোনো শিক্ষার্থী নেই"
                                        showOnlyNotStarted -> "সব শিক্ষার্থীর ফলাফল ইতিমধ্যে এন্ট্রি করা হয়েছে"
                                        searchQuery.isNotBlank() -> "কোনো মিল পাওয়া যায়নি"
                                        else -> "কোনো শিক্ষার্থী পাওয়া যায়নি"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (selectedCategory != null || showOnlyNotStarted || searchQuery.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(onClick = {
                                        selectedCategory = null
                                        showOnlyNotStarted = false
                                        viewModel.setSearchQuery("")
                                    }) {
                                        Text("ফিল্টার রিসেট করুন")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = displayResults,
                        key = { _, it -> "${it.roster.section}_${it.roster.roll}" },
                        contentType = { _, _ -> "student_row" }
                    ) { index, result ->
                        val serialRank = if (selectedCategory != null) rankMap[result.roster.roll] else null
                        val rowDraft = rowDrafts[draftKey(result.roster.section, result.roster.roll)]
                        if (result.roster.roll in offRosterRolls) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .testTag("off_roster_badge_${result.roster.roll}")
                            ) {
                                Text(
                                    text = stringResource(R.string.label_off_roster),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        QuickEditStudentRow(
                            result = result,
                            savedDraft = rowDraft,
                            serialRank = serialRank,
                            isTargetFocus = focusedStudentRoll == result.roster.roll,
                            onFocusConsumed = {
                                if (focusedStudentRoll == result.roster.roll) {
                                    focusedStudentRoll = null
                                }
                            },
                            hasPrevious = index > 0,
                            hasNext = index < displayResults.size - 1,
                            onNavigatePrev = {
                                if (index > 0) {
                                    val prevRoll = displayResults[index - 1].roster.roll
                                    focusedStudentRoll = prevRoll
                                    scope.launch {
                                        listState.animateScrollToItem((index - 1).coerceAtLeast(0))
                                    }
                                }
                            },
                            onAutoAdvance = {
                                if (index < displayResults.size - 1) {
                                    val nextRoll = displayResults[index + 1].roster.roll
                                    focusedStudentRoll = nextRoll
                                    scope.launch {
                                        listState.animateScrollToItem(index + 1)
                                    }
                                } else {
                                    showSnackbarMsg("শাখার শেষ শিক্ষার্থীর ফলাফল সম্পন্ন হয়েছে! 🎉")
                                }
                            },
                            onDraftChange = { draft ->
                                viewModel.updateRowDraft(result.roster.section, result.roster.roll, draft)
                            },
                            onClearDraft = {
                                viewModel.clearRowDraft(result.roster.section, result.roster.roll)
                            },
                            onSave = { roll, totalMarks, failedCount, gpa ->
                                viewModel.saveEntry(result.roster.section, roll, totalMarks, failedCount, gpa)
                            },
                            showSnackbar = showSnackbarMsg
                        )
                    }
                }
            }
        }
    }
}

