package com.mingyu0401.magicbox.data

import android.content.Context
import android.net.Uri
import android.os.Build
import com.mingyu0401.magicbox.BuildConfig
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object LogExport {
    private const val MAX_LOG_CHARS = 1_500_000

    fun defaultFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "MagicBOX_log_$timestamp.txt"
    }

    fun buildLogText(context: Context): String = buildString {
        appendLine("MagicBOX 日志")
        appendLine("时间: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
        appendLine("应用: ${BuildConfig.APPLICATION_ID} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("设备: ${Build.BRAND} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine()
        appendLine("---- logcat ----")
        append(readLogcat())
    }.takeLast(MAX_LOG_CHARS)

    private fun readLogcat(): String {
        val commands = listOf(
            arrayOf("logcat", "-d", "-v", "threadtime", "-t", "2000"),
            arrayOf("su", "-c", "logcat -d -v threadtime -t 2000"),
        )
        for (command in commands) {
            val text = runCatching { runCommand(command) }.getOrNull()
            if (!text.isNullOrBlank()) return text
        }
        return "(未获取到日志)"
    }

    private fun runCommand(command: Array<String>): String {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroy()
        }
        return output
    }

    fun exportToUri(context: Context, uri: Uri) {
        val text = buildLogText(context)
        context.contentResolver.openOutputStream(uri)?.use {
            it.write(text.toByteArray(StandardCharsets.UTF_8))
        } ?: error("Unable to open output file")
    }
}
