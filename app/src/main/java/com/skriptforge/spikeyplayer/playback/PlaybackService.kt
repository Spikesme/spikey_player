package com.skriptforge.spikeyplayer.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.google.gson.Gson
import com.skriptforge.spikeyplayer.data.AudioEffectsRepository
import com.skriptforge.spikeyplayer.data.PlaybackStateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@UnstableApi
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var sleepTimerJob: Job? = null
    private var bluetoothAutoResume: BluetoothAutoResume? = null
    private var progressSaver: PlaybackProgressSaver? = null
    private var audioEffects: AudioEffectsController? = null

    companion object {
        private const val TAG = "PlaybackService"
        const val ACTION_SET_SLEEP_TIMER = "com.skriptforge.spikeyplayer.SET_SLEEP_TIMER"
        const val EXTRA_DURATION_MILLIS = "duration_millis"

        /** Setzt die Klang-Einstellungen (falls im Bundle) und liefert [AudioEffectsInfo] als Extras zurück. */
        const val ACTION_AUDIO_EFFECTS = "com.skriptforge.spikeyplayer.AUDIO_EFFECTS"
    }

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        // Vor der MediaSession-Benachrichtigung registriert, damit der Wartezustand schon gesetzt ist,
        // wenn Media3 nach der Bluetooth-Pause die Benachrichtigung aktualisiert.
        bluetoothAutoResume = BluetoothAutoResume(this, player) {
            // Zeitfenster abgelaufen: Dienst darf wieder in den Hintergrund, Benachrichtigung bleibt
            mediaSession?.let { onUpdateNotification(it, false) }
        }.also { it.start() }

        progressSaver = PlaybackProgressSaver(
            player,
            PlaybackStateRepository(applicationContext, Gson()),
            serviceScope
        ).also { it.start() }

        audioEffects = AudioEffectsController(this, AudioEffectsRepository(applicationContext).load())
            .also { it.attach(player.audioSessionId) }

        // Shuffle ohne Wiederholung endet nach einer zufälligen Runde; daher Repeat-All mit einschalten.
        // Hier im Service, damit es auch greift, wenn Shuffle über Autoradio oder Benachrichtigung kommt.
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffects?.attach(audioSessionId)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                if (shuffleModeEnabled && player.repeatMode == Player.REPEAT_MODE_OFF) {
                    player.repeatMode = Player.REPEAT_MODE_ALL
                }
            }
        })

        mediaSession = MediaSession.Builder(this, player)
            .apply { openAppIntent()?.let { setSessionActivity(it) } }
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(SessionCommand(ACTION_SET_SLEEP_TIMER, Bundle.EMPTY))
                        .add(SessionCommand(ACTION_AUDIO_EFFECTS, Bundle.EMPTY))
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == ACTION_SET_SLEEP_TIMER) {
                        val duration = args.getLong(EXTRA_DURATION_MILLIS, 0L)
                        startSleepTimer(duration)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    if (customCommand.customAction == ACTION_AUDIO_EFFECTS) {
                        val effects = audioEffects
                            ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_INVALID_STATE))
                        AudioEffectSettings.fromBundle(args)?.let { effects.update(it) }
                        return Futures.immediateFuture(
                            SessionResult(SessionResult.RESULT_SUCCESS, effects.info().toBundle())
                        )
                    }
                    return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
                }

                /**
                 * Wird aufgerufen, wenn z. B. über Bluetooth-Kopfhörer oder die Medientasten "Play"
                 * gedrückt wird, der Player aber (nach Beenden der App) keine Titel mehr hat.
                 * Dann wird die zuletzt gespielte Quelle (Playlist, Favoriten, ...) wiederhergestellt.
                 */
                override fun onPlaybackResumption(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                    val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                    serviceScope.launch {
                        val restored = try {
                            PlaybackRestorer(applicationContext).restore()
                        } catch (e: CancellationException) {
                            // Dienst wird beendet: Media3 nicht ewig auf das Ergebnis warten lassen
                            future.cancel(false)
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Wiederherstellung fehlgeschlagen", e)
                            null
                        }
                        if (restored == null || restored.mediaItems.isEmpty()) {
                            future.setException(IllegalStateException("Nichts zum Fortsetzen gespeichert"))
                        } else {
                            mediaSession.player.repeatMode = restored.repeatMode
                            mediaSession.player.shuffleModeEnabled = restored.shuffleModeEnabled
                            future.set(
                                MediaSession.MediaItemsWithStartPosition(
                                    restored.mediaItems,
                                    restored.startIndex,
                                    restored.positionMs
                                )
                            )
                        }
                    }
                    return future
                }
            })
            .build()
    }

    /**
     * Öffnet die App beim Antippen der Benachrichtigung. Der Launcher-Intent holt eine laufende
     * App nach vorne, statt eine zweite Instanz zu starten.
     */
    private fun openAppIntent(): PendingIntent? {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun startSleepTimer(durationMillis: Long) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (durationMillis <= 0) {
            Log.d(TAG, "Sleep timer cancelled")
            return
        }

        Log.d(TAG, "Sleep timer started for $durationMillis ms")
        sleepTimerJob = serviceScope.launch {
            delay(durationMillis)
            // Nur pausieren, nicht stoppen, damit die Position erhalten bleibt
            mediaSession?.player?.playWhenReady = false
            Log.d(TAG, "Sleep timer expired, playback paused")
            sleepTimerJob = null
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    /**
     * Media3 nimmt den Dienst bei jeder Pause aus dem Vordergrund. Nach einer Bluetooth-Trennung
     * bleibt er im Vordergrund, damit Android ihn nicht beendet, die Benachrichtigung sichtbar bleibt
     * und die Wiedergabe bei Wiederverbindung fortgesetzt werden kann.
     */
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val keepForeground = bluetoothAutoResume?.isWaitingForReconnect == true &&
            session.player.mediaItemCount > 0
        super.onUpdateNotification(session, startInForegroundRequired || keepForeground)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        progressSaver?.save()
        val player = mediaSession?.player
        if (player != null) {
            // Nur stoppen, wenn nichts geladen ist. Ein pausierter Player bleibt am Leben,
            // damit die Wiederaufnahme per Bluetooth/Medientasten funktioniert.
            if (player.playbackState == Player.STATE_IDLE || player.mediaItemCount == 0) {
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        // Vor player.release() speichern, solange Titel und Position noch abrufbar sind
        progressSaver?.release()
        progressSaver = null
        bluetoothAutoResume?.release()
        bluetoothAutoResume = null
        audioEffects?.release()
        audioEffects = null
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
