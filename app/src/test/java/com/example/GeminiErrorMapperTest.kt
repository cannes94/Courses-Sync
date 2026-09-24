package com.example

import com.example.utils.GeminiErrorMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiErrorMapperTest {

    @Test
    fun `503 est retryable avec fallback`() {
        assertTrue(GeminiErrorMapper.isRetryable(503))
        assertTrue(GeminiErrorMapper.shouldFallback(503))
    }

    @Test
    fun `429 est retryable avec fallback`() {
        assertTrue(GeminiErrorMapper.isRetryable(429))
        assertTrue(GeminiErrorMapper.shouldFallback(429))
    }

    @Test
    fun `404 demande fallback sans retry même modèle`() {
        assertTrue(GeminiErrorMapper.shouldFallback(404))
    }

    @Test
    fun `403 ne demande ni retry ni fallback`() {
        assertFalse(GeminiErrorMapper.isRetryable(403))
        assertFalse(GeminiErrorMapper.shouldFallback(403))
    }

    @Test
    fun `message 503 ami sans JSON brut`() {
        val msg = GeminiErrorMapper.friendlyMessage(503, "gemini-3.6-flash")
        assertTrue(msg.contains("saturé ou indisponible"))
        assertTrue(msg.contains("gemini-3.6-flash"))
        assertTrue(msg.contains("Réessayer"))
        assertFalse(msg.contains("\"code\""))
        assertFalse(msg.contains("UNAVAILABLE"))
    }

    @Test
    fun `message 404 propose 1-5-flash`() {
        val msg = GeminiErrorMapper.friendlyMessage(404, "gemini-3.6-flash")
        assertTrue(msg.contains("introuvable"))
        assertTrue(msg.contains("gemini-1.5-flash"))
    }

    @Test
    fun `ordre essais primary puis fallbacks`() {
        assertEquals(
            listOf("gemini-3.6-flash", "gemini-2.0-flash", "gemini-1.5-flash"),
            GeminiErrorMapper.buildAttemptModels("gemini-3.6-flash")
        )
        // Pas de doublon si le primary est déjà un fallback
        assertEquals(
            listOf("gemini-1.5-flash", "gemini-2.0-flash"),
            GeminiErrorMapper.buildAttemptModels("gemini-1.5-flash")
        )
    }
}
