package com.example

import com.example.network.AppUpdateInfo
import com.example.utils.AppUpdateChecker
import com.squareup.moshi.Moshi
import java.net.UnknownHostException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AppUpdateCheckerTest {

    private fun info(versionCode: Int) = AppUpdateInfo(
        versionCode = versionCode,
        versionName = "x",
        apkUrl = "https://example.invalid/app.apk"
    )

    @Test
    fun `version distante superieure est proposee`() {
        assertTrue(AppUpdateChecker.isUpdateAvailable(16, info(17)))
    }

    @Test
    fun `version distante egale ou inferieure n est pas proposee`() {
        assertFalse(AppUpdateChecker.isUpdateAvailable(16, info(16)))
        assertFalse(AppUpdateChecker.isUpdateAvailable(16, info(15)))
    }

    @Test
    fun `hors ligne donne un message connexion sans detail technique`() {
        val msg = AppUpdateChecker.friendlyMessage(UnknownHostException())
        assertTrue(msg.contains("Pas de connexion internet"))
        assertFalse(msg.contains("UnknownHostException"))
    }

    @Test
    fun `erreur 404 donne un message avec le code`() {
        val httpError = HttpException(Response.error<Any>(404, "".toResponseBody()))
        val msg = AppUpdateChecker.friendlyMessage(httpError)
        assertTrue(msg.contains("404"))
        assertTrue(msg.contains("introuvables"))
    }

    @Test
    fun `parsing json complet et champs optionnels absents`() {
        val adapter = Moshi.Builder().build().adapter(AppUpdateInfo::class.java)
        val full = """{"versionCode":17,"versionName":"4.9","apkUrl":"https://x/app.apk","changelog":"Nouveautes","sha256":"abc"}"""
        val parsedFull = adapter.fromJson(full)!!
        assertEquals(17, parsedFull.versionCode)
        assertEquals("4.9", parsedFull.versionName)
        assertEquals("https://x/app.apk", parsedFull.apkUrl)
        assertEquals("Nouveautes", parsedFull.changelog)
        assertEquals("abc", parsedFull.sha256)

        val minimal = """{"versionCode":17,"versionName":"4.9","apkUrl":"https://x/app.apk"}"""
        val parsedMinimal = adapter.fromJson(minimal)!!
        assertEquals(null, parsedMinimal.changelog)
        assertEquals(null, parsedMinimal.sha256)
    }
}
