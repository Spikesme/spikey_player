package com.skriptforge.spikeyplayer

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.skriptforge.spikeyplayer.playback.PlaybackService
import com.skriptforge.spikeyplayer.ui.MusicPlayerScreen
import com.skriptforge.spikeyplayer.ui.MusicViewModel
import com.skriptforge.spikeyplayer.ui.UpdateDialog
import com.skriptforge.spikeyplayer.ui.UpdateSettingsSection
import com.skriptforge.spikeyplayer.ui.theme.SpikeyPlayerTheme
import com.skriptforge.spikeyplayer.update.UpdateViewModel

class MainActivity : AppCompatActivity() {
    private val viewModel: MusicViewModel by viewModels()
    private val updateViewModel: UpdateViewModel by viewModels()
    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val audioPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private val requiredPermissions =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(audioPermission, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            arrayOf(audioPermission)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Höchstens 1x pro 24 h; Fehler (kein Netz, Rate-Limit) werden still ignoriert
        if (savedInstanceState == null) updateViewModel.autoCheckIfDue()

        setContent {
            SpikeyPlayerTheme {
                val songs by viewModel.songs.collectAsState()
                val playlists by viewModel.playlists.collectAsState()
                val currentSong by viewModel.currentSong.collectAsState()
                val playbackContext by viewModel.playbackContext.collectAsState()
                val isPlaying by viewModel.isPlaying.collectAsState()
                val favorites by viewModel.favorites.collectAsState()
                val shuffleMode by viewModel.shuffleModeEnabled.collectAsState()
                val repeatMode by viewModel.repeatMode.collectAsState()
                val playbackProgress by viewModel.playbackProgress.collectAsState()
                val currentLanguage by viewModel.currentLanguage.collectAsState()
                val isSleepTimerActive by viewModel.isSleepTimerActive.collectAsState()
                val sleepTimerRemaining by viewModel.sleepTimerRemaining.collectAsState()
                val radioStations by viewModel.radioStations.collectAsState()
                val radioFavorites by viewModel.radioFavorites.collectAsState()
                val radioCountries by viewModel.radioCountries.collectAsState()
                val radioTags by viewModel.radioTags.collectAsState()
                val selectedRadioCountry by viewModel.selectedRadioCountry.collectAsState()
                val selectedRadioTag by viewModel.selectedRadioTag.collectAsState()
                val updateDialogState by updateViewModel.dialogState.collectAsState()
                val autoUpdateCheck by updateViewModel.autoCheckEnabled.collectAsState()
                val manualUpdateStatus by updateViewModel.manualCheckStatus.collectAsState()
                val audioEffects by viewModel.audioEffects.collectAsState()
                val audioEffectsInfo by viewModel.audioEffectsInfo.collectAsState()

                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    // Die Musikbibliothek braucht nur die Audio-Berechtigung; eine abgelehnte
                    // Benachrichtigungs-Berechtigung darf das Laden nicht verhindern.
                    if (result[audioPermission] == true) {
                        viewModel.loadSongs()
                    }
                }

                LaunchedEffect(Unit) {
                    val missing = requiredPermissions.filter {
                        ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isNotEmpty()) {
                        launcher.launch(missing.toTypedArray())
                    }
                }

                MusicPlayerScreen(
                    songs = songs,
                    playlists = playlists,
                    currentSong = currentSong,
                    playbackContext = playbackContext,
                    isPlaying = isPlaying,
                    favorites = favorites,
                    shuffleMode = shuffleMode,
                    repeatMode = repeatMode,
                    onSongClick = { viewModel.playSong(it) },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onNext = { viewModel.next() },
                    onPrevious = { viewModel.previous() },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onToggleRepeat = { viewModel.toggleRepeat() },
                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                    onAddSongToPlaylist = { pid, sid -> viewModel.addSongToPlaylist(pid, sid) },
                    onRemoveSongFromPlaylist = { pid, sid -> viewModel.removeSongFromPlaylist(pid, sid) },
                    onPlayPlaylist = { playlist, song -> viewModel.playPlaylist(playlist, song) },
                    onPlayFavorites = { song -> viewModel.playFavorites(song) },
                    onPlayArtist = { artist, song -> viewModel.playArtist(artist, song) },
                    onPlayFolder = { folderPath -> viewModel.playFolder(folderPath) },
                    playbackProgress = playbackProgress,
                    onSeek = { viewModel.seekTo(it) },
                    currentLanguage = currentLanguage,
                    onSetLanguage = { viewModel.setLanguage(it) },
                    onDeletePlaylists = { viewModel.deletePlaylists(it) },
                    isSleepTimerActive = isSleepTimerActive,
                    sleepTimerRemaining = sleepTimerRemaining,
                    onSetSleepTimer = { h, m -> viewModel.setSleepTimer(h, m) },
                    onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                    radioStations = radioStations,
                    radioFavorites = radioFavorites,
                    radioCountries = radioCountries,
                    radioTags = radioTags,
                    selectedRadioCountry = selectedRadioCountry,
                    selectedRadioTag = selectedRadioTag,
                    onSearchRadio = { n, c, t -> viewModel.searchRadio(n, c, t) },
                    onPlayRadio = { viewModel.playRadio(it) },
                    onToggleRadioFavorite = { viewModel.toggleRadioFavorite(it) },
                    onSettingsClosed = { updateViewModel.clearManualCheckStatus() },
                    audioEffects = audioEffects,
                    audioEffectsInfo = audioEffectsInfo,
                    onSetAudioEffectsEnabled = { viewModel.setAudioEffectsEnabled(it) },
                    onSelectEqPreset = { viewModel.selectEqPreset(it) },
                    onSetEqBandLevel = { band, level -> viewModel.setEqBandLevel(band, level) },
                    onSetBassBoost = { viewModel.setBassBoostStrength(it) },
                    onSetVirtualizer = { viewModel.setVirtualizerStrength(it) },
                    onResetAudioEffects = { viewModel.resetAudioEffects() },
                    settingsExtraContent = {
                        UpdateSettingsSection(
                            autoCheckEnabled = autoUpdateCheck,
                            onAutoCheckChange = { updateViewModel.setAutoCheckEnabled(it) },
                            manualCheckStatus = manualUpdateStatus,
                            onCheckNow = { updateViewModel.checkNow() }
                        )
                    }
                )

                UpdateDialog(
                    state = updateDialogState,
                    onUpdate = { updateViewModel.startDownload() },
                    onLater = { updateViewModel.dismiss() },
                    onSkip = { updateViewModel.skipCurrentVersion() }
                )
            }
        }
    }

    @OptIn(UnstableApi::class) // PlaybackService ist als UnstableApi markiert
    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                viewModel.setPlayer(future.get())
            } catch (e: Exception) {
                Log.e("MainActivity", "MediaController konnte nicht verbunden werden", e)
            }
        }, MoreExecutors.directExecutor())
    }

    override fun onStop() {
        // Zustand sichern und Listener entfernen, bevor der Controller freigegeben wird
        viewModel.clearPlayer()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }
}
