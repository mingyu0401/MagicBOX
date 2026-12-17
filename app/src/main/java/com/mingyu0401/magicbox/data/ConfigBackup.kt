package com.mingyu0401.magicbox.data

import android.content.Context
import android.net.Uri
import com.mingyu0401.magicbox.BuildConfig
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ConfigBackup {
    const val MIME_TYPE = "application/json"
    private const val BACKUP_VERSION = 1
    private const val MAX_BACKUP_BYTES = 262_144

    private val CONFIG_KEYS = listOf(
        ModulePrefs.KEY_KEEP_ADB,
        ModulePrefs.KEY_KEEP_ADB_ON,
        ModulePrefs.KEY_KEEP_WIRELESS,
        ModulePrefs.KEY_KEEP_RECENT,
        ModulePrefs.KEY_RETURN_TO_CURRENT,
        ModulePrefs.KEY_DOUBLE_TAP_LOCK,
        ModulePrefs.KEY_USB_DEFAULT_MODE,
    )

    fun defaultFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "MagicBOX_config_$timestamp.json"
    }

    fun exportToJson(context: Context): String {
        val prefs = ModulePrefs.preferences(context)
        val values = JSONObject()
        CONFIG_KEYS.forEach { key ->
            if (key == ModulePrefs.KEY_USB_DEFAULT_MODE) {
                values.put(key, JSONObject().put("type", "int").put("value", prefs.getInt(key, 0)))
            } else {
                values.put(key, JSONObject().put("type", "boolean").put("value", prefs.getBoolean(key, false)))
            }
        }
        return JSONObject()
            .put("version", BACKUP_VERSION)
            .put("packageName", context.packageName)
            .put("appVersionName", BuildConfig.VERSION_NAME)
            .put("appVersionCode", BuildConfig.VERSION_CODE)
            .put("exportedAt", System.currentTimeMillis())
            .put("values", values)
            .toString(2)
    }

    fun importFromJson(context: Context, jsonText: String): Int {
        require(jsonText.toByteArray(StandardCharsets.UTF_8).size <= MAX_BACKUP_BYTES) {
            "Config file is too large"
        }
        val root = JSONObject(jsonText)
        require(root.optInt("version", 0) == BACKUP_VERSION) { "Unsupported config version" }
        require(root.optString("packageName") == context.packageName) { "Config belongs to another app" }
        val values = root.optJSONObject("values") ?: error("Config contains no values")
        val prefs = ModulePrefs.preferences(context)
        val editor = prefs.edit()
        var applied = 0
        val keys = values.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key !in CONFIG_KEYS) continue
            val item = values.optJSONObject(key) ?: continue
            when (item.optString("type")) {
                "boolean" -> { editor.putBoolean(key, item.getBoolean("value")); applied++ }
                "int" -> { editor.putInt(key, item.getInt("value")); applied++ }
                "long" -> { editor.putLong(key, item.getLong("value")); applied++ }
                "string" -> { editor.putString(key, item.getString("value")); applied++ }
            }
        }
        require(applied > 0) { "Config contains no supported values" }
        editor.apply()
        ModulePrefs.sync()
        return applied
    }

    fun exportToUri(context: Context, uri: Uri) {
        val bytes = exportToJson(context).toByteArray(StandardCharsets.UTF_8)
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: error("Unable to open output file")
    }

    fun importFromUri(context: Context, uri: Uri): Int {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(bytes.size() + count <= MAX_BACKUP_BYTES) { "Config file is too large" }
                bytes.write(buffer, 0, count)
            }
            bytes.toString(StandardCharsets.UTF_8.name())
        } ?: error("Unable to open input file")
        return importFromJson(context, text)
    }
}
