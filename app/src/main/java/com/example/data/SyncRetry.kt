package com.example.data

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlin.random.Random

/**
 * Politique de reprise du listener Firestore.
 *
 * Fatales : refaire la même chose ne changera rien (règles de sécurité,
 * non authentifié / App Check, requête invalide / index manquant, endpoint inexistant).
 * Récupérables : tout le reste (réseau, serveur, quota, interne…).
 */
object FirestoreRetryPolicy {

    val FATAL_CODES = setOf(
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        FirebaseFirestoreException.Code.UNAUTHENTICATED,
        FirebaseFirestoreException.Code.INVALID_ARGUMENT,
        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
        FirebaseFirestoreException.Code.UNIMPLEMENTED,
        FirebaseFirestoreException.Code.NOT_FOUND
    )

    fun isFatal(cause: Throwable): Boolean =
        (cause as? FirebaseFirestoreException)?.code in FATAL_CODES

    /**
     * Séquence 1 s -> 2 s -> 4 s -> 8 s -> 16 s puis 30 s (plafond),
     * modulée par un jitter de ±25 % pour désynchroniser plusieurs appareils.
     */
    fun backoffMs(attempt: Int, random: Random = Random.Default): Long {
        val base = (1_000L shl attempt.coerceIn(0, 5)).coerceAtMost(30_000L)
        val factor = 0.75 + random.nextDouble() * 0.5
        return (base * factor).toLong().coerceAtLeast(250L)
    }
}

/**
 * Re-écrit à chaque erreur rejouable en appelant une NOUVELLE source (l'objet
 * [base] est appelé à chaque fois : un snapshot listener Firestore se ré-enregistre
 * ainsi proprement). Dès qu'une valeur est émise, le compteur de backoff repart à
 * zéro : une longue période saine n'est plus pénalisée par les tentatives passées.
 * Les erreurs fatales et la cancellation remontent telles quelles.
 */
internal fun <T> retryWithReset(
    base: () -> Flow<T>,
    isFatal: (Throwable) -> Boolean,
    backoffMs: (attempt: Int) -> Long,
    onRetry: (cause: Throwable, waitMs: Long) -> Unit = { _, _ -> }
): Flow<T> = flow {
    var attempt = 0
    while (true) {
        try {
            emitAll(base().onEach { attempt = 0 })
            return@flow
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (cause: Throwable) {
            if (isFatal(cause)) throw cause
            val waitMs = backoffMs(attempt)
            attempt += 1
            onRetry(cause, waitMs)
            delay(waitMs)
        }
    }
}
