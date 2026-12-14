package com.skriptforge.spikeyplayer.model

import com.google.gson.annotations.SerializedName

/**
 * Antwort von https://api.github.com/repos/{owner}/{repo}/releases/latest (nur die benötigten Felder).
 * Liegt unter model.**, damit die Keep-Regel in proguard-rules.pro die Klasse vor R8 schützt.
 * Alle Felder sind nullable, weil Gson Kotlin-Defaults und Null-Checks umgeht.
 */
data class GitHubRelease(
    @SerializedName("tag_name") val tagName: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("draft") val draft: Boolean? = null,
    @SerializedName("prerelease") val prerelease: Boolean? = null,
    @SerializedName("assets") val assets: List<GitHubAsset>? = null
)

data class GitHubAsset(
    @SerializedName("name") val name: String? = null,
    @SerializedName("browser_download_url") val downloadUrl: String? = null,
    @SerializedName("size") val size: Long? = null
)
