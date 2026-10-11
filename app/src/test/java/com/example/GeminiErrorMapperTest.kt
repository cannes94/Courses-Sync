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
        assertFalse(GeminiErrorMapper.isQuotaExceeded(503))
    }

    @Test
    fun `429 est quota et fallback sans retry du meme modele`() {
        // 429 : quota épuisé -> on ne retente PAS le même modèle, on passe au suivant
        assertFalse(GeminiErrorMapper.isRetryable(429))
        assertTrue(GeminiErrorMapper.shouldFallback(429))
        assertTrue(GeminiErrorMapper.isQuotaExceeded(429))
    }

    @Test
    fun `404 demande fallback sans retry meme modele`() {
        assertTrue(GeminiErrorMapper.shouldFallback(404))
        assertFalse(GeminiErrorMapper.isRetryable(404))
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
    fun `message 429 oriente 3-5-flash-lite`() {
        val msg = GeminiErrorMapper.friendlyMessage(429, "gemini-3.6-flash")
        assertTrue(msg.contains("Quota épuisé"))
        assertTrue(msg.contains("gemini-3.5-flash-lite"))
        assertTrue(msg.contains("500 requêtes/jour"))
    }

    @Test
    fun `message 404 propose 3-5-lite et 2-5-flash`() {
        val msg = GeminiErrorMapper.friendlyMessage(404, "gemini-3.8-flash")
        assertTrue(msg.contains("introuvable"))
        assertTrue(msg.contains("gemini-3.5-flash-lite"))
        assertTrue(msg.contains("gemini-2.5-flash"))
    }

    @Test
    fun `ordre essais principal, priorite 3-5-lite, suite suggeree, secours`() {
        // Principal 3.6 (1er de la liste) : 3.5-lite prioritaire, puis 3.5, 3.8, secours
        assertEquals(
            listOf(
                "gemini-3.6-flash", "gemini-3.5-flash-lite", "gemini-3.5-flash",
                "gemini-3.8-flash", "gemini-2.5-flash", "gemini-2.5-flash-lite"
            ),
            GeminiErrorMapper.buildAttemptModels("gemini-3.6-flash")
        )
        // Principal 3.8 (dernier suggéré) : seulement 3.5-lite + secours après
        assertEquals(
            listOf(
                "gemini-3.8-flash", "gemini-3.5-flash-lite",
                "gemini-2.5-flash", "gemini-2.5-flash-lite"
            ),
            GeminiErrorMapper.buildAttemptModels("gemini-3.8-flash")
        )
        // Principal 3.5-lite : priorité déjà satisfaite, suite + secours
        assertEquals(
            listOf(
                "gemini-3.5-flash-lite", "gemini-3.8-flash",
                "gemini-2.5-flash", "gemini-2.5-flash-lite"
            ),
            GeminiErrorMapper.buildAttemptModels("gemini-3.5-flash-lite")
        )
    }

    @Test
    fun `modele hors liste - tous les suggere puis secours`() {
        assertEquals(
            listOf(
                "gemini-1.5-flash", "gemini-3.5-flash-lite", "gemini-3.6-flash",
                "gemini-3.5-flash", "gemini-3.8-flash",
                "gemini-2.5-flash", "gemini-2.5-flash-lite"
            ),
            GeminiErrorMapper.buildAttemptModels("gemini-1.5-flash")
        )
    }

    @Test
    fun `principal vide - defaut premier suggere`() {
        val result = GeminiErrorMapper.buildAttemptModels("  ")
        assertEquals("gemini-3.6-flash", result.first())
        assertEquals(GeminiErrorMapper.SUGGESTED_MODELS.first(), result.first())
        // Pas de doublon
        assertEquals(result.size, result.distinct().size)
    }

    @Test
    fun `secours toujours en fin de chaine`() {
        for (primary in GeminiErrorMapper.SUGGESTED_MODELS) {
            val chain = GeminiErrorMapper.buildAttemptModels(primary)
            assertEquals("gemini-2.5-flash-lite", chain.last())
            assertEquals("gemini-2.5-flash", chain[chain.size - 2])
            assertTrue(chain.contains(GeminiErrorMapper.PRIORITY_MODEL))
        }
    }
}
