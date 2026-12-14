package com.skriptforge.spikeyplayer.model

import com.google.gson.annotations.SerializedName

/**
 * Felder außer [uuid] und [name] sind nullable, weil Gson fehlende JSON-Felder als null setzt
 * und die Kotlin-Nullsicherheit dabei umgeht.
 */
data class RadioStation(
    @SerializedName("stationuuid") val uuid: String,
    @SerializedName("name") val name: String,
    @SerializedName("url_resolved") val url: String? = null,
    @SerializedName("favicon") val favicon: String? = null,
    @SerializedName("tags") val tags: String? = null,
    @SerializedName("country") val country: String? = null,
    @SerializedName("language") val language: String? = null,
    @SerializedName("votes") val votes: Int = 0,
    @SerializedName("codec") val codec: String? = null,
    @SerializedName("bitrate") val bitrate: Int = 0
)
