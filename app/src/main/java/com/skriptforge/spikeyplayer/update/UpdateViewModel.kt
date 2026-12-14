package com.skriptforge.spikeyplayer.update

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skriptforge.spikeyplayer.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Was der Update-Dialog gerade zeigt. */
sealed interface UpdateDialogState {
    data object Hidden : UpdateDialogState
    data class Available(val info: UpdateInfo) : UpdateDialogState
    /** [progress] ist 0..1 oder null, solange die Größe unbekannt ist. */
    data class Downloading(val info: UpdateInfo, val progress: Float?) : UpdateDialogState
    data class DownloadFailed(val info: UpdateInfo) : UpdateDialogState
    data class ReadyToInstall(val info: UpdateInfo, val apk: File) : UpdateDialogState
}

/** Rückmeldung für die manuelle Prüfung in den Einstellungen. */
sealed interface ManualCheckStatus {
    data object Idle : ManualCheckStatus
    data object Checking : ManualCheckStatus
    data object UpToDate : ManualCheckStatus
    data class NoApk(val version: String) : ManualCheckStatus
    data object NetworkError : ManualCheckStatus
    data object RateLimited : ManualCheckStatus
    data object NotFound : ManualCheckStatus
    data object Failed : ManualCheckStatus
}

/**
 * Update-Prüfung über GitHub Releases. Eigenes ViewModel, damit MusicViewModel davon unberührt bleibt.
 * Die Installation selbst startet die UI, weil sie eine Activity braucht.
 */
class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = UpdatePreferences(application)
    private val checker = UpdateChecker()
    private val downloader = UpdateDownloader(application)

    private val _autoCheckEnabled = MutableStateFlow(prefs.autoCheckEnabled)
    val autoCheckEnabled = _autoCheckEnabled.asStateFlow()

    private val _dialogState = MutableStateFlow<UpdateDialogState>(UpdateDialogState.Hidden)
    val dialogState = _dialogState.asStateFlow()

    private val _manualCheckStatus = MutableStateFlow<ManualCheckStatus>(ManualCheckStatus.Idle)
    val manualCheckStatus = _manualCheckStatus.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    init {
        // APKs von bereits installierten Updates wegräumen
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { downloader.deleteApksNotNewerThan(BuildConfig.VERSION_NAME) }
        }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        prefs.autoCheckEnabled = enabled
        _autoCheckEnabled.value = enabled
    }

    /** Beim App-Start: höchstens 1x pro 24 h, Fehler werden still ignoriert. */
    fun autoCheckIfDue() {
        if (!prefs.autoCheckEnabled || !prefs.isAutoCheckDue()) return
        if (checkJob?.isActive == true || _dialogState.value != UpdateDialogState.Hidden) return
        checkJob = viewModelScope.launch {
            val result = checker.check()
            // Ohne Netz beim nächsten Start erneut versuchen; bei Antwort des Servers 24 h Ruhe
            if (result !is UpdateCheckResult.NetworkError) {
                prefs.lastCheckMillis = System.currentTimeMillis()
            }
            if (result is UpdateCheckResult.Available && !isSkipped(result.info.version) &&
                _dialogState.value == UpdateDialogState.Hidden
            ) {
                _dialogState.value = UpdateDialogState.Available(result.info)
            }
        }
    }

    /** "Jetzt nach Updates suchen": zeigt immer eine Rückmeldung und ignoriert übersprungene Versionen. */
    fun checkNow() {
        if (_manualCheckStatus.value == ManualCheckStatus.Checking) return
        checkJob?.cancel() // eine noch laufende automatische Prüfung ersetzen
        _manualCheckStatus.value = ManualCheckStatus.Checking
        checkJob = viewModelScope.launch {
            val result = checker.check()
            if (result !is UpdateCheckResult.NetworkError) {
                prefs.lastCheckMillis = System.currentTimeMillis()
            }
            _manualCheckStatus.value = when (result) {
                is UpdateCheckResult.Available -> {
                    if (_dialogState.value == UpdateDialogState.Hidden) {
                        _dialogState.value = UpdateDialogState.Available(result.info)
                    }
                    ManualCheckStatus.Idle
                }
                UpdateCheckResult.UpToDate -> ManualCheckStatus.UpToDate
                is UpdateCheckResult.NoApk -> ManualCheckStatus.NoApk(result.version)
                UpdateCheckResult.NetworkError -> ManualCheckStatus.NetworkError
                is UpdateCheckResult.HttpError -> when (result.code) {
                    403, 429 -> ManualCheckStatus.RateLimited
                    404 -> ManualCheckStatus.NotFound
                    else -> ManualCheckStatus.Failed
                }
                UpdateCheckResult.InvalidResponse -> ManualCheckStatus.Failed
            }
        }
    }

    /** Rückmeldung zurücksetzen, z. B. wenn die Einstellungen geschlossen werden. */
    fun clearManualCheckStatus() {
        if (_manualCheckStatus.value != ManualCheckStatus.Checking) {
            _manualCheckStatus.value = ManualCheckStatus.Idle
        }
    }

    fun startDownload() {
        val info = when (val state = _dialogState.value) {
            is UpdateDialogState.Available -> state.info
            is UpdateDialogState.DownloadFailed -> state.info
            else -> return
        }
        downloadJob?.cancel()
        _dialogState.value = UpdateDialogState.Downloading(info, null)
        downloadJob = viewModelScope.launch {
            val existing = withContext(Dispatchers.IO) { runCatching { downloader.existingDownload(info) }.getOrNull() }
            val apk = existing ?: runCatching {
                downloader.download(info) { progress ->
                    _dialogState.value = UpdateDialogState.Downloading(info, progress)
                }
            }.getOrElse { e ->
                if (e is CancellationException) throw e
                null
            }
            _dialogState.value =
                if (apk != null) UpdateDialogState.ReadyToInstall(info, apk)
                else UpdateDialogState.DownloadFailed(info)
        }
    }

    /** "Später" bzw. "Abbrechen": Dialog schließen, laufenden Download abbrechen. */
    fun dismiss() {
        downloadJob?.cancel()
        downloadJob = null
        _dialogState.value = UpdateDialogState.Hidden
    }

    fun skipCurrentVersion() {
        val info = when (val state = _dialogState.value) {
            is UpdateDialogState.Available -> state.info
            is UpdateDialogState.DownloadFailed -> state.info
            else -> null
        }
        info?.let { prefs.skippedVersion = it.version }
        dismiss()
    }

    private fun isSkipped(version: String): Boolean =
        prefs.skippedVersion?.let { VersionComparator.compare(it, version) == 0 } == true
}
