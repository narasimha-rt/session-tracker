package com.example.sessiontracker.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sessiontracker.data.ActivityPackage
import com.example.sessiontracker.data.SessionLog
import com.example.sessiontracker.data.formatHours
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ArchiveScreen(viewModel: SessionViewModel, innerPadding: PaddingValues) {
    val archivedPackages by viewModel.archivedPackages.collectAsState(initial = emptyList())
    var packageToDelete by remember { mutableStateOf<Long?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        Text(
            "Archived Sessions",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(20.dp)
        )

        if (archivedPackages.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No archived sessions.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                items(archivedPackages) { pkg ->
                    ArchivedPackageCard(
                        pkg = pkg,
                        viewModel = viewModel,
                        onDeleteClick = { packageToDelete = pkg.id }
                    )
                }
            }
        }
    }

    if (packageToDelete != null) {
        AlertDialog(
            onDismissRequest = { packageToDelete = null },
            title = { Text("Delete Archived Package?") },
            text = { Text("Are you sure you want to permanently delete this archived package and all its history?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePackage(packageToDelete!!)
                    packageToDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { packageToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ArchivedPackageCard(pkg: ActivityPackage, viewModel: SessionViewModel, onDeleteClick: () -> Unit) {
    val logs by viewModel.getLogsForActivity(pkg.id).collectAsState(initial = emptyList())
    var expanded by remember { mutableStateOf(false) }
    var showCalendarView by remember { mutableStateOf(false) }

    val accentColor = Color(pkg.displayColorHex)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = pkg.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (pkg.isCourt) {
                            "${pkg.formatAmount(pkg.usedBy(logs))} / ${pkg.formatAmount(pkg.capacity)} Played"
                        } else {
                            "${logs.size} / ${pkg.totalSessions} Sessions Completed"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .clickable { onDeleteClick() }
                            .padding(end = 16.dp)
                    )
                    Text(
                        text = if (expanded) "▲" else "▼",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Expanded: show history with List/Calendar toggle
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {

                    // Toggle row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "History",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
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

                    Spacer(modifier = Modifier.height(12.dp))

                    if (showCalendarView) {
                        // Reuse the same calendar view
                        HistoryCalendarView(logs = logs, accentColor = accentColor)
                    } else {
                        // List view with day name
                        if (logs.isEmpty()) {
                            Text(
                                "No sessions logged.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            logs.sortedByDescending { it.timestamp }.forEach { log ->
                                HistoryLogRow(log = log)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

/** Single log row showing day name + date (reused in both dashboard and archive) */
@Composable
fun HistoryLogRow(log: SessionLog) {
    val dateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    val dayFormatter = SimpleDateFormat("EEEE", Locale.getDefault()) // e.g. "Monday"
    val date = Date(log.timestamp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = dayFormatter.format(date),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = dateFormatter.format(date) +
                    if (log.durationMinutes > 0) " · ${formatHours(log.durationMinutes)}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Compact calendar for use inside the archive card */
@Composable
fun HistoryCalendarView(logs: List<SessionLog>, accentColor: Color) {
    val loggedDays = remember(logs) {
        logs.map { log ->
            val cal = Calendar.getInstance()
            cal.timeInMillis = log.timestamp
            Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }.toSet()
    }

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

    Column {
        // Month nav
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = {
                if (displayMonth == 0) { displayMonth = 11; displayYear-- } else displayMonth--
            }) { Text("< Prev", style = MaterialTheme.typography.bodySmall) }

            Text(
                text = monthName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            TextButton(onClick = {
                if (displayMonth == 11) { displayMonth = 0; displayYear++ } else displayMonth++
            }) { Text("Next >", style = MaterialTheme.typography.bodySmall) }
        }

        // Day headers
        val dayHeaders = listOf("S", "M", "T", "W", "T", "F", "S")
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

        Spacer(modifier = Modifier.height(4.dp))

        val firstDay = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val startDow = firstDay.get(Calendar.DAY_OF_WEEK) - 1
        val daysInMonth = firstDay.getActualMaximum(Calendar.DAY_OF_MONTH)
        val weeks = (startDow + daysInMonth + 6) / 7

        for (week in 0 until weeks) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                for (dow in 0 until 7) {
                    val cellIndex = week * 7 + dow
                    val dayNum = cellIndex - startDow + 1
                    val isValidDay = dayNum in 1..daysInMonth
                    val isLogged = isValidDay && loggedDays.contains(Triple(displayYear, displayMonth, dayNum))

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
                                    .background(if (isLogged) Color(0xFF22C55E) else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = if (isLogged) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isLogged) FontWeight.Bold else FontWeight.Normal,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF22C55E)))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                "Session logged",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun BackupScreen(viewModel: SessionViewModel, innerPadding: PaddingValues) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            toast(viewModel.exportTo(uri) ?: "Backup exported")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pendingImportUri = uri }

    Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(20.dp)) {
        Text("Backup & Restore", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Moving to a new phone? Export a backup file here, copy it to the new phone " +
                "(Drive, WhatsApp, email, USB…), then import it there.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                exportLauncher.launch("session-tracker-backup-$stamp.json")
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Export backup") }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Import backup") }
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text("Replace all data?") },
            text = { Text("Importing will replace all packages and sessions on this phone with the backup contents.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImportUri = null
                    scope.launch { toast(viewModel.importFrom(uri) ?: "Backup imported") }
                }) { Text("Import", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingImportUri = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun StatsScreen(viewModel: SessionViewModel, innerPadding: PaddingValues) {
    val allPackages by viewModel.allPackages.collectAsState(initial = emptyList())

    val totalActivePackages = allPackages.size
    val totalTargetSessions = allPackages.filter { !it.isCourt }.sumOf { it.totalSessions }
    val totalCourtMinutes = allPackages.filter { it.isCourt }.sumOf { it.totalMinutes }

    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        Text(
            "Your Stats",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(20.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Active Session Packages: $totalActivePackages", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Total Target Sessions: $totalTargetSessions", style = MaterialTheme.typography.titleMedium)
                if (totalCourtMinutes > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Total Court Hours: ${formatHours(totalCourtMinutes)}", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
