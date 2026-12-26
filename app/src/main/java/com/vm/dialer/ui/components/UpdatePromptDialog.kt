package com.vm.dialer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vm.dialer.R
import com.vm.dialer.core.update.AppUpdater
import com.vm.dialer.core.update.UpdateInfo
import kotlinx.coroutines.launch

@Composable
fun UpdatePromptDialog(
    updateInfo: UpdateInfo,
    onRequestUnknownAppsPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val targetFile = remember(updateInfo) { AppUpdater.apkFileFor(context, updateInfo) }
    var isCached by remember(updateInfo) {
        mutableStateOf(AppUpdater.isApkCachedAndValid(context, targetFile, updateInfo.versionCode))
    }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(if (isCached) 100 else 0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var needsPermissionHint by remember { mutableStateOf(false) }

    fun proceedInstall() {
        if (!AppUpdater.canRequestPackageInstalls(context)) {
            AppUpdater.savePendingApk(context, targetFile.absolutePath, updateInfo.versionCode)
            needsPermissionHint = true
            // IMPORTANT: Do NOT dismiss this dialog when redirecting to Settings!
            onRequestUnknownAppsPermission()
            return
        }
        AppUpdater.clearPendingApk(context)
        AppUpdater.launchInstaller(context, targetFile)
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.update_available_title, updateInfo.versionName),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.update_available_msg, updateInfo.versionCode),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (updateInfo.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (downloading) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = stringResource(R.string.update_downloading, progress),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (needsPermissionHint) {
                    Text(
                        text = stringResource(R.string.update_permission_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !downloading,
                onClick = {
                    errorMsg = null
                    if (isCached || AppUpdater.isApkCachedAndValid(context, targetFile, updateInfo.versionCode)) {
                        isCached = true
                        proceedInstall()
                    } else {
                        downloading = true
                        progress = 0
                        scope.launch {
                            val result = AppUpdater.downloadApkAtomically(context, updateInfo) { pct ->
                                progress = pct
                            }
                            downloading = false
                            if (result.isSuccess) {
                                isCached = true
                                proceedInstall()
                            } else {
                                errorMsg = context.getString(R.string.update_download_failed)
                            }
                        }
                    }
                }
            ) {
                Text(
                    stringResource(
                        if (isCached) R.string.update_install_btn else R.string.update_download_btn
                    )
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !downloading, onClick = onDismiss) {
                Text(stringResource(R.string.update_later_btn))
            }
        }
    )
}
