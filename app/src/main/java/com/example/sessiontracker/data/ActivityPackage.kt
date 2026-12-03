package com.example.sessiontracker.data

data class ActivityPackage(
    val id: Long = 0,
    val name: String,
    val totalSessions: Int,
    val isArchived: Boolean = false,
    val colorHex: Long = 0xFF00E5FF // default cyan
) {
    val displayColorHex: Long
        get() = if (colorHex == 0L) 0xFF00E5FF else colorHex
}
