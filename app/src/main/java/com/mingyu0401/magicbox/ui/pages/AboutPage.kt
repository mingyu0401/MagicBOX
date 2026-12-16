package com.mingyu0401.magicbox.ui.pages

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.data.ConfigBackup
import com.mingyu0401.magicbox.data.LogExport
import com.mingyu0401.magicbox.ui.common.AppIcons
import com.mingyu0401.magicbox.ui.common.MagicBoxLogo
import com.mingyu0401.magicbox.ui.common.rememberAppVersionName
import com.mingyu0401.magicbox.ui.settings.SettingsCardRow
import com.mingyu0401.magicbox.ui.settings.SettingsDivider
import com.mingyu0401.magicbox.ui.settings.SettingsGroup
import com.mingyu0401.magicbox.ui.settings.SettingsPageSurface
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val GITHUB_REPOSITORY_URL = "https://github.com/mingyu0401/MagicBOX"
private const val ONEXTBOX_REPOSITORY_URL = "https://github.com/MiToverG422/ONextBox"
private const val COOLAPK_PROFILE_URL = "https://www.coolapk.com/u/3856524"

@Composable
fun AboutPage(bottomPadding: Dp, onConfigImported: () -> Unit = {}) {
    val context = LocalContext.current
    val version = rememberAppVersionName()
    val scope = rememberCoroutineScope()
    val logSuccess = stringResource(R.string.about_log_export_success)
    val logFailed = stringResource(R.string.about_log_export_failed)
    val configExportSuccess = stringResource(R.string.about_config_export_success)
    val configExportFailed = stringResource(R.string.about_config_export_failed)
    val configImportSuccess = stringResource(R.string.about_config_import_success)
    val configImportFailed = stringResource(R.string.about_config_import_failed)

    val logExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { LogExport.exportToUri(context, uri) } }
            val message = if (result.isSuccess) logSuccess else "$logFailed: ${result.exceptionOrNull()?.message.orEmpty()}"
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
    val configExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ConfigBackup.MIME_TYPE),
    ) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { ConfigBackup.exportToUri(context, uri) } }
            val message = if (result.isSuccess) configExportSuccess else "$configExportFailed: ${result.exceptionOrNull()?.message.orEmpty()}"
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
    val configImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { ConfigBackup.importFromUri(context, uri) } }
            if (result.isSuccess) {
                onConfigImported()
                Toast.makeText(context, configImportSuccess, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "$configImportFailed: ${result.exceptionOrNull()?.message.orEmpty()}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    SettingsPageSurface(
        title = stringResource(R.string.tab_about),
        bottomContentPadding = bottomPadding,
        modifier = Modifier.fillMaxSize(),
    ) {
        AboutAppCard(version)
        SettingsGroup {
            SettingsCardRow(
                title = stringResource(R.string.about_github),
                summary = stringResource(R.string.about_github_summary),
                showArrow = true,
                onClick = { openUrl(context, GITHUB_REPOSITORY_URL) },
                leadingContent = { AboutVectorIcon(AppIcons.GitRepositoryC17) },
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_author),
                summary = stringResource(R.string.about_author_value),
                showArrow = true,
                onClick = { openCoolapkProfile(context) },
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_license),
                summary = stringResource(R.string.about_license_value),
            )
        }
        SettingsGroup {
            SettingsCardRow(
                title = stringResource(R.string.about_log_export_title),
                summary = stringResource(R.string.about_log_export_summary),
                showArrow = true,
                onClick = { logExportLauncher.launch(LogExport.defaultFileName()) },
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_config_export_title),
                summary = stringResource(R.string.about_config_export_summary),
                showArrow = true,
                onClick = { configExportLauncher.launch(ConfigBackup.defaultFileName()) },
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_config_import_title),
                summary = stringResource(R.string.about_config_import_summary),
                showArrow = true,
                onClick = { configImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
        }
        SettingsGroup {
            SettingsCardRow(
                title = stringResource(R.string.about_ui_credit_title),
                summary = stringResource(R.string.about_ui_credit_summary),
                showArrow = true,
                onClick = { openUrl(context, ONEXTBOX_REPOSITORY_URL) },
                leadingContent = { AboutVectorIcon(AppIcons.AgreementsC17) },
            )
        }
    }
}

@Composable
private fun AboutAppCard(version: String) {
    SettingsGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AboutAppIcon()
            Spacer(Modifier.height(8.dp))
            MagicBoxLogo(
                color = COUITheme.colorScheme.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.about_version_format, version),
                style = COUITheme.textStyles.body2,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(6.dp))
            BuildTypeBadge()
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.about_app_description),
                style = COUITheme.textStyles.body1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AboutAppIcon() {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, context) {
        value = withContext(Dispatchers.IO) { loadAboutIcon(context) }
    }
    Box(
        modifier = Modifier
            .size(62.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(COUITheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = icon
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.size(54.dp),
            )
        }
    }
}

private fun loadAboutIcon(context: Context): ImageBitmap? = runCatching {
    val drawable = context.packageManager.getApplicationIcon(context.packageName)
    val size = (64f * context.resources.displayMetrics.density).toInt().coerceIn(128, 256)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    bitmap.asImageBitmap()
}.getOrNull()

@Composable
private fun BuildTypeBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(COUITheme.colorScheme.primary.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.about_build_type_release),
            style = COUITheme.textStyles.body1,
            color = COUITheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun AboutVectorIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = COUITheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp),
    )
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun openCoolapkProfile(context: Context) {
    val view = Intent(Intent.ACTION_VIEW, Uri.parse(COOLAPK_PROFILE_URL))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val inApp = Intent(view).setPackage("com.coolapk.market")
    if (runCatching { context.startActivity(inApp); true }.getOrDefault(false)) return
    runCatching { context.startActivity(view) }
}
