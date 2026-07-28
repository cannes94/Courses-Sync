package com.example.utils

import kotlin.math.min
import com.example.ui.components.removeAccents

object OcrTextCorrector {

    // Dictionnaire fermé des produits courants
    val CATEGORIES = mapOf(
        "Produits d'entretien" to listOf(
            "Lessive", "Liquide vaisselle", "Papier toilette", "Savon", "Shampoing", "Dentifrice", 
            "Ariel alpine", "Tena normal", "Tena mini", "Destop", "Sacs poubelle 30L"
        ),
        "Produits frais" to listOf(
            "Oeufs", "Beurre", "Yaourt", "Fromage", "Gervita", "Crêpes", 
            "Petits suisses", "Marrons suisses", "Emmental en tranches", "Caprice des dieux", "Margarine Primevère"
        ),
        "Fruits et légumes" to listOf(
            "Tomates", "Pommes de terre", "Oignons", "Ail", "Légumes", "Fruits", "Pomme", 
            "Banane", "Citrons", "Carottes", "Pêches", "Abricots", "Nectarines", "Avocat", "Kiwi", "Endives"
        ),
        "Viandes et poissons" to listOf(
            "Poulet", "Viande hachée", "Poisson", "Saumon fumé", "Boeuf", "Petit boeuf", "Poisson frais", "Cuisse de poulet"
        ),
        "Conserves" to listOf(
            "Haricots blancs", "Moutarde petit pot"
        ),
        "Épicerie" to listOf(
            "Sel", "Poivre", "Vinaigre", "Huile", "Épices", "Riz", "Pâtes", "Farine", "Sucre"
        ),
        "Boissons" to listOf(
            "Paquet de lait", "Bouteille d'eau", "Jus d'orange", "Café", "Thé"
        ),
        "Surgelés" to listOf(
            "Glace", "Pizzas surgelées", "Légumes surgelés"
        ),
        "Autres" to listOf(
            "Pain", "Farine", "Sucre", "Pâtes", "Riz", "Chocolat", "Miel", "Confiture", "Céréales", 
            "Baguette", "Timbres", "Ravioles", "Brioche", "Brioche tranchée", "Sucre morceaux", 
            "Gnocchi", "Cuillère", "Cracottes", "Bonbons miel"
        )
    )

    val DICTIONARY = CATEGORIES.values.flatten()

    fun getCategoryName(name: String, customMappings: Map<String, String> = emptyMap()): String {
        val lowerName = name.removeAccents().lowercase()
        val custom = customMappings[lowerName]
        if (custom != null) return custom

        for ((category, items) in CATEGORIES) {
            if (items.any { lowerName.contains(it.removeAccents().lowercase()) }) {
                return category
            }
        }
        return "Autres"
    }

    fun getCategoryRank(name: String, customMappings: Map<String, String> = emptyMap()): Int {
        val catName = getCategoryName(name, customMappings)
        val categoryList = CATEGORIES.keys.toList()
        val index = categoryList.indexOf(catName)
        return if (index >= 0) index else categoryList.size
    }

    fun correctText(input: String, maxDistance: Int = 4): List<String> {
        val lines = input.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val correctedLines = mutableListOf<String>()

        for (originalLine in lines) {
            var line = originalLine
            // Corrections manuelles pour les erreurs fréquentes de l'OCR
            val lowerLine = line.lowercase()
            if (lowerLine.contains("activia mini") || lowerLine.contains("tenia mini")) {
                line = "Tena mini"
            } else if (lowerLine.contains("tenia normal")) {
                line = "Tena normal"
            } else if (lowerLine.contains("saumon") && (lowerLine.contains("fine") || lowerLine.contains("fines"))) {
                line = "Saumon fumé"
            }

            var bestMatch = line
            var minDistance = Int.MAX_VALUE

            for (word in DICTIONARY) {
                val dist = levenshtein(line.lowercase(), word.lowercase())
                if (dist < minDistance) {
                    minDistance = dist
                    bestMatch = word
                }
            }

            if (minDistance <= maxDistance) {
                correctedLines.add(bestMatch)
            } else {
                correctedLines.add(line)
            }
        }
        return correctedLines
    }

    private fun levenshtein(lhs: CharSequence, rhs: CharSequence): Int {
        val lhsLength = lhs.length
        val rhsLength = rhs.length

        var cost = IntArray(lhsLength + 1) { it }
        var newCost = IntArray(lhsLength + 1)

        for (i in 1..rhsLength) {
            newCost[0] = i

            for (j in 1..lhsLength) {
                val match = if (lhs[j - 1] == rhs[i - 1]) 0 else 1

                val costReplace = cost[j - 1] + match
                val costInsert = cost[j] + 1
                val costDelete = newCost[j - 1] + 1

                newCost[j] = min(min(costInsert, costDelete), costReplace)
            }

            val swap = cost
            cost = newCost
            newCost = swap
        }

        return cost[lhsLength]
    }
}
