package com.skriptforge.spikeyplayer.playback

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.Player

/**
 * Setzt die Wiedergabe automatisch fort, wenn eine Bluetooth-Audioverbindung zurückkommt,
 * nachdem die Wiedergabe durch das Trennen dieser Verbindung pausiert wurde.
 *
 * Ablauf:
 * 1. Bluetooth trennt, ExoPlayer pausiert ("audio becoming noisy").
 * 2. Dieser Handler merkt sich das und hält den Dienst im Vordergrund ([isWaitingForReconnect]),
 *    damit Android ihn nicht beendet und die Benachrichtigung sichtbar bleibt.
 * 3. Sobald wieder ein Bluetooth-Ausgabegerät verbunden ist, wird [Player.play] aufgerufen.
 *
 * Nach [MAX_WAIT_MS] ohne Wiederverbindung wird das Warten beendet ([onWaitTimeout]).
 * Drückt der Nutzer selbst Play oder Pause, wird das Warten ebenfalls beendet.
 */
class BluetoothAutoResume(
    context: Context,
    private val player: Player,
    private val onWaitTimeout: () -> Unit
) : Player.Listener {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    /** IDs der aktuell verbundenen Bluetooth-Ausgabegeräte. */
    private val connectedBluetoothOutputs = mutableSetOf<Int>()
    private var lastBluetoothRemovedAt = 0L

    var isWaitingForReconnect = false
        private set

    private val timeoutRunnable = Runnable {
        if (isWaitingForReconnect) {
            Log.d(TAG, "Keine Wiederverbindung innerhalb des Zeitfensters, Warten beendet")
            isWaitingForReconnect = false
            onWaitTimeout()
        }
    }

    private val resumeRunnable = Runnable {
        if (isWaitingForReconnect && connectedBluetoothOutputs.isNotEmpty()) {
            Log.d(TAG, "Bluetooth wieder verbunden, Wiedergabe wird fortgesetzt")
            // Erst abspielen, dann den Wartezustand verlassen: so bleibt der Dienst
            // durchgehend im Vordergrund und muss nicht aus dem Hintergrund neu gestartet werden.
            player.play()
            stopWaiting()
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            // Beim Registrieren wird dieser Callback einmal mit allen bereits verbundenen Geräten
            // aufgerufen. Das ist unkritisch, weil dann noch nicht gewartet wird.
            val newBluetooth = addedDevices.filter { it.isBluetoothOutput() && connectedBluetoothOutputs.add(it.id) }
            if (newBluetooth.isNotEmpty() && isWaitingForReconnect) {
                // Kurz warten, bis das System den Ton tatsächlich auf das Gerät umgeleitet hat
                handler.removeCallbacks(resumeRunnable)
                handler.postDelayed(resumeRunnable, RESUME_DELAY_MS)
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val removedBluetooth = removedDevices.filter { it.isBluetoothOutput() && connectedBluetoothOutputs.remove(it.id) }
            if (removedBluetooth.isNotEmpty()) {
                lastBluetoothRemovedAt = SystemClock.elapsedRealtime()
                if (connectedBluetoothOutputs.isEmpty()) handler.removeCallbacks(resumeRunnable)
            }
        }
    }

    fun start() {
        player.addListener(this)
        audioManager.registerAudioDeviceCallback(deviceCallback, handler)
    }

    fun release() {
        player.removeListener(this)
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        handler.removeCallbacksAndMessages(null)
        isWaitingForReconnect = false
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) {
            // "Noisy" kommt auch beim Abziehen eines Kabelkopfhörers. Nur reagieren, wenn gerade
            // Bluetooth verbunden war (das Entfernen kann kurz vor oder nach diesem Ereignis gemeldet werden).
            val bluetoothJustLost = connectedBluetoothOutputs.isNotEmpty() ||
                SystemClock.elapsedRealtime() - lastBluetoothRemovedAt < DISCONNECT_MATCH_WINDOW_MS
            if (bluetoothJustLost) startWaiting()
        } else {
            // Nutzer hat selbst Play/Pause gedrückt oder etwas Neues gestartet
            stopWaiting()
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) stopWaiting()
    }

    private fun startWaiting() {
        Log.d(TAG, "Bluetooth getrennt, pausiert und warte auf Wiederverbindung")
        isWaitingForReconnect = true
        handler.removeCallbacks(timeoutRunnable)
        handler.postDelayed(timeoutRunnable, MAX_WAIT_MS)
    }

    private fun stopWaiting() {
        isWaitingForReconnect = false
        handler.removeCallbacks(timeoutRunnable)
        handler.removeCallbacks(resumeRunnable)
    }

    @SuppressLint("InlinedApi") // Die BLE-Typen sind Konstanten; auf älteren Geräten kommen sie einfach nicht vor.
    private fun AudioDeviceInfo.isBluetoothOutput(): Boolean =
        isSink && type in BLUETOOTH_OUTPUT_TYPES

    companion object {
        private const val TAG = "BluetoothAutoResume"

        /** Wie lange nach dem Trennen auf eine Wiederverbindung gewartet wird. */
        const val MAX_WAIT_MS = 60 * 60 * 1000L

        /** Verzögerung nach dem Verbinden, bis der Ton sicher über Bluetooth läuft. */
        private const val RESUME_DELAY_MS = 1500L

        /** Zeitfenster, in dem "noisy" und das Entfernen des Bluetooth-Geräts zusammengehören. */
        private const val DISCONNECT_MATCH_WINDOW_MS = 3000L

        @SuppressLint("InlinedApi")
        private val BLUETOOTH_OUTPUT_TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST
        )
    }
}
