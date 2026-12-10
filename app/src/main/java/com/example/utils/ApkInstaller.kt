package com.example.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

object ApkInstaller {

    fun canRequestInstalls(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".provider",
            apkFile
        )
        return buildInstallIntent(uri)
    }

    internal fun buildInstallIntent(contentUri: Uri): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    fun buildManageUnknownSourcesIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + context.packageName)
        )

    /**
     * Lance l'installation (ou l'écran d'autorisation si nécessaire) sans jamais lever :
     * retourne false si le lancement a échoué (ex. URI FileProvider invalide,
     * aucun installeur), true si un intent a effectivement été lancé.
     */
    fun tryStartInstall(context: Context, file: File, onNeedPermission: (Intent) -> Unit): Boolean =
        try {
            if (canRequestInstalls(context)) {
                context.startActivity(buildInstallIntent(context, file))
            } else {
                onNeedPermission(buildManageUnknownSourcesIntent(context))
            }
            true
        } catch (e: Exception) {
            false
        }
}
