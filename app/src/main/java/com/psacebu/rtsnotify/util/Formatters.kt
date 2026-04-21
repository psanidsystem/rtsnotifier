package com.psacebu.rtsnotify.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timestampFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy hh:mm a")

fun formatTimestamp(value: Long?): String {
    if (value == null) return "N/A"
    return Instant.ofEpochMilli(value)
        .atZone(ZoneId.systemDefault())
        .format(timestampFormatter)
}
