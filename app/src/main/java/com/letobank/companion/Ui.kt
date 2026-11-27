package com.letobank.companion

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatTimestamp(value: Long): String {
    if (value <= 0L) return "never"
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(value))
}

fun formatClock(value: Long): String {
    if (value <= 0L) return "never"
    return SimpleDateFormat("HH:mm", Locale.US).format(Date(value))
}
