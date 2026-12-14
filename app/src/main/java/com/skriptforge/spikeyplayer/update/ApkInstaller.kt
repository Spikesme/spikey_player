package com.skriptforge.spikeyplayer.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

/** Hilfsfunktionen, um eine heruntergeladene APK an den System-Installer zu übergeben. */
object ApkInstaller {

    /** Darf die App Pakete installieren lassen ("Unbekannte Apps installieren")? */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun installIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, UpdateDownloader.APK_MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Öffnet die Systemseite, auf der der Nutzer "Unbekannte Apps installieren" für diese App erlaubt. */
    fun unknownSourcesSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
}
