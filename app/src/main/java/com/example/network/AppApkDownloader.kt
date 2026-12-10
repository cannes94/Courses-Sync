package com.example.network

import android.content.Context
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

object AppApkDownloader {

    suspend fun downloadApk(
        context: Context,
        url: String,
        expectedSha256: String?,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val destDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val dest = File(destDir, "update.apk")

        val request = Request.Builder().url(url).get().build()
        NetworkModule.downloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Téléchargement impossible (HTTP ${response.code})")
            }
            val body = response.body
                ?: throw IOException("Téléchargement impossible (réponse vide)")
            val totalBytes = body.contentLength()
            var bytesRead = 0L
            body.byteStream().use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesRead += read
                        onProgress(bytesRead, totalBytes)
                    }
                }
            }
            if (totalBytes > 0 && bytesRead != totalBytes) {
                dest.delete()
                throw IOException("Téléchargement incomplet")
            }
        }

        if (!matchesSha256(dest, expectedSha256)) {
            dest.delete()
            throw IOException("Fichier téléchargé corrompu (SHA-256 différent)")
        }
        dest
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun matchesSha256(file: File, expectedSha256: String?): Boolean {
        val expected = expectedSha256?.trim()?.lowercase()
        if (expected.isNullOrEmpty()) return true
        return sha256Hex(file) == expected
    }
}
