package com.skriptforge.spikeyplayer.ui

import android.app.Application
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import com.google.gson.Gson
import com.skriptforge.spikeyplayer.data.AudioEffectsRepository
import com.skriptforge.spikeyplayer.data.PlaybackStateRepository
import com.skriptforge.spikeyplayer.data.PlaylistRepository
import com.skriptforge.spikeyplayer.data.SettingsRepository
import com.skriptforge.spikeyplayer.data.SongRepository
import com.skriptforge.spikeyplayer.data.radio.RadioCountry
import com.skriptforge.spikeyplayer.data.radio.RadioRepository
import com.skriptforge.spikeyplayer.data.radio.RadioTag
import com.skriptforge.spikeyplayer.model.PlaybackContext
import com.skriptforge.spikeyplayer.model.Playlist
import com.skriptforge.spikeyplayer.model.RadioStation
import com.skriptforge.spikeyplayer.model.Song
import com.skriptforge.spikeyplayer.model.folderPath
import com.skriptforge.spikeyplayer.playback.AudioEffectSettings
import com.skriptforge.spikeyplayer.playback.AudioEffectsInfo
import com.skriptforge.spikeyplayer.playback.EqPreset
import com.skriptforge.spikeyplayer.playback.PlaybackService
import com.skriptforge.spikeyplayer.playback.QueueResolver
import com.skriptforge.spikeyplayer.playback.RADIO_ARTIST
import com.skriptforge.spikeyplayer.playback.toMediaItem
import com.skriptforge.spikeyplayer.playback.toMediaItems
import com.skriptforge.spikeyplayer.playback.toSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val gson = Gson()
    private val settingsRepository = SettingsRepository()
    private val playlistRepository = PlaylistRepository(application, gson)
    private val songRepository = SongRepository(application, gson)
    private val radioRepository = RadioRepository(application)
    private val playbackStateRepository = PlaybackStateRepository(application, gson)
    private val audioEffectsRepository = AudioEffectsRepository(application)

    val currentLanguage = settingsRepository.currentLanguage
    val songs = songRepository.songs
    val playlists = playlistRepository.playlists
    val favorites = songRepository.favorites
    val radioFavorites = radioRepository.favorites

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong = _currentSong.asStateFlow()

    /** Woraus gerade abgespielt wird (Playlist, Favoriten, alle Titel, ...). Überlebt App-Neustarts. */
    private val _playbackContext = MutableStateFlow(playbackStateRepository.loadContext())
    val playbackContext = _playbackContext.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode = _repeatMode.asStateFlow()

    private val _shuffleModeEnabled = MutableStateFlow(false)
    val shuffleModeEnabled = _shuffleModeEnabled.asStateFlow()

    private val _sleepTimerRemaining = MutableStateFlow(0L)
    val sleepTimerRemaining = _sleepTimerRemaining.asStateFlow()

    private val _isSleepTimerActive = MutableStateFlow(false)
    val isSleepTimerActive = _isSleepTimerActive.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    val playbackProgress = _playbackProgress.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration = _duration.asStateFlow()

    private val _audioEffects = MutableStateFlow(audioEffectsRepository.load())
    val audioEffects = _audioEffects.asStateFlow()

    /** Was das Gerät an Klangeffekten kann; null, solange der Service nicht geantwortet hat. */
    private val _audioEffectsInfo = MutableStateFlow<AudioEffectsInfo?>(null)
    val audioEffectsInfo = _audioEffectsInfo.asStateFlow()

    private val _radioStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val radioStations = _radioStations.asStateFlow()

    private val _radioCountries = MutableStateFlow<List<RadioCountry>>(emptyList())
    val radioCountries = _radioCountries.asStateFlow()

    private val _radioTags = MutableStateFlow<List<RadioTag>>(emptyList())
    val radioTags = _radioTags.asStateFlow()

    private val _selectedRadioCountry = MutableStateFlow(radioRepository.getLastCountry())
    val selectedRadioCountry = _selectedRadioCountry.asStateFlow()

    private val _selectedRadioTag = MutableStateFlow(radioRepository.getLastTag())
    val selectedRadioTag = _selectedRadioTag.asStateFlow()

    private var player: Player? = null
    private var lastRadioStation: RadioStation? = playbackStateRepository.loadRadioStation()
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepTimerEndMillis = 0L
    private var radioSearchJob: Job? = null
    private var audioEffectsSaveJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) startProgressUpdate() else stopProgressUpdate()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncCurrentSong()
            updateProgress()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            // Radio-Streams liefern Titel oft erst nach dem Start; Titel ohne Bibliothekseintrag ebenso
            syncCurrentSong()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncCurrentSong()
            updateProgress()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            // "Shuffle an → Repeat-All" regelt der PlaybackService, auch ohne geöffnete App
            _shuffleModeEnabled.value = shuffleModeEnabled
        }
    }

    init {
        loadSongs()
        loadRadioMetadata()
        restoreSleepTimer()
    }

    // ---------------------------------------------------------------------------------------------
    // Player-Anbindung
    // ---------------------------------------------------------------------------------------------

    fun setPlayer(newPlayer: Player) {
        if (player === newPlayer) return
        clearPlayer()

        player = newPlayer
        newPlayer.addListener(playerListener)
        updateStateFromPlayer(newPlayer)

        if (newPlayer.mediaItemCount == 0) {
            restoreLastPlayed(newPlayer)
        }

        if (newPlayer.isPlaying) startProgressUpdate() else updateProgress()

        if (_isSleepTimerActive.value) {
            sendSleepTimerToService(sleepTimerEndMillis - System.currentTimeMillis())
        }

        requestAudioEffectsInfo()
    }

    /**
     * Vor dem Freigeben des MediaControllers aufrufen (Activity.onStop). Gespeichert wird hier
     * nichts mehr: das erledigt [com.skriptforge.spikeyplayer.playback.PlaybackProgressSaver]
     * im Service, auch während die UI nicht verbunden ist.
     */
    fun clearPlayer() {
        flushAudioEffects()
        val p = player ?: return
        stopProgressUpdate()
        p.removeListener(playerListener)
        player = null
    }

    private fun updateStateFromPlayer(p: Player) {
        _isPlaying.value = p.isPlaying
        _repeatMode.value = p.repeatMode
        _shuffleModeEnabled.value = p.shuffleModeEnabled
        syncCurrentSong()
    }

    private fun syncCurrentSong() {
        val p = player ?: return
        val mediaId = p.currentMediaItem?.mediaId
        if (mediaId == null) {
            _currentSong.value = null
            return
        }

        val songId = mediaId.toLongOrNull()
        if (songId != null) {
            // Titel, die (noch) nicht in der Bibliothek sind, aus den Player-Metadaten anzeigen,
            // statt den Mini-Player auszublenden oder einen alten Titel stehen zu lassen
            _currentSong.value = songs.value.find { it.id == songId } ?: songFromPlayer(p, songId)
            return
        }

        // Webradio: gespeicherten Sender bevorzugen, sonst aus den Metadaten des Players bauen
        val savedStation = lastRadioStation
        _currentSong.value = if (savedStation != null && savedStation.uuid == mediaId) {
            savedStation.toSong()
        } else {
            songFromPlayer(p, Song.RADIO_ID)
        }
    }

    private fun songFromPlayer(p: Player, id: Long): Song {
        val metadata = p.mediaMetadata
        return Song(
            id = id,
            title = metadata.title?.toString() ?: "Unknown",
            artist = metadata.artist?.toString() ?: if (id == Song.RADIO_ID) RADIO_ARTIST else "Unknown",
            album = metadata.albumTitle?.toString() ?: "",
            duration = p.duration.coerceAtLeast(0L),
            contentUri = p.currentMediaItem?.localConfiguration?.uri ?: Uri.EMPTY,
            albumArtUri = metadata.artworkUri ?: Uri.EMPTY,
            path = ""
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Speichern und Wiederherstellen
    // ---------------------------------------------------------------------------------------------

    /**
     * Baut die Warteschlange aus der zuletzt gespielten Quelle wieder auf (Playlist, Favoriten,
     * Künstler, Ordner, alle Titel oder Radio), nicht aus der kompletten Bibliothek.
     */
    private fun restoreLastPlayed(p: Player) {
        val saved = playbackStateRepository.load()

        p.repeatMode = saved.repeatMode
        p.shuffleModeEnabled = saved.shuffleModeEnabled
        _repeatMode.value = saved.repeatMode
        _shuffleModeEnabled.value = saved.shuffleModeEnabled

        val restored = QueueResolver.resolve(saved, songs.value, favorites.value, playlists.value) ?: return

        p.setMediaItems(restored.mediaItems, restored.startIndex, restored.positionMs)
        p.prepare()
        _playbackContext.value = restored.context

        // UI sofort synchronisieren, noch bevor der Player Ereignisse liefert
        if (restored.context.type == PlaybackContext.Type.RADIO) {
            _currentSong.value = saved.radioStation?.toSong()
        } else {
            val startId = restored.mediaItems[restored.startIndex].mediaId.toLongOrNull()
            val song = songs.value.find { it.id == startId }
            _currentSong.value = song
            setProgress(restored.positionMs, song?.duration ?: 0L)
        }
    }

    fun loadSongs() {
        viewModelScope.launch {
            songRepository.loadSongs()
            player?.let { p ->
                if (p.mediaItemCount == 0) restoreLastPlayed(p) else syncCurrentSong()
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Wiedergabe starten
    // ---------------------------------------------------------------------------------------------

    fun playSong(song: Song) {
        playCollection(songs.value, song, PlaybackContext.ALL)
    }

    fun playPlaylist(playlist: Playlist, startSong: Song? = null) {
        val ids = playlist.songIds.toSet()
        playCollection(songs.value.filter { it.id in ids }, startSong, PlaybackContext.playlist(playlist))
    }

    fun playFavorites(startSong: Song? = null) {
        val favoriteIds = favorites.value
        playCollection(songs.value.filter { it.id in favoriteIds }, startSong, PlaybackContext.FAVORITES)
    }

    fun playArtist(artist: String, startSong: Song? = null) {
        playCollection(songs.value.filter { it.artist == artist }, startSong, PlaybackContext.artist(artist))
    }

    fun playFolder(folderPath: String, startSong: Song? = null) {
        playCollection(songs.value.filter { it.folderPath == folderPath }, startSong, PlaybackContext.folder(folderPath))
    }

    private fun playCollection(collection: List<Song>, startSong: Song?, context: PlaybackContext) {
        val p = player ?: return
        if (collection.isEmpty()) return

        val startIndex = startSong
            ?.let { s -> collection.indexOfFirst { it.id == s.id } }
            ?.coerceAtLeast(0)
            ?: 0

        p.setMediaItems(collection.toMediaItems(), startIndex, 0L)
        p.prepare()
        p.play()

        _playbackContext.value = context
        playbackStateRepository.saveQueue(context, collection.map { it.id })
    }

    fun playRadio(station: RadioStation) {
        val p = player ?: return
        p.setMediaItem(station.toMediaItem())
        p.prepare()
        p.play()

        _currentSong.value = station.toSong()
        _playbackContext.value = PlaybackContext.radio(station)
        lastRadioStation = station
        playbackStateRepository.saveRadio(station)
    }

    // ---------------------------------------------------------------------------------------------
    // Steuerung
    // ---------------------------------------------------------------------------------------------

    fun togglePlayPause() {
        player?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun next() {
        player?.seekToNext()
    }

    fun previous() {
        player?.seekToPrevious()
    }

    fun seekTo(position: Float) {
        val p = player ?: return
        val dur = p.duration
        if (dur > 0) {
            p.seekTo((position * dur).toLong())
            updateProgress()
        }
    }

    fun toggleShuffle() {
        player?.let {
            val enable = !it.shuffleModeEnabled
            it.shuffleModeEnabled = enable
            if (enable) it.repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    fun toggleRepeat() {
        player?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Fortschritt
    // ---------------------------------------------------------------------------------------------

    private fun startProgressUpdate() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                updateProgress()
                delay(1000)
            }
        }
    }

    private fun stopProgressUpdate() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun updateProgress() {
        val p = player ?: return
        setProgress(p.currentPosition, p.duration.coerceAtLeast(0L))
    }

    private fun setProgress(position: Long, duration: Long) {
        _currentPosition.value = position
        _duration.value = duration
        _playbackProgress.value = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    }

    // ---------------------------------------------------------------------------------------------
    // Playlists und Favoriten (halten die laufende Warteschlange synchron)
    // ---------------------------------------------------------------------------------------------

    fun createPlaylist(name: String) {
        playlistRepository.createPlaylist(name)
    }

    fun deletePlaylists(playlistIds: Set<String>) {
        playlistRepository.deletePlaylists(playlistIds)
    }

    fun addSongToPlaylist(playlistId: String, songId: Long) {
        playlistRepository.addSongToPlaylist(playlistId, songId)
        if (isPlayingFrom(PlaybackContext.Type.PLAYLIST, playlistId)) appendToQueue(songId)
    }

    fun removeSongFromPlaylist(playlistId: String, songId: Long) {
        playlistRepository.removeSongFromPlaylist(playlistId, songId)
        if (isPlayingFrom(PlaybackContext.Type.PLAYLIST, playlistId)) removeFromQueue(songId)
    }

    fun toggleFavorite(songId: Long) {
        val wasFavorite = songId in favorites.value
        songRepository.toggleFavorite(songId)
        if (_playbackContext.value?.type == PlaybackContext.Type.FAVORITES) {
            if (wasFavorite) removeFromQueue(songId) else appendToQueue(songId)
        }
    }

    private fun isPlayingFrom(type: PlaybackContext.Type, id: String): Boolean {
        val context = _playbackContext.value ?: return false
        return context.type == type && context.id == id
    }

    private fun indexOfMediaId(p: Player, mediaId: String): Int {
        for (i in 0 until p.mediaItemCount) {
            if (p.getMediaItemAt(i).mediaId == mediaId) return i
        }
        return -1
    }

    private fun appendToQueue(songId: Long) {
        val p = player ?: return
        if (indexOfMediaId(p, songId.toString()) >= 0) return
        val song = songs.value.find { it.id == songId } ?: return
        p.addMediaItem(song.toMediaItem())
        persistQueue(p)
    }

    private fun removeFromQueue(songId: Long) {
        val p = player ?: return
        val index = indexOfMediaId(p, songId.toString())
        if (index < 0) return
        p.removeMediaItem(index)
        persistQueue(p)
    }

    private fun persistQueue(p: Player) {
        val context = _playbackContext.value ?: return
        val ids = (0 until p.mediaItemCount).mapNotNull { p.getMediaItemAt(it).mediaId.toLongOrNull() }
        playbackStateRepository.saveQueue(context, ids)
    }

    // ---------------------------------------------------------------------------------------------
    // Sleep-Timer (läuft im Service weiter; Endzeitpunkt wird persistiert)
    // ---------------------------------------------------------------------------------------------

    fun setSleepTimer(hours: Int, minutes: Int) {
        val totalMillis = (hours * 3600L + minutes * 60L) * 1000L
        if (totalMillis <= 0) {
            cancelSleepTimer()
            return
        }
        startSleepTimer(System.currentTimeMillis() + totalMillis)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        finishSleepTimer()
        sendSleepTimerToService(0L)
    }

    private fun restoreSleepTimer() {
        val end = playbackStateRepository.getSleepTimerEnd()
        if (end > System.currentTimeMillis()) {
            startSleepTimer(end)
        } else if (end != 0L) {
            playbackStateRepository.saveSleepTimerEnd(0L)
        }
    }

    private fun startSleepTimer(endMillis: Long) {
        sleepTimerEndMillis = endMillis
        playbackStateRepository.saveSleepTimerEnd(endMillis)
        _isSleepTimerActive.value = true
        sendSleepTimerToService(endMillis - System.currentTimeMillis())

        sleepTimerJob?.cancel()
        sleepTimerJob = viewModelScope.launch {
            while (true) {
                val remaining = endMillis - System.currentTimeMillis()
                if (remaining <= 0) break
                _sleepTimerRemaining.value = remaining
                delay(1000)
            }
            player?.pause()
            finishSleepTimer()
        }
    }

    private fun finishSleepTimer() {
        sleepTimerJob = null
        sleepTimerEndMillis = 0L
        _isSleepTimerActive.value = false
        _sleepTimerRemaining.value = 0L
        playbackStateRepository.saveSleepTimerEnd(0L)
    }

    @OptIn(UnstableApi::class) // PlaybackService ist als UnstableApi markiert
    private fun sendSleepTimerToService(durationMillis: Long) {
        val controller = player as? MediaController ?: return
        controller.sendCustomCommand(
            SessionCommand(PlaybackService.ACTION_SET_SLEEP_TIMER, Bundle.EMPTY),
            Bundle().apply { putLong(PlaybackService.EXTRA_DURATION_MILLIS, durationMillis.coerceAtLeast(0L)) }
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Klang (Equalizer, Bass Boost, Virtualizer). Die Effekte laufen im Service; hier liegen nur die
    // Einstellungen. Jede Änderung geht sofort an den Service, gespeichert wird verzögert, damit
    // beim Ziehen eines Sliders nicht bei jedem Schritt geschrieben wird.
    // ---------------------------------------------------------------------------------------------

    fun setAudioEffectsEnabled(enabled: Boolean) {
        updateAudioEffects { it.copy(enabled = enabled) }
    }

    fun selectEqPreset(preset: EqPreset) {
        updateAudioEffects { it.copy(enabled = true, presetId = preset.id, bandLevels = presetLevels(preset)) }
    }

    /** @param level Pegel in Millibel; wird auf ganze dB gerundet. */
    fun setEqBandLevel(band: Int, level: Int) {
        val info = _audioEffectsInfo.value ?: return
        if (band !in info.bandFrequenciesHz.indices) return
        val rounded = (Math.round(level / 100f) * 100).coerceIn(info.minBandLevel, info.maxBandLevel)
        updateAudioEffects { current ->
            val levels = normalizedLevels(current.bandLevels, info.bandFrequenciesHz.size).toMutableList()
            if (levels[band] == rounded) return@updateAudioEffects current
            levels[band] = rounded
            current.copy(enabled = true, presetId = null, bandLevels = levels)
        }
    }

    fun setBassBoostStrength(strength: Int) {
        updateAudioEffects {
            it.copy(enabled = true, bassBoostStrength = strength.coerceIn(0, AudioEffectSettings.MAX_STRENGTH))
        }
    }

    fun setVirtualizerStrength(strength: Int) {
        updateAudioEffects {
            it.copy(enabled = true, virtualizerStrength = strength.coerceIn(0, AudioEffectSettings.MAX_STRENGTH))
        }
    }

    /** Alles neutral; der Hauptschalter bleibt, wie er ist. */
    fun resetAudioEffects() {
        updateAudioEffects {
            it.copy(
                presetId = EqPreset.FLAT.id,
                bandLevels = presetLevels(EqPreset.FLAT),
                bassBoostStrength = 0,
                virtualizerStrength = 0
            )
        }
    }

    private fun updateAudioEffects(transform: (AudioEffectSettings) -> AudioEffectSettings) {
        val old = _audioEffects.value
        val new = transform(old)
        if (new == old) return
        _audioEffects.value = new
        sendAudioEffectsToService(new)

        audioEffectsSaveJob?.cancel()
        audioEffectsSaveJob = viewModelScope.launch {
            delay(AUDIO_EFFECTS_SAVE_DELAY_MS)
            audioEffectsRepository.save(_audioEffects.value)
            audioEffectsSaveJob = null
        }
    }

    /** Ausstehendes Speichern sofort erledigen (UI geht in den Hintergrund). */
    private fun flushAudioEffects() {
        if (audioEffectsSaveJob == null) return
        audioEffectsSaveJob?.cancel()
        audioEffectsSaveJob = null
        audioEffectsRepository.save(_audioEffects.value)
    }

    private fun presetLevels(preset: EqPreset): List<Int> {
        val info = _audioEffectsInfo.value ?: return emptyList()
        return preset.levelsFor(info.bandFrequenciesHz, info.minBandLevel, info.maxBandLevel)
    }

    private fun normalizedLevels(levels: List<Int>, bandCount: Int): List<Int> =
        List(bandCount) { levels.getOrElse(it) { 0 } }

    /** Fragt beim Service ab, was das Gerät kann, und passt gespeicherte Bandwerte daran an. */
    @OptIn(UnstableApi::class) // PlaybackService ist als UnstableApi markiert
    private fun requestAudioEffectsInfo() {
        val controller = player as? MediaController ?: return
        val future = controller.sendCustomCommand(
            SessionCommand(PlaybackService.ACTION_AUDIO_EFFECTS, Bundle.EMPTY),
            Bundle.EMPTY
        )
        future.addListener({
            val result = runCatching { future.get() }.getOrNull() ?: return@addListener
            val info = AudioEffectsInfo.fromBundle(result.extras) ?: return@addListener
            _audioEffectsInfo.value = info
            reconcileBandLevels(info)
        }, ContextCompat.getMainExecutor(getApplication()))
    }

    /**
     * Gespeicherte Bandwerte passen nicht zum Gerät (erster Start, andere Bandanzahl)? Dann das
     * Preset neu berechnen bzw. eigene Werte auf die Bandanzahl kürzen/auffüllen.
     */
    private fun reconcileBandLevels(info: AudioEffectsInfo) {
        val bandCount = info.bandFrequenciesHz.size
        val current = _audioEffects.value
        val preset = EqPreset.fromId(current.presetId)
        val expected = when {
            preset != null -> preset.levelsFor(info.bandFrequenciesHz, info.minBandLevel, info.maxBandLevel)
            else -> normalizedLevels(current.bandLevels, bandCount)
                .map { it.coerceIn(info.minBandLevel, info.maxBandLevel) }
        }
        if (expected != current.bandLevels) {
            updateAudioEffects { it.copy(bandLevels = expected) }
        }
    }

    @OptIn(UnstableApi::class) // PlaybackService ist als UnstableApi markiert
    private fun sendAudioEffectsToService(settings: AudioEffectSettings) {
        val controller = player as? MediaController ?: return
        controller.sendCustomCommand(
            SessionCommand(PlaybackService.ACTION_AUDIO_EFFECTS, Bundle.EMPTY),
            settings.toBundle()
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Radio
    // ---------------------------------------------------------------------------------------------

    private fun loadRadioMetadata() {
        viewModelScope.launch {
            // Erste Suche mit den gespeicherten Filtern, unabhängig davon, ob die Filterlisten laden
            searchRadio(null, _selectedRadioCountry.value, _selectedRadioTag.value, debounce = false)
            try {
                _radioCountries.value = radioRepository.getCountries()
                _radioTags.value = radioRepository.getTags()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Radio-Filter konnten nicht geladen werden", e)
            }
        }
    }

    /**
     * Sucht Radiosender. Eine laufende Suche wird abgebrochen, damit eine langsame ältere Antwort
     * nicht das Ergebnis einer neueren Eingabe überschreibt. Beim Tippen wird kurz gewartet,
     * damit nicht für jeden Buchstaben eine Anfrage rausgeht.
     */
    fun searchRadio(
        name: String? = null,
        country: String? = null,
        tag: String? = null,
        debounce: Boolean = true
    ) {
        _selectedRadioCountry.value = country
        _selectedRadioTag.value = tag
        radioRepository.saveFilters(country, tag)

        radioSearchJob?.cancel()
        radioSearchJob = viewModelScope.launch {
            if (debounce) delay(RADIO_SEARCH_DEBOUNCE_MS)
            try {
                _radioStations.value = radioRepository.searchStations(name?.takeIf { it.isNotBlank() }, country, tag)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Radiosuche fehlgeschlagen", e)
            }
        }
    }

    fun toggleRadioFavorite(station: RadioStation) {
        radioRepository.toggleFavorite(station)
    }

    // ---------------------------------------------------------------------------------------------
    // Einstellungen
    // ---------------------------------------------------------------------------------------------

    fun setLanguage(languageCode: String) {
        settingsRepository.setLanguage(languageCode)
    }

    private companion object {
        const val TAG = "MusicViewModel"
        const val RADIO_SEARCH_DEBOUNCE_MS = 300L
        const val AUDIO_EFFECTS_SAVE_DELAY_MS = 500L
    }
}
