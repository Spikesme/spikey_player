package com.skriptforge.spikeyplayer.playback

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.skriptforge.spikeyplayer.model.RadioStation
import com.skriptforge.spikeyplayer.model.Song

const val RADIO_ARTIST = "Web Radio"

fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(contentUri)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()
    )
    .build()

fun List<Song>.toMediaItems(): List<MediaItem> = map { it.toMediaItem() }

private fun RadioStation.faviconUri(): Uri? =
    favicon?.takeIf { it.isNotBlank() }?.toUri()

fun RadioStation.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(uuid)
    .setUri(url)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(name)
            .setArtist(RADIO_ARTIST)
            .setAlbumTitle(country)
            .setArtworkUri(faviconUri())
            .build()
    )
    .build()

/** Darstellung eines Senders als [Song] für den Mini-Player. */
fun RadioStation.toSong(): Song = Song(
    id = Song.RADIO_ID,
    title = name,
    artist = RADIO_ARTIST,
    album = country ?: "",
    duration = 0,
    contentUri = url?.toUri() ?: Uri.EMPTY,
    albumArtUri = faviconUri() ?: Uri.EMPTY,
    path = ""
)
