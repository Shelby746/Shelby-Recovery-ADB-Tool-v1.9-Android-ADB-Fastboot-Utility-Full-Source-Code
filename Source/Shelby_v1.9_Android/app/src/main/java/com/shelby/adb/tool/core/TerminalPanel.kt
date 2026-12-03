package com.shelby.adb.tool.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel { INFO, SUCCESS, WARN, ERROR, SKIP }

data class LogEntry(
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val device: String? = null,
    val mode: String? = null,
    val operation: String? = null,
    val partition: String? = null,
    val percentage: Double? = null,
    val bytesTransferred: Long? = null,
    val totalBytes: Long? = null
) {
    fun formatLine(): String {
        val sb = StringBuilder()
        sb.append('[').append(timestamp).append(']')
        sb.append('[').append(level.name).append(']')
        device?.let { sb.append('[').append(it).append(']') }
        mode?.let { sb.append('[').append(it).append(']') }
        operation?.let { sb.append('[').append(it).append(']') }
        partition?.let { sb.append('[').append(it).append(']') }
        percentage?.let { sb.append(String.format(Locale.US, "%.1f%%", it)) }
        if (bytesTransferred != null && totalBytes != null) {
            sb.append('(').append(bytesTransferred).append('/').append(totalBytes).append(" bytes)")
        }
        sb.append(' ').append(message)
        return sb.toString()
    }
}

/**
 * Central log sink. Everything the backends do lands here - no simulated progress anywhere.
 */
class TerminalPanel(private val maxEntries: Int = 2000) {

    private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val _entries = mutableListOf<LogEntry>()
    private val lock = Any()

    private var onEntry: ((LogEntry) -> Unit)? = null

    fun observe(listener: (LogEntry) -> Unit) {
        onEntry = listener
    }

    fun snapshot(): List<LogEntry> = synchronized(lock) { _entries.toList() }

    fun counts(): Map<String, Int> = synchronized(lock) {
        mapOf(
            "completed" to _entries.count { it.level == LogLevel.SUCCESS },
            "failed" to _entries.count { it.level == LogLevel.ERROR },
            "skipped" to _entries.count { it.level == LogLevel.SKIP }
        )
    }

    fun clear() = synchronized(lock) { _entries.clear() }

    fun log(
        message: String,
        level: LogLevel = LogLevel.INFO,
        device: String? = null,
        mode: String? = null,
        operation: String? = null,
        partition: String? = null,
        percentage: Double? = null,
        bytesTransferred: Long? = null,
        totalBytes: Long? = null
    ): LogEntry {
        val entry = LogEntry(
            timestamp = formatter.format(Date()),
            level = level,
            message = message,
            device = device,
            mode = mode,
            operation = operation,
            partition = partition,
            percentage = percentage,
            bytesTransferred = bytesTransferred,
            totalBytes = totalBytes
        )
        synchronized(lock) {
            _entries.add(entry)
            while (_entries.size > maxEntries) _entries.removeAt(0)
        }
        onEntry?.invoke(entry)
        return entry
    }

    fun info(message: String, device: String? = null, mode: String? = null) =
        log(message, LogLevel.INFO, device, mode)

    fun success(message: String, device: String? = null, mode: String? = null) =
        log(message, LogLevel.SUCCESS, device, mode)

    fun warn(message: String, device: String? = null, mode: String? = null) =
        log(message, LogLevel.WARN, device, mode)

    fun error(message: String, device: String? = null, mode: String? = null) =
        log(message, LogLevel.ERROR, device, mode)

    fun skip(message: String, device: String? = null, mode: String? = null) =
        log(message, LogLevel.SKIP, device, mode)

    fun exportText(): String = snapshot().joinToString("\n") { it.formatLine() }
}
