package com.example.utils

/**
 * Messages amis + stratégie retry/fallback pour les erreurs Gemini.
 * Testable sans Android (pur Kotlin).
 */
object GeminiErrorMapper {

    val FALLBACK_MODELS = listOf("gemini-2.0-flash", "gemini-1.5-flash")

    fun isRetryable(code: Int): Boolean =
        code == 429 || code == 500 || code == 502 || code == 503 || code == 504

    /** 404 (modèle introuvable) ou saturation -> on peut tenter un autre modèle. */
    fun shouldFallback(code: Int): Boolean =
        code == 404 || isRetryable(code)

    fun buildAttemptModels(primary: String): List<String> {
        val cleanPrimary = primary.trim().ifBlank { FALLBACK_MODELS.last() }
        val fallbacks = FALLBACK_MODELS.filter { !it.equals(cleanPrimary, ignoreCase = true) }
        return (listOf(cleanPrimary) + fallbacks).distinct()
    }

    fun friendlyMessage(code: Int, model: String): String = when (code) {
        503, 500, 502, 504 ->
            "Modèle « $model » saturé ou indisponible (erreur $code). " +
                "C'est temporaire côté Google. Attends quelques secondes puis touche Réessayer, " +
                "ou bascule sur gemini-1.5-flash dans Réglages."
        429 ->
            "Quota dépassé / trop de requêtes (429) sur « $model ». " +
                "Patiente quelques secondes puis touche Réessayer, ou change de modèle dans Réglages."
        404 ->
            "Modèle « $model » introuvable (404). " +
                "Vérifie son nom dans Réglages — essaie gemini-1.5-flash ou gemini-2.0-flash."
        403 ->
            "Accès refusé (403). La clé API Gemini semble invalide ou divulguée (leaked). " +
                "Génère une nouvelle clé et mets-la à jour, puis réessaie."
        400 ->
            "Requête invalide (400) pour « $model ». L'image est peut-être illisible — reprends une photo plus nette."
        else ->
            "Erreur réseau ($code) sur « $model ». Réessaie, ou change de modèle dans Réglages."
    }

    fun timeoutMessage(model: String): String =
        "Délai dépassé avec « $model ». Vérifie ta connexion puis touche Réessayer."

    fun noTextMessage(): String = "Aucun texte détecté sur l'image."
}
