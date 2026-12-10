package com.example.utils

import com.example.network.AppUpdateInfo
import java.net.UnknownHostException
import retrofit2.HttpException

object AppUpdateChecker {

    fun isUpdateAvailable(currentVersionCode: Int, remote: AppUpdateInfo): Boolean =
        remote.versionCode > currentVersionCode

    fun friendlyMessage(error: Throwable): String = when (error) {
        is UnknownHostException ->
            "Pas de connexion internet. Vérifiez votre réseau, puis réessayez."
        is HttpException ->
            "Informations de mise à jour introuvables (HTTP ${error.code()}). Réessayez plus tard."
        else -> {
            val detail = error.localizedMessage?.takeIf { it.isNotBlank() }
            if (detail != null) {
                "Vérification impossible : $detail. Réessayez plus tard."
            } else {
                "Vérification impossible. Réessayez plus tard."
            }
        }
    }
}
