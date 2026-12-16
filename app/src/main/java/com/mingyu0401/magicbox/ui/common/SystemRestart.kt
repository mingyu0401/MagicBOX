package com.mingyu0401.magicbox.ui.common

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.data.ModulePrefs
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme

object SystemRestart {
    const val LAUNCHER = "com.hihonor.android.launcher"
    const val SYSTEMUI = "com.android.systemui"
    const val KEY_LAUNCHER = ModulePrefs.KEY_RESTART_LAUNCHER
    const val KEY_SYSTEMUI = ModulePrefs.KEY_RESTART_SYSTEMUI

    fun restart(context: Context, key: String, toastText: String) {
        val sent = ModulePrefs.requestRestart(key)
        val message = if (sent) toastText else context.getString(R.string.restart_unavailable)
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun SystemRestartButtons(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val launcherToast = stringResource(R.string.restart_launcher_toast)
    val systemUiToast = stringResource(R.string.restart_systemui_toast)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RestartChip(stringResource(R.string.restart_launcher)) {
            SystemRestart.restart(context, SystemRestart.KEY_LAUNCHER, launcherToast)
        }
        RestartChip(stringResource(R.string.restart_systemui)) {
            SystemRestart.restart(context, SystemRestart.KEY_SYSTEMUI, systemUiToast)
        }
    }
}

@Composable
private fun RestartChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(COUITheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        fontSize = 13.sp,
        color = COUITheme.colorScheme.onSurface,
    )
}
