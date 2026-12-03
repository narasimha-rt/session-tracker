package com.example.sessiontracker.data

data class SessionLog(
    val id: Long = 0,
    val activityId: Long,
    val timestamp: Long,
    /** Length of the booking in minutes. 0 for ordinary (non-court) sessions. */
    val durationMinutes: Int = 0
)
