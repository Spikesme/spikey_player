package com.skriptforge.spikeyplayer.update

import com.google.gson.Gson
import com.skriptforge.spikeyplayer.BuildConfig
import com.skriptforge.spikeyplayer.model.GitHubRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

const val GITHUB_OWNER = "Spikesme"
const val GITHUB_REPO = "spikey_player"

/** Eine veröffentlichte Version mit herunterladbarer APK. */
data class UpdateInfo(
    val version: String,
    val releaseNotes: String,
    val apkName: String,
    val apkUrl: String,
    /** Größe laut GitHub in Bytes, 0 wenn unbekannt. */
    val apkSize: Long
)

/** Ergebnis einer Update-Prüfung. Fehler werden als Wert geliefert, nie geworfen. */
sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    /** Neuere Version vorhanden, aber im Release liegt keine APK. */
    data class NoApk(val version: String) : UpdateCheckResult
    /** HTTP-Fehler, z. B. 403/429 beim Rate-Limit oder 404 bei falschem Repo. */
    data class HttpError(val code: Int) : UpdateCheckResult
    data object NetworkError : UpdateCheckResult
    data object InvalidResponse : UpdateCheckResult
}

class UpdateChecker(private val gson: Gson = Gson()) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun check(currentVersion: String = BuildConfig.VERSION_NAME): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SpikeyPlayer/$currentVersion")
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext UpdateCheckResult.HttpError(response.code)
                    val release = gson.fromJson(response.body.string(), GitHubRelease::class.java)
                    evaluate(release, currentVersion)
                }
            } catch (_: IOException) {
                UpdateCheckResult.NetworkError
            } catch (_: RuntimeException) {
                // JsonSyntaxException u. ä.: kaputte oder unerwartete Antwort
                UpdateCheckResult.InvalidResponse
            }
        }

    private fun evaluate(release: GitHubRelease?, currentVersion: String): UpdateCheckResult {
        val tag = release?.tagName?.takeIf { it.isNotBlank() } ?: return UpdateCheckResult.InvalidResponse
        val version = VersionComparator.normalize(tag)
        if (VersionComparator.compare(version, currentVersion) <= 0) return UpdateCheckResult.UpToDate

        val apk = release.assets.orEmpty().firstOrNull {
            it.name?.endsWith(".apk", ignoreCase = true) == true && !it.downloadUrl.isNullOrBlank()
        } ?: return UpdateCheckResult.NoApk(version)

        return UpdateCheckResult.Available(
            UpdateInfo(
                version = version,
                releaseNotes = release.body.orEmpty().trim(),
                apkName = apk.name!!,
                apkUrl = apk.downloadUrl!!,
                apkSize = apk.size ?: 0L
            )
        )
    }
}

/** Semantischer Versionsvergleich für Tags wie "v1.3", "1.3" oder "1.10.2". */
object VersionComparator {

    /** Entfernt ein führendes "v"/"V" und Leerzeichen: "v1.3" → "1.3". */
    fun normalize(version: String): String = version.trim().removePrefix("v").removePrefix("V")

    /**
     * Vergleicht Teil für Teil numerisch, fehlende Teile zählen als 0 ("1.3" == "1.3.0").
     * Anhänge wie "-beta" werden ignoriert, nur die führenden Ziffern eines Teils zählen.
     * Ergebnis < 0, wenn [a] älter ist als [b].
     */
    fun compare(a: String, b: String): Int {
        val partsA = parts(a)
        val partsB = parts(b)
        for (i in 0 until maxOf(partsA.size, partsB.size)) {
            val diff = partsA.getOrElse(i) { 0L }.compareTo(partsB.getOrElse(i) { 0L })
            if (diff != 0) return diff
        }
        return 0
    }

    private fun parts(version: String): List<Long> =
        normalize(version)
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toLongOrNull() ?: 0L }
}
