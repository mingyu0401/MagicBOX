package com.mingyu0401.magicbox.lsp

data class LspLoadedTarget(
    val processName: String,
    val uid: Int,
    val current: Boolean,
    val loadedVersionCode: Long,
    val reloadFailed: Boolean = false,
)

data class LspFrameworkSnapshot(
    val apiVersion: Int,
    val frameworkVersionText: String?,
    val scopes: Set<String>?,
    val runningTargets: List<LspLoadedTarget>?,
)

internal fun formatLspFrameworkVersion(
    name: String,
    version: String,
    versionCode: Long?,
    api: Int,
): String {
    val title = listOf(name.trim().ifBlank { "LSPosed" }, version.trim())
        .filter(String::isNotBlank).joinToString(" ")
    val build = versionCode?.takeIf { it > 0 }?.let { " ($it)" }.orEmpty()
    return "$title$build / API $api"
}
