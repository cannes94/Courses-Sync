package com.example

import com.example.network.AppApkDownloader
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
