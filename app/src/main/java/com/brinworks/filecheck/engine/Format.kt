package com.brinworks.filecheck.engine

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var v = bytes.toDouble() / 1024.0
    var i = 0
    while (v >= 1024.0 && i < units.size - 1) {
        v /= 1024.0
        i++
    }
    return if (v >= 100) String.format(Locale.US, "%.0f %s", v, units[i])
    else String.format(Locale.US, "%.1f %s", v, units[i])
}

fun formatDateTime(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(Date(ms))

fun formatDate(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(Date(ms))

fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val m = s / 60
    val sec = s % 60
    return if (m > 0) "${m}분 ${sec}초" else "${sec}초"
}

fun formatCount(n: Int): String = String.format(Locale.US, "%,d", n)

fun formatCount(n: Long): String = String.format(Locale.US, "%,d", n)
