package com.skriptforge.spikeyplayer.playback

import androidx.media3.common.Player
import com.skriptforge.spikeyplayer.data.PlaybackStateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Speichert aktuellen Titel, Position und Repeat/Shuffle direkt am Player des PlaybackService.
 *
 * Der Service lebt länger als die UI. Nur so landen auch Titelwechsel bei ausgeschaltetem Display
 * oder über das Autoradio im Speicher. Vorher speicherte nur das ViewModel, und das hängt nur am
 * Player, solange die Activity sichtbar ist. Nach einem Neustart des Dienstes erschien dann ein
 * veralteter Titel.
 *
 * Der Abspielkontext (Playlist, Favoriten, ...) und die Warteschlange werden weiterhin vom
 * ViewModel gespeichert, weil nur es weiß, aus welcher Quelle gespielt wird.
 */
class PlaybackProgressSaver(
    private val player: Player,
    private val repository: PlaybackStateRepository,
    /** Gehört dem Service und wird in dessen onDestroy abgebrochen. */
    private val scope: CoroutineScope
) : Player.Listener {

    private var periodicSaveJob: Job? = null

    fun start() {
        player.addListener(this)
        if (player.isPlaying) startPeriodicSave()
    }

    fun release() {
        save()
        player.removeListener(this)
        periodicSaveJob?.cancel()
        periodicSaveJob = null
    }

    /** Schreibt den aktuellen Stand; ohne geladenen Titel passiert nichts. */
    fun save() {
        val mediaId = player.currentMediaItem?.mediaId ?: return
        repository.saveProgress(mediaId, player.currentPosition, player.repeatMode, player.shuffleModeEnabled)
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_POSITION_DISCONTINUITY,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED
            )
        ) {
            save()
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            startPeriodicSave()
        } else {
            periodicSaveJob?.cancel()
            periodicSaveJob = null
        }
    }

    private fun startPeriodicSave() {
        if (periodicSaveJob?.isActive == true) return
        periodicSaveJob = scope.launch {
            while (isActive) {
                delay(SAVE_INTERVAL_MS)
                save()
            }
        }
    }

    private companion object {
        const val SAVE_INTERVAL_MS = 10_000L
    }
}
