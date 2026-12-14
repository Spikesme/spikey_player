package com.skriptforge.spikeyplayer.ui

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.skriptforge.spikeyplayer.BuildConfig
import com.skriptforge.spikeyplayer.R
import com.skriptforge.spikeyplayer.update.ApkInstaller
import com.skriptforge.spikeyplayer.update.ManualCheckStatus
import com.skriptforge.spikeyplayer.update.UpdateDialogState
import kotlin.math.roundToInt

/**
 * Dialog für ein gefundenes Update: Hinweise → Download mit Fortschritt → Installation.
 * Fehlt die Erlaubnis "Unbekannte Apps installieren", wird sie erst erklärt und dann in den
 * Systemeinstellungen angefragt; nach der Rückkehr wird die Installation erneut angestoßen.
 */
@Composable
fun UpdateDialog(
    state: UpdateDialogState,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    onSkip: () -> Unit
) {
    when (state) {
        UpdateDialogState.Hidden -> Unit
        is UpdateDialogState.Available -> AlertDialog(
            onDismissRequest = onLater,
            icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null) },
            title = { Text(stringResource(R.string.update_available_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.update_available_version, state.info.version, BuildConfig.VERSION_NAME))
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = state.info.releaseNotes.ifBlank { stringResource(R.string.update_no_release_notes) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.LightGray
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onSkip) { Text(stringResource(R.string.update_button_skip)) }
                }
            },
            confirmButton = { TextButton(onClick = onUpdate) { Text(stringResource(R.string.update_button_update)) } },
            dismissButton = { TextButton(onClick = onLater) { Text(stringResource(R.string.update_button_later)) } }
        )
        is UpdateDialogState.Downloading -> AlertDialog(
            // Versehentliches Wegtippen soll den Download nicht abbrechen
            onDismissRequest = {},
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(stringResource(R.string.update_downloading_title, state.info.version)) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val progress = state.progress
                    if (progress == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("${(progress * 100).roundToInt()} %", color = Color.Gray)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onLater) { Text(stringResource(R.string.cancel_button)) } }
        )
        is UpdateDialogState.DownloadFailed -> AlertDialog(
            onDismissRequest = onLater,
            title = { Text(stringResource(R.string.update_available_title)) },
            text = { Text(stringResource(R.string.update_download_failed)) },
            confirmButton = { TextButton(onClick = onUpdate) { Text(stringResource(R.string.update_button_retry)) } },
            dismissButton = { TextButton(onClick = onLater) { Text(stringResource(R.string.update_button_later)) } }
        )
        is UpdateDialogState.ReadyToInstall -> InstallDialog(state, onLater)
    }
}

@Composable
private fun InstallDialog(state: UpdateDialogState.ReadyToInstall, onClose: () -> Unit) {
    val context = LocalContext.current
    var needsPermission by remember(state.apk) { mutableStateOf(false) }
    // Einmal automatisch starten, auch über Drehen hinweg nicht doppelt
    var autoStarted by rememberSaveable(state.apk.path) { mutableStateOf(false) }
    val installFailedText = stringResource(R.string.update_install_failed)

    fun startInstall() {
        if (!ApkInstaller.canInstall(context)) {
            needsPermission = true
            return
        }
        needsPermission = false
        try {
            context.startActivity(ApkInstaller.installIntent(context, state.apk))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, installFailedText, Toast.LENGTH_LONG).show()
        } catch (_: IllegalArgumentException) {
            // FileProvider kennt den Pfad nicht
            Toast.makeText(context, installFailedText, Toast.LENGTH_LONG).show()
        }
    }

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // Das Ergebnis ist immer CANCELED; maßgeblich ist, ob die Erlaubnis jetzt erteilt ist
        if (ApkInstaller.canInstall(context)) startInstall()
    }

    LaunchedEffect(state.apk) {
        if (!autoStarted) {
            autoStarted = true
            startInstall()
        }
    }

    if (needsPermission) {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text(stringResource(R.string.update_permission_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.update_permission_message))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        settingsLauncher.launch(ApkInstaller.unknownSourcesSettingsIntent(context))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, installFailedText, Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.update_button_open_settings)) }
            },
            dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel_button)) } }
        )
    } else {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text(stringResource(R.string.update_ready_title, state.info.version)) },
            text = { Text(stringResource(R.string.update_ready_message)) },
            confirmButton = { TextButton(onClick = { startInstall() }) { Text(stringResource(R.string.update_button_install)) } },
            dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.update_button_later)) } }
        )
    }
}

/** Abschnitt im Einstellungsdialog: Version, automatische/manuelle Update-Prüfung, Datenschutz. */
@Composable
fun UpdateSettingsSection(
    autoCheckEnabled: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
    manualCheckStatus: ManualCheckStatus,
    onCheckNow: () -> Unit
) {
    var showPrivacyDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_section_updates), style = MaterialTheme.typography.titleMedium, color = Color.Gray)
        Spacer(modifier = Modifier.height(4.dp))
        Text(stringResource(R.string.settings_app_version, BuildConfig.VERSION_NAME), color = Color.White)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onAutoCheckChange(!autoCheckEnabled) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.settings_auto_update),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Switch(checked = autoCheckEnabled, onCheckedChange = onAutoCheckChange)
        }

        val checking = manualCheckStatus == ManualCheckStatus.Checking
        OutlinedButton(onClick = onCheckNow, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
            if (checking) {
                CircularProgressIndicator(modifier = Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(R.string.settings_check_now))
        }
        manualCheckStatus.messageOrNull()?.let { message ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = if (manualCheckStatus == ManualCheckStatus.UpToDate) Color.Gray else MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showPrivacyDialog = true }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.settings_privacy), color = Color.White, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
        }
    }

    if (showPrivacyDialog) {
        PrivacyDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@Composable
private fun ManualCheckStatus.messageOrNull(): String? = when (this) {
    ManualCheckStatus.Idle, ManualCheckStatus.Checking -> null
    ManualCheckStatus.UpToDate -> stringResource(R.string.update_check_up_to_date)
    is ManualCheckStatus.NoApk -> stringResource(R.string.update_check_no_apk, version)
    ManualCheckStatus.NetworkError -> stringResource(R.string.update_check_error_network)
    ManualCheckStatus.RateLimited -> stringResource(R.string.update_check_error_rate_limit)
    ManualCheckStatus.NotFound -> stringResource(R.string.update_check_error_not_found)
    ManualCheckStatus.Failed -> stringResource(R.string.update_check_error)
}

@Composable
fun PrivacyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.privacy_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.privacy_text), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close_button)) } }
    )
}
