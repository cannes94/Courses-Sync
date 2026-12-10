package com.example

import com.example.network.AppApkDownloader
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppApkDownloaderTest {

    @Test
    fun `sha256 de abc est la valeur connue`() {
        val file = File.createTempFile("sha", ".bin")
        file.writeBytes("abc".toByteArray())
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            AppApkDownloader.sha256Hex(file)
        )
        file.delete()
    }

    @Test
    fun `matchesSha256 insensible a la casse et null accepte`() {
        val file = File.createTempFile("sha", ".bin")
        file.writeBytes("abc".toByteArray())
        assertTrue(AppApkDownloader.matchesSha256(file, "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"))
        assertTrue(AppApkDownloader.matchesSha256(file, null))
        assertTrue(AppApkDownloader.matchesSha256(file, "  "))
        assertFalse(AppApkDownloader.matchesSha256(file, "0000"))
        file.delete()
    }

    @Test
    fun `copie stream interrompue par ensureActive`() {
        val data = ByteArray(64 * 1024) { 1 }
        val out = ByteArrayOutputStream()
        var ensureCalls = 0
        assertThrows(CancellationException::class.java) {
            AppApkDownloader.copyApkStream(
                input = data.inputStream(),
                output = out,
                totalBytes = data.size.toLong(),
                onProgress = { _, _ -> },
                ensureActive = {
                    ensureCalls++
                    if (ensureCalls > 2) throw CancellationException()
                }
            )
        }
        assertTrue(out.size() < data.size)
    }

    @Test
    fun `reponse html interstitielle detectee`() {
        assertFalse(AppApkDownloader.isDirectFileResponse("text/html; charset=utf-8"))
        assertFalse(AppApkDownloader.isDirectFileResponse("TEXT/HTML"))
        assertTrue(AppApkDownloader.isDirectFileResponse("application/octet-stream"))
        assertTrue(AppApkDownloader.isDirectFileResponse("application/vnd.android.package-archive"))
        assertTrue(AppApkDownloader.isDirectFileResponse(null))
    }
}
