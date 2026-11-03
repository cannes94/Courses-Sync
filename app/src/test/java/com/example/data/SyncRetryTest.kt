package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import kotlin.reflect.KClass

/**
 * L'opérateur re-souscrit à la source après chaque erreur rejouable, et remet
 * le backoff à zéro dès qu'une valeur est reçue (source redevenue saine).
 */
class SyncRetryTest {

    /** Équivalent JUnit4 pur de assertFailsWith. */
    private inline fun assertThrows(expected: KClass<out Throwable>, block: () -> Unit) {
        try {
            block()
        } catch (thrown: Throwable) {
            if (expected.java.isInstance(thrown)) return
            fail("attendu ${expected.java.simpleName} mais obtenu $thrown")
        }
        fail("attendu ${expected.java.simpleName} mais rien n'a été levé")
    }

    @Test
    fun `relance la source après erreur transitoire jusqu'à la première valeur`() = runTest {
        var failures = 0
        val waits = mutableListOf<Long>()

        val flow = retryWithReset(
            base = {
                flow {
                    failures++
                    if (failures < 3) throw IOException("réseau")
                    emit("ok")
                }
            },
            isFatal = { false },
            backoffMs = { attempt ->
                waits += attempt.toLong()
                10L
            }
        )

        assertEquals(listOf("ok"), flow.toList())
        assertEquals(3, failures)
        // attempts 0 et 1 après les TWO échecs ; le 3e appel réussit, pas de backoff
        assertEquals(listOf(0L, 1L), waits.toList())
    }

    @Test
    fun `le backoff est remis à zéro après chaque valeur reçue`() = runTest {
        val attemptsSeen = mutableListOf<Int>()

        val flow = retryWithReset(
            base = { flow { emit("x"); throw IOException("échec après valeur") } },
            isFatal = { false },
            backoffMs = { attempt ->
                attemptsSeen += attempt
                1_000L
            }
        )

        assertEquals(listOf("x", "x", "x"), flow.take(3).toList())
        // chaque cycle : une valeur reçue repart à zéro, PUIS l'échec consomme le backoff
        // d'indice 0 ; au count 3, take(3) annule avant l'échec → plus de 3e entrée.
        assertEquals(listOf(0, 0), attemptsSeen.toList())
    }

    @Test
    fun `les erreurs fatales remontent sans reprise`() = runTest {
        val flow = retryWithReset(
            base = { flow<String> { throw IllegalStateException("config invalide") } },
            isFatal = { true },
            backoffMs = { 10L }
        )

        assertThrows(IllegalStateException::class) { flow.toList() }
    }

    @Test
    fun `la cancellation n'est pas absorbée par la logique de reprise`() = runTest {
        val flow = retryWithReset(
            base = { flow<Unit> { throw CancellationException("stop demandé") } },
            isFatal = { it is IOException },
            backoffMs = { 10L }
        )

        assertThrows(CancellationException::class) { flow.toList() }
    }
}
