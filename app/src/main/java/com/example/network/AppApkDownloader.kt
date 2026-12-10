package com.example.network

import android.content.Context
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Request

object AppApkDownloader {

    suspend fun downloadApk(
        context: Context,
        url: String,
        expectedSha256: String?,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val coroutineContext = currentCoroutineContext()
        val destDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val dest = File(destDir, "update.apk")

        val request = Request.Builder().url(url).get().build()
        val call = NetworkModule.downloadClient.newCall(request)
        // Annuler le scope (ex. fermeture du dialog) doit arrêter le transfert
        // bloquant : on annule explicitement l'appel OkHttp.
        val cancellationHandler = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) call.cancel()
        }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Téléchargement impossible (HTTP ${response.code})")
                }
                val body = response.body
                    ?: throw IOException("Téléchargement impossible (réponse vide)")
                if (!isDirectFileResponse(body.contentType()?.toString())) {
                    throw IOException(
                        "Google Drive n'a pas fourni directement le fichier (page de confirmation) : téléchargement impossible"
                    )
                }
                val totalBytes = body.contentLength()
                val bytesRead = body.byteStream().use { input ->
                    dest.outputStream().use { output ->
                        copyApkStream(input, output, totalBytes, onProgress) {
                            coroutineContext.ensureActive()
                        }
                    }
                }
                if (totalBytes > 0 && bytesRead != totalBytes) {
                    dest.delete()
                    throw IOException("Téléchargement incomplet")
                }
            }
        } catch (e: CancellationException) {
            dest.delete()
            throw e
        } catch (e: IOException) {
            dest.delete()
            // Un appel annulé lève une IOException : la requalifier en annulation.
            if (!coroutineContext.isActive) throw CancellationException()
            throw e
        } finally {
            cancellationHandler?.dispose()
        }

        if (!matchesSha256(dest, expectedSha256)) {
            dest.delete()
            throw IOException("Fichier téléchargé corrompu (SHA-256 différent)")
        }
        dest
    }

    /** Vrai si la réponse est le fichier lui-même, faux si Drive sert une page HTML (confirmation antivirus). */
    fun isDirectFileResponse(contentType: String?): Boolean {
        val type = contentType?.trim()?.lowercase()
        return type == null || !type.startsWith("text/html")
    }

    internal fun copyApkStream(
        input: InputStream,
        output: OutputStream,
        totalBytes: Long,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit,
        ensureActive: () -> Unit
    ): Long {
        var bytesRead = 0L
        val buffer = ByteArray(8 * 1024)
        while (true) {
            ensureActive()
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            bytesRead += read
            onProgress(bytesRead, totalBytes)
        }
        return bytesRead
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
