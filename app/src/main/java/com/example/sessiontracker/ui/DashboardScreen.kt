package com.example.sessiontracker.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sessiontracker.data.ActivityPackage
import com.example.sessiontracker.data.COURT_DURATIONS_MINUTES
import com.example.sessiontracker.data.SessionLog
import com.example.sessiontracker.data.formatHours
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    viewModel: SessionViewModel,
    onAddPackageClick: () -> Unit,
    onPackageClick: (Long) -> Unit
) {
    val packages by viewModel.allPackages.collectAsState(initial = emptyList())

    // Bottom Nav State
    var selectedTab by remember { mutableIntStateOf(0) }

    // Add Package State
    var showAddPackageDialog by remember { mutableStateOf(false) }

    // DatePicker State for logging — default to TODAY (midnight UTC of current day)
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedPackageIdForDate by remember { mutableStateOf<Long?>(null) }
    // Court packages: pick a duration first, then the date
    var showDurationDialog by remember { mutableStateOf(false) }
    var selectedDurationMinutes by remember { mutableIntStateOf(0) }

    // Confirmation Dialog States
    var packageToDelete by remember { mutableStateOf<Long?>(null) }
    var logToDelete by remember { mutableStateOf<Long?>(null) }
    var packageToArchive by remember { mutableStateOf<Long?>(null) }
    var packageToExtend by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        bottomBar = { BottomNavBar(selectedTab, onTabSelected = { selectedTab = it }) },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(onClick = { showAddPackageDialog = true }, containerColor = Color(0xFF00E5FF)) {
                    Text("+", style = MaterialTheme.typography.titleLarge, color = Color.Black)
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->

        if (selectedTab != 0) {
            when (selectedTab) {
                1 -> ArchiveScreen(viewModel = viewModel, innerPadding = paddingValues)
                2 -> StatsScreen(viewModel = viewModel, innerPadding = paddingValues)
                else -> BackupScreen(viewModel = viewModel, innerPadding = paddingValues)
            }
        } else {
            if (packages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    Text("No active sessions found. Click + to add one!", color = MaterialTheme.colorScheme.onBackground)
                }
            } else {
                val pagerState = rememberPagerState(pageCount = { packages.size })

                Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    // Pager Indicator
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(packages.size) { iteration ->
                            val color = if (pagerState.currentPage == iteration) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .size(8.dp)
                            )
                        }
                    }

                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        val activityPackage = packages[page]
                        SessionDetailView(
                            activityPackage = activityPackage,
                            viewModel = viewModel,
                            onLogClick = {
                                selectedPackageIdForDate = activityPackage.id
                                selectedDurationMinutes = 0
                                if (activityPackage.isCourt) showDurationDialog = true else showDatePicker = true
                            },
                            onDeletePackageClick = { packageToDelete = activityPackage.id },
                            onArchivePackageClick = { packageToArchive = activityPackage.id },
                            onExtendPackageClick = { packageToExtend = activityPackage.id },
                            onDeleteLogClick = { logId -> logToDelete = logId }
                        )
                    }
                }
            }
        }
    }

    // Court duration dialog — 1h / 1.5h / 2h, then continues to the date picker
    if (showDurationDialog && selectedPackageIdForDate != null) {
        AlertDialog(
            onDismissRequest = { showDurationDialog = false },
            title = { Text("How long was the booking?") },
            text = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COURT_DURATIONS_MINUTES.forEach { minutes ->
                        FilterChip(
                            selected = selectedDurationMinutes == minutes,
                            onClick = { selectedDurationMinutes = minutes },
                            label = { Text(formatHours(minutes)) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedDurationMinutes > 0,
                    onClick = {
                        showDurationDialog = false
                        showDatePicker = true
                    }
                ) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { showDurationDialog = false }) { Text("Cancel") } }
        )
    }

    // Date Picker Dialog — opens with TODAY pre-selected
    if (showDatePicker && selectedPackageIdForDate != null) {
        // Created fresh each time the dialog opens (it leaves composition when closed), so it
        // always starts on today instead of remembering the previously logged date.
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = todayUtcMidnight())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { timestamp ->
                        viewModel.logSession(selectedPackageIdForDate!!, timestamp, selectedDurationMinutes)
                    }
                    showDatePicker = false
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Add Package Dialog
    if (showAddPackageDialog) {
        var newPackageName by remember { mutableStateOf("") }
        var newTotalSessions by remember { mutableStateOf("") }
        // Colour palette: (label, ARGB Long)
        val colorOptions = listOf(
            "Cyan"   to 0xFF00E5FF,
            "Purple" to 0xFFB026FF,
            "Green"  to 0xFF22C55E,
            "Orange" to 0xFFFF6B35,
            "Pink"   to 0xFFFF4081,
            "Yellow" to 0xFFFFD600,
            "Blue"   to 0xFF2979FF,
            "Red"    to 0xFFFF1744
        )
        var selectedColor by remember { mutableLongStateOf(0xFF00E5FF) }
        var isCourtPackage by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddPackageDialog = false },
            title = { Text("Create New Package") },
            text = {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isCourtPackage,
                            onClick = { isCourtPackage = false },
                            label = { Text("Sessions") }
                        )
                        FilterChip(
                            selected = isCourtPackage,
                            onClick = { isCourtPackage = true },
                            label = { Text("Court (hours)") }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isCourtPackage) {
                            SuggestionChip(onClick = { newPackageName = "Court"; newTotalSessions = "10" }, label = { Text("Court 10h") })
                        } else {
                            SuggestionChip(onClick = { newPackageName = "RSF"; newTotalSessions = "10" }, label = { Text("RSF") })
                            SuggestionChip(onClick = { newPackageName = "Shayan"; newTotalSessions = "7" }, label = { Text("Shayan") })
                        }
                    }
                    OutlinedTextField(
                        value = newPackageName,
                        onValueChange = { newPackageName = it },
                        label = { Text("Session Name (e.g. Yoga)") }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newTotalSessions,
                        onValueChange = { newTotalSessions = it },
                        label = { Text(if (isCourtPackage) "Total Hours (e.g. 10)" else "Total Session Count") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isCourtPackage) KeyboardType.Decimal else KeyboardType.Number
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Pick a colour", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    // 2-row colour grid
                    val chunked = colorOptions.chunked(4)
                    chunked.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (label, hex) ->
                                val isSelected = selectedColor == hex
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            width = if (isSelected) 3.dp else 0.dp,
                                            color = if (isSelected) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColor = hex },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Text("✓", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newPackageName.isNotBlank()) {
                        if (isCourtPackage) {
                            val minutes = hoursToMinutes(newTotalSessions)
                            if (minutes > 0) {
                                viewModel.addCourtPackage(newPackageName, minutes, selectedColor)
                                showAddPackageDialog = false
                            }
                        } else {
                            val count = newTotalSessions.toIntOrNull() ?: 0
                            if (count > 0) {
                                viewModel.addPackage(newPackageName, count, selectedColor)
                                showAddPackageDialog = false
                            }
                        }
                    }
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddPackageDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Delete Package Dialog
    if (packageToDelete != null) {
        AlertDialog(
            onDismissRequest = { packageToDelete = null },
            title = { Text("Delete Package?") },
            text = { Text("Are you sure you want to permanently delete this package and all of its session history?") },
            confirmButton = {
                TextButton(onClick = { viewModel.deletePackage(packageToDelete!!); packageToDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { packageToDelete = null }) { Text("Cancel") } }
        )
    }

    // Delete Log Dialog
    if (logToDelete != null) {
        AlertDialog(
            onDismissRequest = { logToDelete = null },
            title = { Text("Delete Session Entry?") },
            text = { Text("Are you sure you want to remove this logged session?") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteSession(logToDelete!!); logToDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { logToDelete = null }) { Text("Cancel") } }
        )
    }

    // Archive Package Dialog
    if (packageToArchive != null) {
        AlertDialog(
            onDismissRequest = { packageToArchive = null },
            title = { Text("Archive Package?") },
            text = { Text("This will hide the package from the active dashboard. You can view it later in an Archive section.") },
            confirmButton = {
                TextButton(onClick = { viewModel.archivePackage(packageToArchive!!); packageToArchive = null }) {
                    Text("Archive")
                }
            },
            dismissButton = { TextButton(onClick = { packageToArchive = null }) { Text("Cancel") } }
        )
    }

    // Extend Sessions Dialog
    if (packageToExtend != null) {
        val targetPkg = packages.find { it.id == packageToExtend }
        var extendCount by remember { mutableStateOf("7") }
        val isCourtTarget = targetPkg?.isCourt == true
        val currentTotal = targetPkg?.capacity ?: 0
        // Court packages are extended in hours (input) but stored in minutes
        val extraAmount = if (isCourtTarget) hoursToMinutes(extendCount) else (extendCount.toIntOrNull() ?: 0)
        val newTotal = currentTotal + extraAmount
        fun fmt(amount: Int) = if (isCourtTarget) formatHours(amount) else amount.toString()

        AlertDialog(
            onDismissRequest = { packageToExtend = null; extendCount = "" },
            title = { Text("Extend Sessions", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Add more ${if (isCourtTarget) "hours" else "sessions"} to ${targetPkg?.name ?: "this package"}:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // Quick presets
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        (if (isCourtTarget) listOf("5", "10", "15", "20") else listOf("5", "7", "10", "12")).forEach { preset ->
                            SuggestionChip(
                                onClick = { extendCount = preset },
                                label = { Text("+$preset") },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = if (extendCount == preset) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = extendCount,
                        onValueChange = {
                            extendCount = it.filter { c -> c.isDigit() || (isCourtTarget && c == '.') }
                        },
                        label = { Text(if (isCourtTarget) "Extra hours to add" else "Extra sessions to add") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isCourtTarget) KeyboardType.Decimal else KeyboardType.Number
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // Result preview
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Summary: ${fmt(currentTotal)} + ${fmt(extraAmount)} = ${fmt(newTotal)} ${if (isCourtTarget) "total" else "sessions total"}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (extraAmount > 0) {
                            viewModel.extendPackage(packageToExtend!!, extraAmount)
                            packageToExtend = null
                            extendCount = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Extend to ${fmt(newTotal)}", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { packageToExtend = null; extendCount = "" }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Today's date as midnight UTC, which is what Material's DatePicker uses for a selected day.
 * Built from the local calendar date so it never lands on the wrong day in non-UTC time zones.
 */
internal fun todayUtcMidnight(): Long {
    val local = Calendar.getInstance()
    return Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/** Dimmer green used for days logged under an earlier, archived package of the same name. */
internal val EARLIER_SESSION_COLOR = Color(0xFF22C55E).copy(alpha = 0.45f)

/** Set of (year, month, day) in local time for each log's date. */
internal fun List<SessionLog>.toDaySet(): Set<Triple<Int, Int, Int>> = map { log ->
    val cal = Calendar.getInstance()
    cal.timeInMillis = log.timestamp
    Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
}.toSet()

/** Parses hours typed by the user ("10", "7.5") into whole minutes; 0 if invalid. */
internal fun hoursToMinutes(text: String): Int =
    ((text.toDoubleOrNull() ?: 0.0) * 60).toInt().coerceAtLeast(0)

@Composable
fun SessionDetailView(
    activityPackage: ActivityPackage,
    viewModel: SessionViewModel,
    onLogClick: () -> Unit,
    onDeletePackageClick: () -> Unit,
    onArchivePackageClick: () -> Unit,
    onExtendPackageClick: () -> Unit,
    onDeleteLogClick: (Long) -> Unit
) {
    val logs by viewModel.getLogsForActivity(activityPackage.id).collectAsState(initial = emptyList())
    // Earlier archived packages with the same name, shown on the calendar only
    val earlierLogs by remember(activityPackage.id, activityPackage.name) {
        viewModel.getArchivedLogsForName(activityPackage.name, activityPackage.id)
    }.collectAsState(initial = emptyList())
    // Sessions count logs; court packages sum logged minutes
    val logCount = activityPackage.usedBy(logs)
    val capacity = activityPackage.capacity

    val progress = if (capacity > 0) {
        (logCount.toFloat() / capacity.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val remaining = (capacity - logCount).coerceAtLeast(0)
    val accentColor = Color(activityPackage.displayColorHex)

    // Toggle between List and Calendar view
    var showCalendarView by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        // Top Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Archive",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onArchivePackageClick() }
                        )
                        Text(
                            text = activityPackage.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "+ Extend",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = accentColor,
                                modifier = Modifier.clickable { onExtendPackageClick() }
                            )
                            Text(
                                text = "Delete",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable { onDeletePackageClick() }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Circular Progress Ring
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp)) {
                        CircularProgressIndicator(
                            progress = { 1f },
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            strokeWidth = 12.dp
                        )
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxSize(),
                            color = accentColor,
                            strokeWidth = 12.dp,
                            strokeCap = StrokeCap.Round
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = accentColor
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = activityPackage.formatAmount(logCount),
                                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = " / ${activityPackage.formatAmount(capacity)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            Text(
                                text = "${activityPackage.formatAmount(remaining)} remaining",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (remaining == 0 && capacity > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "All Completed! 🎉",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF22C55E)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    val isLightAccent = (0.299 * accentColor.red + 0.587 * accentColor.green + 0.114 * accentColor.blue) > 0.5
                    val buttonTextColor = if (isLightAccent) Color.Black else Color.White

                    Button(
                        onClick = onLogClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = buttonTextColor
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Text(
                            "+ Log Session",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = buttonTextColor
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onExtendPackageClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor)
                    ) {
                        Text(
                            "+ Extend Sessions",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor
                        )
                    }
                }
            }
        }

        // Session History Header with List/Calendar Toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Session History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Toggle Buttons: List | Calendar
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                ) {
                    ToggleTab(label = "☰ List", isSelected = !showCalendarView, accentColor = accentColor) {
                        showCalendarView = false
                    }
                    ToggleTab(label = "📅 Calendar", isSelected = showCalendarView, accentColor = accentColor) {
                        showCalendarView = true
                    }
                }
            }
        }

        // Content: List View or Calendar View
        if (showCalendarView) {
            item {
                SessionCalendarView(logs = logs, accentColor = accentColor, earlierLogs = earlierLogs)
            }
        } else {
            if (logs.isEmpty()) {
                item {
                    Text(
                        "No sessions logged yet.",
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(logs.sortedByDescending { it.timestamp }) { log ->
                    HistoryRow(log = log, onDelete = { onDeleteLogClick(log.id) })
                }
            }
        }
    }
}


@Composable
fun ToggleTab(label: String, isSelected: Boolean, accentColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clickable { onClick() }
            .background(
                color = if (isSelected) accentColor else Color.Transparent,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.5f),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}


@Composable
fun SessionCalendarView(logs: List<SessionLog>, accentColor: Color, earlierLogs: List<SessionLog> = emptyList()) {
    // Build a set of (year, month, day) for logged days
    val loggedDays = remember(logs) { logs.toDaySet() }
    // Days from earlier archived packages with the same name
    val earlierDays = remember(earlierLogs) { earlierLogs.toDaySet() }

    // Show the current month calendar; you can later add navigation
    val today = Calendar.getInstance()
    var displayYear by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(today.get(Calendar.MONTH)) }

    val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }.time
    )

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        // Month navigation
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = {
                if (displayMonth == 0) { displayMonth = 11; displayYear-- } else displayMonth--
            }) { Text("< Prev") }

            Text(
                text = monthName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            TextButton(onClick = {
                if (displayMonth == 11) { displayMonth = 0; displayYear++ } else displayMonth++
            }) { Text("Next >") }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Day of week headers
        val dayHeaders = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Calculate days in this month
        val firstDayOfMonth = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val startDayOfWeek = firstDayOfMonth.get(Calendar.DAY_OF_WEEK) - 1 // 0=Sun
        val daysInMonth = firstDayOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)

        val totalCells = startDayOfWeek + daysInMonth
        val weeks = (totalCells + 6) / 7

        val todayTriple = Triple(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH))

        for (week in 0 until weeks) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                for (dow in 0 until 7) {
                    val cellIndex = week * 7 + dow
                    val dayNum = cellIndex - startDayOfWeek + 1
                    val isValidDay = dayNum in 1..daysInMonth
                    val triple = Triple(displayYear, displayMonth, dayNum)
                    val isLogged = isValidDay && loggedDays.contains(triple)
                    val isEarlier = isValidDay && !isLogged && earlierDays.contains(triple)
                    val isToday = isValidDay && triple == todayTriple

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isValidDay) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isLogged -> Color(0xFF22C55E)
                                            isEarlier -> EARLIER_SESSION_COLOR
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isToday && !isLogged) Modifier.border(1.5.dp, accentColor, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = if (isLogged || isEarlier) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isLogged || isEarlier || isToday) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Legend
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(0xFF22C55E)))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Session logged", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (earlierDays.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(EARLIER_SESSION_COLOR))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Earlier package (archived)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun HistoryRow(log: SessionLog, onDelete: () -> Unit) {
    // Show both the full date AND the day of the week
    val dateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    val dayFormatter = SimpleDateFormat("EEEE", Locale.getDefault()) // e.g. "Monday"
    val date = Date(log.timestamp)
    val dateString = dateFormatter.format(date)
    val dayString = dayFormatter.format(date)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = dayString,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (log.durationMinutes > 0) "$dateString · ${formatHours(log.durationMinutes)}" else dateString,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = "✕",
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .clickable { onDelete() }
                .padding(8.dp),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun BottomNavBar(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onTabSelected(0) },
            icon = { Text("H") },
            label = { Text("Home") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF00E5FF),
                selectedTextColor = Color(0xFF00E5FF),
                indicatorColor = Color.Transparent
            )
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
            icon = { Text("R") },
            label = { Text("History") }
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onTabSelected(2) },
            icon = { Text("S") },
            label = { Text("Stats") }
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onTabSelected(3) },
            icon = { Text("P") },
            label = { Text("Profile") }
        )
    }
}
