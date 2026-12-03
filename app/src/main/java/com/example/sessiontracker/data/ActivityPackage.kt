package com.example.sessiontracker.data

data class ActivityPackage(
    val id: Long = 0,
    val name: String,
    val totalSessions: Int,
    val isArchived: Boolean = false,
    val colorHex: Long = 0xFF00E5FF, // default cyan
    /** True for hour-based packages (e.g. court booking). Missing in old backups => false. */
    val isCourt: Boolean = false,
    /** Total purchased time in minutes. Only used when [isCourt] is true. */
    val totalMinutes: Int = 0
) {
    val displayColorHex: Long
        get() = if (colorHex == 0L) 0xFF00E5FF else colorHex

    /** Package size in its own unit: minutes for court packages, session count otherwise. */
    val capacity: Int
        get() = if (isCourt) totalMinutes else totalSessions

    /** Amount of the package consumed by [logs], in the same unit as [capacity]. */
    fun usedBy(logs: List<SessionLog>): Int =
        if (isCourt) logs.sumOf { it.durationMinutes } else logs.size

    /** Human readable amount in this package's unit, e.g. "10 / 20" or "6.5h". */
    fun formatAmount(amount: Int): String =
        if (isCourt) formatHours(amount) else amount.toString()
}

/** 60 -> "1h", 90 -> "1.5h", 600 -> "10h", 45 -> "0.75h". */
fun formatHours(minutes: Int): String {
    val hours = minutes / 60.0
    val text = if (minutes % 60 == 0) (minutes / 60).toString() else hours.toString().trimEnd('0').trimEnd('.')
    return "${text}h"
}

/** Allowed court booking lengths, in minutes. */
val COURT_DURATIONS_MINUTES = listOf(60, 90, 120)
