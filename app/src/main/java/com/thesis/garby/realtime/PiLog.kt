package com.thesis.garby.realtime

/**
 * The Pi's own log for the Logs page (owner, 2026-11-19: "if headless mode, could we move the
 * logs to the mobile app?"). The Pi writes the newest 200 lines to fixed slots,
 * `devices/<id>/logs/lines/0..199`, only while this phone renews a lease in `commands/logs`
 * (robot repository: `RasPi/cloud_control.py`, `LogPublisher`). Telemetry only.
 */
enum class LogLevel {
    Info, Warning, Error;

    companion object {
        fun fromWire(value: Any?): LogLevel = when (value) {
            "E" -> Error
            "W" -> Warning
            else -> Info
        }
    }
}

data class LogLine(val seq: Long, val level: LogLevel, val text: String)

enum class LogFilter(val label: String) {
    All("All"),
    Warnings("Warnings"),
    Errors("Errors");

    fun accepts(level: LogLevel): Boolean = when (this) {
        All -> true
        Warnings -> level != LogLevel.Info
        Errors -> level == LogLevel.Error
    }
}

/**
 * The slots, oldest first. They are a ring, so order comes from each line's sequence number.
 * The database may return integer-keyed children as a list (with gaps as nulls) or as a map.
 */
fun parseLogLines(value: Any?): List<LogLine> {
    val entries: Collection<*> = when (value) {
        is Map<*, *> -> value.values
        is List<*> -> value
        else -> return emptyList()
    }
    return entries.mapNotNull { entry ->
        val map = entry as? Map<*, *> ?: return@mapNotNull null
        val seq = (map["seq"] as? Number)?.toLong() ?: return@mapNotNull null
        val text = (map["text"] as? String)?.take(MAX_LOG_TEXT) ?: return@mapNotNull null
        LogLine(seq, LogLevel.fromWire(map["level"]), text)
    }.sortedBy { it.seq }
}

private const val MAX_LOG_TEXT = 240

/**
 * Clear on the Logs page (owner, 2026-11-19: "Add copy and clear logs"): this phone hides the
 * lines up to [seq] of the Pi run that started at [piStartedAtMs]. Nothing is written: the Pi
 * alone writes the slots, and its full log stays in `~/garby-logs`.
 */
data class LogClearMark(val piStartedAtMs: Long, val seq: Long)

/**
 * The lines after [mark]. Each Pi run numbers its lines from 1 again, so a mark from another
 * run ([piStartedAtMs] differs, when both are known), or one above every line received (the
 * run changed before the mirror said so), no longer hides anything.
 */
fun linesAfterClear(lines: List<LogLine>, mark: LogClearMark?, piStartedAtMs: Long): List<LogLine> {
    if (mark == null) return lines
    if (piStartedAtMs > 0L && mark.piStartedAtMs > 0L && piStartedAtMs != mark.piStartedAtMs) return lines
    val newest = lines.lastOrNull() ?: return lines
    if (newest.seq < mark.seq) return lines
    return lines.filter { it.seq > mark.seq }
}

/** The mark that hides everything received so far, or null when there is nothing to clear. */
fun clearMarkFor(lines: List<LogLine>, piStartedAtMs: Long): LogClearMark? =
    lines.lastOrNull()?.let { LogClearMark(piStartedAtMs, it.seq) }

/** Copy on the Logs page: the lines on screen, oldest first, one per line. */
fun logClipboardText(lines: List<LogLine>): String = lines.joinToString("\n") { it.text }
