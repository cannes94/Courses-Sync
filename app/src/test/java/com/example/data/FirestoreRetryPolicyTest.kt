package com.example.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * Robolectric requis : l'enum internement Firebase nécessite un environnement Android chargé.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class FirestoreRetryPolicyTest {

    private fun error(code: FirebaseFirestoreException.Code) =
        FirebaseFirestoreException("test", code)

    @Test
    fun `les erreurs définitives ne sont pas rejouées`() {
        val fatal = listOf(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            FirebaseFirestoreException.Code.UNAUTHENTICATED,
            FirebaseFirestoreException.Code.INVALID_ARGUMENT,
            FirebaseFirestoreException.Code.FAILED_PRECONDITION,
            FirebaseFirestoreException.Code.UNIMPLEMENTED,
            FirebaseFirestoreException.Code.NOT_FOUND
        )
        for (code in fatal) {
            assertTrue("attendu fatal : $code", FirestoreRetryPolicy.isFatal(error(code)))
        }
    }

    @Test
    fun `les erreurs récupérables restent rejouables`() {
        val transient = listOf(
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.INTERNAL,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
            FirebaseFirestoreException.Code.UNKNOWN,
            FirebaseFirestoreException.Code.CANCELLED,
            FirebaseFirestoreException.Code.ABORTED,
            FirebaseFirestoreException.Code.DATA_LOSS
        )
        for (code in transient) {
            assertFalse("attendu rejouable : $code", FirestoreRetryPolicy.isFatal(error(code)))
        }
    }

    @Test
    fun `toute erreur non-Firestore reste rejouable`() {
        assertFalse(FirestoreRetryPolicy.isFatal(java.io.IOException("réseau")))
        assertFalse(FirestoreRetryPolicy.isFatal(RuntimeException("bug")))
    }

    @Test
    fun `backoff exponentiel borné et modulé par le jitter`() {
        val low = FirestoreRetryPolicy.backoffMs(0, Random(1))
        assertTrue("attempt 0 attendu dans [750, 1250] mais obtenu $low", low in 750..1250)

        val mid = FirestoreRetryPolicy.backoffMs(3, Random(1))
        assertTrue("attempt 3 attendu dans [6000, 10000] mais obtenu $mid", mid in 6_000..10_000)

        val capped = FirestoreRetryPolicy.backoffMs(9, Random(1))
        assertTrue("plafond attendu dans [22500, 37500] mais obtenu $capped", capped in 22_500..37_500)
    }
}
