package com.example.utils

/**
 * Messages amis + stratégie retry/fallback pour les erreurs Gemini.
 * Testable sans Android (pur Kotlin).
 *
 * Chaîne d'appel : principal -> (5xx : retry même modèle après 3s) ->
 * gemini-3.5-flash-lite (priorité, 500 req/jour) -> modèles suggérés
 * suivants -> secours 2.5-flash -> 2.5-flash-lite.
 * 429 (quota) et 404 (modèle introuvable) : pas de retry, modèle suivant direct.
 */
object GeminiErrorMapper {

    /** Liste suggérée dans Réglages (affichage + ordre de secours relatif). */
    val SUGGESTED_MODELS = listOf(
        "gemini-3.6-flash",
        "gemini-3.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash"
    )

    /** Secours automatique, toujours en fin de chaîne. */
    val FALLBACK_MODELS = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite")

    /** Priorité juste après le principal : quota généreux (500 requêtes/jour). */
    const val PRIORITY_MODEL = "gemini-3.5-flash-lite"

    /** 5xx = saturation temporaire -> on retente le même modèle après 3 s. */
    fun isRetryable(code: Int): Boolean =
        code == 500 || code == 502 || code == 503 || code == 504

    /** 429 (quota épuisé), 404 (modèle introuvable) ou 5xx -> autre modèle. */
    fun shouldFallback(code: Int): Boolean =
        code == 429 || code == 404 || isRetryable(code)

    /** 429 = quota du jour épuisé : inutile de retenter le même modèle. */
    fun isQuotaExceeded(code: Int): Boolean = code == 429

    /**
     * Chaîne d'essai : principal, priorité 3.5-lite, modèles suggérés
     * situés APRÈS le principal (si principal hors liste : tous les suggérés),
     * puis secours. Déduplication insensible à la casse.
     */
    fun buildAttemptModels(primary: String): List<String> {
        val clean = primary.trim().ifBlank { SUGGESTED_MODELS.first() }
        val result = mutableListOf<String>()
        fun add(model: String) {
            if (result.none { it.equals(model, ignoreCase = true) }) result.add(model)
        }
        add(clean)
        add(PRIORITY_MODEL)
        val idx = SUGGESTED_MODELS.indexOfFirst { it.equals(clean, ignoreCase = true) }
        val afterPrimary = if (idx >= 0) SUGGESTED_MODELS.drop(idx + 1) else SUGGESTED_MODELS
        afterPrimary.forEach { add(it) }
        FALLBACK_MODELS.forEach { add(it) }
        return result
    }

    fun friendlyMessage(code: Int, model: String): String = when (code) {
        503, 500, 502, 504 ->
            "Modèle « $model » saturé ou indisponible (erreur $code). " +
                "C'est temporaire côté Google. Attends quelques secondes puis touche Réessayer — " +
                "l'appli bascule aussi automatiquement sur les modèles suivants."
        429 ->
            "Quota épuisé sur « $model » (429). " +
                "Astuce : « gemini-3.5-flash-lite » dispose de 500 requêtes/jour — " +
                "l'appli passe automatiquement dessus, ou choisis-le dans Réglages."
        404 ->
            "Modèle « $model » introuvable (404). " +
                "Vérifie son nom dans Réglages — essaie gemini-3.5-flash-lite (500 req/jour) " +
                "ou gemini-2.5-flash."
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
