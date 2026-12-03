package com.example.sessiontracker.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class SessionRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("session_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    private val packages = MutableStateFlow<List<ActivityPackage>>(emptyList())
    private val logs = MutableStateFlow<List<SessionLog>>(emptyList())

    private var nextPackageId = 1L
    private var nextLogId = 1L

    init {
        loadData()
    }

    private fun loadData() {
        val packagesJson = prefs.getString("packages", "[]")
        val logsJson = prefs.getString("logs", "[]")

        val packageType = object : TypeToken<List<ActivityPackage>>() {}.type
        val logType = object : TypeToken<List<SessionLog>>() {}.type

        val loadedPackages: List<ActivityPackage> = gson.fromJson(packagesJson, packageType) ?: emptyList()
        val loadedLogs: List<SessionLog> = gson.fromJson(logsJson, logType) ?: emptyList()

        var needsSave = false
        val migratedPackages = loadedPackages.map { pkg ->
            if (pkg.colorHex == 0L) {
                needsSave = true
                pkg.copy(colorHex = 0xFF00E5FF)
            } else pkg
        }

        packages.value = migratedPackages
        logs.value = loadedLogs

        if (needsSave) {
            saveData()
        }

        nextPackageId = (loadedPackages.maxOfOrNull { it.id } ?: 0L) + 1
        nextLogId = (loadedLogs.maxOfOrNull { it.id } ?: 0L) + 1
    }

    private fun saveData() {
        prefs.edit()
            .putString("packages", gson.toJson(packages.value))
            .putString("logs", gson.toJson(logs.value))
            .apply()
    }

    val allPackages: Flow<List<ActivityPackage>> = packages.map { it.filter { pkg -> !pkg.isArchived } }
    val archivedPackages: Flow<List<ActivityPackage>> = packages.map { it.filter { pkg -> pkg.isArchived } }
    val allLogs: Flow<List<SessionLog>> = logs.map { it.sortedByDescending { log -> log.timestamp } }

    fun insertPackage(activityPackage: ActivityPackage) {
        val newPackage = activityPackage.copy(id = nextPackageId++)
        packages.value = packages.value + newPackage
        saveData()
    }

    fun insertSessionLog(sessionLog: SessionLog) {
        val newLog = sessionLog.copy(id = nextLogId++)
        logs.value = logs.value + newLog
        saveData()
    }

    fun deleteSessionLog(logId: Long) {
        logs.value = logs.value.filter { it.id != logId }
        saveData()
    }

    fun deletePackage(packageId: Long) {
        packages.value = packages.value.filter { it.id != packageId }
        logs.value = logs.value.filter { it.activityId != packageId }
        saveData()
    }

    fun archivePackage(packageId: Long) {
        packages.value = packages.value.map { if (it.id == packageId) it.copy(isArchived = true) else it }
        saveData()
    }

    /** [amount] is in the package's unit: minutes for court packages, sessions otherwise. */
    fun extendPackage(packageId: Long, amount: Int) {
        packages.value = packages.value.map {
            when {
                it.id != packageId -> it
                it.isCourt -> it.copy(totalMinutes = it.totalMinutes + amount)
                else -> it.copy(totalSessions = it.totalSessions + amount)
            }
        }
        saveData()
    }

    private data class BackupFile(
        val version: Int = 1,
        val packages: List<ActivityPackage> = emptyList(),
        val logs: List<SessionLog> = emptyList()
    )

    /** Serializes all packages (including archived) and logs to a JSON string. */
    fun exportJson(): String =
        gson.toJson(BackupFile(packages = packages.value, logs = logs.value))

    /**
     * Replaces ALL current data with the backup contents.
     * Throws if the JSON is not a valid backup; existing data is untouched in that case.
     */
    fun importJson(json: String) {
        val backup = gson.fromJson(json, BackupFile::class.java)
            ?: throw IllegalArgumentException("Empty backup file")
        // Gson bypasses Kotlin null-safety, so guard against missing fields.
        @Suppress("USELESS_ELVIS")
        val importedPackages = (backup.packages ?: throw IllegalArgumentException("Not a valid backup file"))
        @Suppress("USELESS_ELVIS")
        val importedLogs = backup.logs ?: emptyList()
        if (importedPackages.any { it.name == null }) throw IllegalArgumentException("Not a valid backup file")

        val packageIds = importedPackages.map { it.id }.toSet()
        val validLogs = importedLogs.filter { it.activityId in packageIds }

        packages.value = importedPackages
        logs.value = validLogs
        nextPackageId = (importedPackages.maxOfOrNull { it.id } ?: 0L) + 1
        nextLogId = (validLogs.maxOfOrNull { it.id } ?: 0L) + 1
        saveData()
    }

    fun getLogsForActivity(activityId: Long): Flow<List<SessionLog>> {
        return logs.map { list -> list.filter { it.activityId == activityId }.sortedByDescending { it.timestamp } }
    }

    fun getLogCountForActivity(activityId: Long): Flow<Int> {
        return logs.map { list -> list.count { it.activityId == activityId } }
    }
}
