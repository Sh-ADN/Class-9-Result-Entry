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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ResultApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val scale = remember { Animatable(0.5f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(key1 = true) {
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000)
            )
        }
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000)
            )
        }
        delay(2000L)
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(scale.value).alpha(alpha.value)
        ) {
            Image(
                painter = painterResource(id = R.drawable.app_icon_perfect_pro_1787968956161),
                contentDescription = "App Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(150.dp)
                    .clip(RoundedCornerShape(24.dp))
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Class 9 Result Entry",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultApp(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = viewModel(factory = MainViewModelFactory)
) {
    val section by viewModel.section.collectAsState()
    val navController = rememberNavController()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (section != null) {
                    viewModel.syncNow()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val startDestination = "splash"

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable("splash") {
            SplashScreen(onTimeout = {
                val nextDest = if (section == null) "setup" else "roster"
                navController.navigate(nextDest) {
                    popUpTo("splash") { inclusive = true }
                }
            })
        }
        composable("setup") {
            SetupScreen(
                currentSection = section,
                onSectionSelected = { sec ->
                    viewModel.setSection(sec)
                    navController.navigate("roster") {
                        popUpTo("setup") { inclusive = true }
                    }
                }
            )
        }
        composable("roster") {
            RosterScreen(
                viewModel = viewModel,
                onNavigateToSettings = { navController.navigate("setup") },
                onNavigateToCombinedResult = { navController.navigate("combined") }
            )
        }
        composable("combined") {
            com.abutorab.resultentry.ui.CombinedResultScreen(
                onNavigateBack = { navController.navigateUp() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    currentSection: String?,
    onSectionSelected: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Select Section") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Please select your section:", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = { onSectionSelected("A") },
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text("Section A — জনাব মেজবা উদ্দিন", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { onSectionSelected("B") },
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text("Section B — জনাব অনন্য দেবনাথ", style = MaterialTheme.typography.titleMedium)
            }
            if (currentSection != null) {
                val teacherName = if (currentSection == "A") "জনাব মেজবা উদ্দিন" else "জনাব অনন্য দেবনাথ"
                Spacer(modifier = Modifier.height(32.dp))
                Text("Currently selected: Section $currentSection ($teacherName)")
            }
        }
    }
}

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
                                        text = "Synced: $syncedCount",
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
                                        text = "Drafts: $draftCount",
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
                                    text = "Pending: $notStartedCount",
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
                                    Icon(Icons.Default.Share, contentDescription = "Export", modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = onNavigateToCombinedResult,
                                    modifier = Modifier.size(38.dp).testTag("action_combined_button")
                                ) {
                                    Icon(Icons.Default.Assessment, contentDescription = "Combined Result", modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.refreshData() },
                                    modifier = Modifier.size(38.dp).testTag("action_refresh_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Roster", modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.syncNow() },
                                    modifier = Modifier.size(38.dp).testTag("action_sync_button")
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = "Sync Now", modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = onNavigateToSettings,
                                    modifier = Modifier.size(38.dp).testTag("action_settings_button")
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings", modifier = Modifier.size(20.dp))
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
                                    text = "Unsent: $unsentCount",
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
                                    text = "Missing: $notStartedCount",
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

    val tmInt = totalMarks.toAsciiDigits().toIntOrNull()
    val isMarksInvalid = totalMarks.isNotEmpty() && (
        tmInt == null || tmInt !in EntrySafetyThresholds.MIN_MARKS..EntrySafetyThresholds.MAX_MARKS
    )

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
        val tm = latestValues.tmStr.toAsciiDigits().toIntOrNull()
        val marksValid = tm != null && tm in EntrySafetyThresholds.MIN_MARKS..EntrySafetyThresholds.MAX_MARKS
        val fc = latestValues.fc
        val gDigits = latestValues.gpaDigits.toAsciiDigits()

        if (marksValid && fc != null) {
            val resolvedGpaValid: Boolean
            val resolvedGpa: Double?
            if (fc > 0) {
                resolvedGpaValid = true
                resolvedGpa = null
            } else if (isGpaComplete(gDigits) && !isGpaDigitsInvalid(gDigits)) {
                val g = parseCompleteGpa(gDigits)
                if (g != null && g in EntrySafetyThresholds.MIN_GPA..EntrySafetyThresholds.MAX_GPA) {
                    resolvedGpaValid = true
                    resolvedGpa = g
                } else {
                    resolvedGpaValid = false
                    resolvedGpa = null
                }
            } else {
                resolvedGpaValid = false
                resolvedGpa = null
            }

            if (!resolvedGpaValid) {
                false
            } else {
                val riskCheck = evaluateEntrySaveRisk(latestValues.existingEntry, tm, fc)
                if (riskCheck.isRisky) {
                    saveStatus = "idle"
                    pendingRiskSave = PendingRiskSave(
                        totalMarks = tm,
                        failedCount = fc,
                        gpa = resolvedGpa,
                        reasons = riskCheck.reasons,
                        advanceAfter = advanceAfter
                    )
                    false
                } else {
                    performVerifiedSave(tm, fc, resolvedGpa)
                    true
                }
            }
        } else {
            false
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
            val tm = latestValues.tmStr.toAsciiDigits().toIntOrNull()
            val marksValid = tm != null && tm in EntrySafetyThresholds.MIN_MARKS..EntrySafetyThresholds.MAX_MARKS
            val fc = latestValues.fc
            val gDigits = latestValues.gpaDigits.toAsciiDigits()

            if (!marksValid) {
                showSnackbar("সঠিক মোট নম্বর দিন (০-১১৫০)")
                requestMarksFocusSafely()
                return
            }
            if (fc == null) {
                failedCount = 0
                latestValues.fc = 0
                isEdited = true
                latestValues.edited = true
                syncDraftNow()
                pendingGpaFocus = true
                showSnackbar("ফেল বিষয় ০ (পাস) ধরা হয়েছে — জিপিএ দিন")
                return
            }
            if (fc == 0) {
                if (isGpaDigitsInvalid(gDigits)) {
                    pendingGpaFocus = true
                    showSnackbar("জিপিএ ১.০০ থেকে ৫.০০ এর মধ্যে হতে হবে (০.xx গ্রহণযোগ্য নয়)")
                    return
                }
                if (!isGpaComplete(gDigits)) {
                    pendingGpaFocus = true
                    showSnackbar("সম্পূর্ণ ৩ অঙ্কের জিপিএ দিন (যেমন ৪.৮০)")
                    return
                }
            }
            if (!commitSaveNow(true)) {
                if (pendingRiskSave == null) {
                    showSnackbar("সম্পূর্ণ ও সঠিক তথ্য দিন")
                }
                return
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
            val tm = totalMarks.toAsciiDigits().toIntOrNull()
            val marksValid = tm != null && tm in EntrySafetyThresholds.MIN_MARKS..EntrySafetyThresholds.MAX_MARKS
            val fc = failedCount
            val gDigits = gpaDigits.toAsciiDigits()
            val canSave = marksValid && fc != null && (
                fc > 0 || (fc == 0 && isGpaComplete(gDigits) && !isGpaDigitsInvalid(gDigits))
            )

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
                val tm = latestValues.tmStr.toAsciiDigits().toIntOrNull()
                val marksValid = tm != null && tm in EntrySafetyThresholds.MIN_MARKS..EntrySafetyThresholds.MAX_MARKS
                val fc = latestValues.fc
                val gDigits = latestValues.gpaDigits.toAsciiDigits()
                if (marksValid && fc != null) {
                    val resolvedGpa = if (fc > 0) {
                        null
                    } else if (isGpaComplete(gDigits) && !isGpaDigitsInvalid(gDigits)) {
                        parseCompleteGpa(gDigits)?.takeIf {
                            it in EntrySafetyThresholds.MIN_GPA..EntrySafetyThresholds.MAX_GPA
                        }
                    } else {
                        null
                    }
                    val complete = fc > 0 || resolvedGpa != null
                    if (complete) {
                        val riskCheck = evaluateEntrySaveRisk(latestValues.existingEntry, tm!!, fc)
                        if (!riskCheck.isRisky) {
                            latestValues.onSaveFn(result.roster.roll, tm, fc, resolvedGpa)
                            latestValues.onClearDraftFn()
                            latestValues.edited = false
                        }
                    }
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
