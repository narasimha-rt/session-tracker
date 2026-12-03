package com.example.sessiontracker.ui

import android.app.Application
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.AndroidViewModel
import com.example.sessiontracker.data.ActivityPackage
import com.example.sessiontracker.data.SessionLog
import com.example.sessiontracker.data.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class SessionViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SessionRepository(application)

    val allPackages: Flow<List<ActivityPackage>> = repository.allPackages
    val archivedPackages: Flow<List<ActivityPackage>> = repository.archivedPackages

    val recentActivity: Flow<List<Pair<SessionLog, ActivityPackage?>>> = 
        repository.allLogs.combine(repository.allPackages) { logs, packages ->
            logs.take(10).map { log ->
                Pair(log, packages.find { it.id == log.activityId })
            }
        }

    /** Logs from archived packages that share [name] (e.g. an earlier "Shayan" package). */
    fun getArchivedLogsForName(name: String, excludePackageId: Long): Flow<List<SessionLog>> =
        repository.archivedPackages.combine(repository.allLogs) { archived, logs ->
            val ids = archived
                .filter { it.id != excludePackageId && it.name.trim().equals(name.trim(), ignoreCase = true) }
                .map { it.id }
                .toSet()
            logs.filter { it.activityId in ids }
        }

    fun addPackage(name: String, totalSessions: Int, colorHex: Long) {
        repository.insertPackage(ActivityPackage(name = name, totalSessions = totalSessions, colorHex = colorHex))
    }

    /** Court-booking package sized in hours (stored as minutes). */
    fun addCourtPackage(name: String, totalMinutes: Int, colorHex: Long) {
        repository.insertPackage(
            ActivityPackage(name = name, totalSessions = 0, colorHex = colorHex, isCourt = true, totalMinutes = totalMinutes)
        )
    }

    fun logSession(activityId: Long, timestamp: Long = System.currentTimeMillis(), durationMinutes: Int = 0) {
        repository.insertSessionLog(
            SessionLog(activityId = activityId, timestamp = timestamp, durationMinutes = durationMinutes)
        )
    }

    fun deleteSession(logId: Long) {
        repository.deleteSessionLog(logId)
    }

    fun deletePackage(packageId: Long) {
        repository.deletePackage(packageId)
    }

    fun archivePackage(packageId: Long) {
        repository.archivePackage(packageId)
    }

    /** [amount] is in the package's unit: minutes for court packages, sessions otherwise. */
    fun extendPackage(packageId: Long, amount: Int) {
        repository.extendPackage(packageId, amount)
    }

    /** Writes a JSON backup to the given SAF uri. Returns null on success, else an error message. */
    suspend fun exportTo(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val json = repository.exportJson()
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(json.toByteArray(Charsets.UTF_8))
            } ?: return@withContext "Could not open file for writing"
            null
        } catch (e: Exception) {
            e.message ?: "Export failed"
        }
    }

    /** Replaces all data with the backup at the given uri. Returns null on success, else an error message. */
    suspend fun importFrom(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val json = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: return@withContext "Could not open file"
            repository.importJson(json)
            null
        } catch (e: Exception) {
            "Invalid backup file: ${e.message ?: "unknown error"}"
        }
    }

    fun getLogsForActivity(activityId: Long): Flow<List<SessionLog>> {
        return repository.getLogsForActivity(activityId)
    }

    fun getLogCountForActivity(activityId: Long): Flow<Int> {
        return repository.getLogCountForActivity(activityId)
    }
}
