package com.example.utils

import kotlin.math.min
import com.example.ui.components.removeAccents

object OcrTextCorrector {

    // Dictionnaire fermé des produits courants
    val CATEGORIES = mapOf(
        "Produits d'entretien" to listOf(
            "Adoucissant", "Allumettes", "Ampoule", "Anti-calcaire", "Ariel alpine", "Bain de bouche",
            "Balai", "Bougies", "Brosse à dents", "Coton-tige", "Crème solaire", "Dentifrice",
            "Dentifrice enfant", "Déodorant", "Désinfectant", "Destop", "Détachant", "Éponge",
            "Éponge grattante", "Essuie-tout", "Fil dentaire", "Film alimentaire", "Gants ménage",
            "Gaz", "Gel douche", "Insecticide", "Javel", "Lave-vitre", "Lessive", "Lingettes désinfectantes",
            "Liquide vaisselle", "Mouchoirs", "Nettoyant sol", "Papier aluminium", "Papier toilette",
            "Piles", "Produit vaisselle", "Sac aspirateur", "Sacs congélation", "Sacs poubelle 30L",
            "Savon", "Serpillière", "Shampoing", "Sopalin", "Teinture bleue", "Tena mini", "Tena normal"
        ),
        "Produits frais" to listOf(
            "Bacon", "Beurre", "Beurre demi-sel", "Beurre doux", "Beurre salé", "Brie", "Camembert",
            "Caprice des dieux", "Chèvre", "Comté", "Cordons bleus", "Crème épaisse", "Crème fraîche",
            "Crêpes", "Emmental", "Emmental en tranches", "Faisselle", "Feta", "Fromage", "Fromage blanc",
            "Gervita", "Gruyère", "Guacamole", "Houmous", "Lait demi-écrémé", "Lait écrémé", "Lait entier",
            "Margarine Primevère", "Marrons suisses", "Mascarpone", "Mozzarella", "Oeufs", "Pâte à pizza",
            "Pâte à tarte", "Pâte brisée", "Pâte feuilletée", "Petits suisses", "Râpé", "Reblochon",
            "Ricotta", "Robiola", "Roquefort", "Saint-Nectaire", "Skyr", "Tofu", "Yaourt", "Yaourt aux fruits",
            "Yaourt grec", "Yaourt nature"
        ),
        "Fruits et légumes" to listOf(
            "Abricots", "Ail", "Ananas", "Artichaut", "Asperges", "Aubergine", "Avocat", "Banane",
            "Basilic", "Betterave", "Brocoli", "Carottes", "Céleri", "Cerises", "Champignons",
            "Chou rouge", "Chou vert", "Chou-fleur", "Ciboulette", "Citrons", "Clémentines", "Concombre",
            "Courgettes", "Endives", "Épinards", "Fenouil", "Figues", "Fraises", "Framboises", "Fruits",
            "Gingembre", "Grenade", "Haricots verts frais", "Kiwi", "Laitue", "Légumes", "Litchi",
            "Mandarines", "Mangue", "Melon", "Menthe", "Mûres", "Myrtilles", "Navet", "Nectarines",
            "Oignons", "Oranges", "Pamplemousse", "Papaye", "Patates", "Pêches", "Persil", "Poireaux",
            "Poivrons", "Pomme", "Pommes de terre", "Prunes", "Radis", "Salade", "Tomates"
        ),
        "Viandes et poissons" to listOf(
            "Ailes de poulet", "Andouillette", "Bar", "Bavette", "Blanquette de veau", "Boeuf",
            "Cabillaud", "Calamars", "Chorizo", "Coquilles Saint-Jacques", "Côte de porc",
            "Côtelettes d'agneau", "Crevettes", "Cuisse de canard", "Cuisse de poulet", "Dinde",
            "Dorade", "Entrecôte", "Escalope de poulet", "Escalope de veau", "Filet de poulet",
            "Gigot d'agneau", "Jambon", "Jambon blanc", "Jambon cru", "Lardons", "Magret de canard",
            "Merguez", "Merlan", "Moules", "Petit boeuf", "Poisson", "Poisson frais", "Poulet",
            "Rôti de porc", "Saucisses", "Saumon", "Saumon fumé", "Sole", "Steak haché", "Thon",
            "Travers de porc", "Truite", "Viande hachée"
        ),
        "Conserves" to listOf(
            "Ananas en conserve", "Cassoulet", "Champignons en conserve", "Cœurs d'artichaut",
            "Conserve de maïs", "Cornichons", "Coulis de tomate", "Double concentré de tomate",
            "Flageolets", "Haricots blancs", "Haricots verts", "Lentilles", "Macédoine de légumes",
            "Maquereaux", "Moutarde petit pot", "Pêches au sirop", "Petits pois", "Pois chiches en boîte",
            "Pulpe de tomate", "Ravioli en boîte", "Salade de fruits en boîte", "Sardines",
            "Sauce tomate", "Thon en boîte", "Tomates pelées"
        ),
        "Épicerie" to listOf(
            "Amande", "Barres céréales", "Bicarbonate de soude", "Biscottes", "Biscuits", "Boulgour",
            "Bouillon cube", "Cacahuète", "Cannelle", "Céréales", "Chapelure", "Chips", "Chocolat",
            "Chocolat en poudre", "Chocolat pâtissier", "Compote", "Confiture", "Coquillettes",
            "Crêpes dentelle", "Cumin", "Curcuma", "Curry", "Épices", "Extrait de vanille", "Farine",
            "Farine de blé", "Farine de maïs", "Flocons d'avoine", "Gâteaux apéritif", "Graines coucous moyen",
            "Herbes de Provence", "Huile", "Huile d'olive", "Huile de tournesol", "Ketchup",
            "Lentilles corail", "Levure boulangère", "Levure chimique", "Mayonnaise", "Miel",
            "Muesli", "Noisettes", "Noix", "Noix de cajou", "Nutella", "Pain azyme", "Pain raisin",
            "Paprika", "Pâte à tartiner", "Pâte de curry", "Pâtes", "Pépites de chocolat", "Pesto",
            "Pignons de pin", "Pistaches", "Pois cassés", "Poivre", "Quinoa", "Raisin sec", "Riz",
            "Riz basmati", "Sauce soja", "Sauce worcestershire", "Saucisson", "Sel", "Semoule",
            "Sirop d'érable", "Spaghetti", "Sucre", "Sucre en poudre", "Sucre morceaux", "Sucre roux",
            "Sucre vanillé", "Tapenade", "Vinaigre", "Vinaigre balsamique", "Vinaigrette"
        ),
        "Boissons" to listOf(
            "Bière", "Bouteille d'eau", "Café", "Café en dosettes", "Café en grains", "Café moulu",
            "Champagne", "Chocolat chaud", "Eau gazeuse", "Eau minérale", "Jus d'orange", "Jus de pomme",
            "Jus de raisin", "Jus fruit", "Jus multifruits", "Kombucha", "Lait d'amande", "Lait de coco",
            "Lait de soja", "Limonade", "Paquet de lait", "Sirop de grenadine", "Sirop de menthe",
            "Soda", "Thé", "Thé glacé", "Vin blanc", "Vin rouge"
        ),
        "Surgelés" to listOf(
            "Bâtonnets de poisson", "Crevettes surgelées", "Épinards surgelés",
            "Frites de patate douce surgelées", "Frites surgelées", "Fruits rouges surgelés",
            "Glace", "Glaces", "Légumes surgelés", "Pizzas surgelées", "Poisson pané",
            "Poisson surgelé", "Ratatouille surgelée", "Saumon surgelée"
        ),
        "Autres" to listOf(
            "Baguette", "Bonbons miel", "Brioche", "Brioche tranchée", "Céréales", "Chocolat",
            "Confiture", "Cracottes", "Cuillère", "Farine", "Gnocchi", "Miel", "Pain", "Pain de mie",
            "Pâtes", "Ravioles", "Riz", "Sucre", "Sucre morceaux", "Timbres"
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

    /**
     * Seuil de tolérance proportionnel à la longueur du mot candidat.
     *
     * Avant : un seuil absolu fixe (ex. 4) traitait un mot de 3 lettres ("Ail", "Sel", "Riz")
     * exactement comme un mot de 20 lettres — presque n'importe quel mot scanné de 3 à 7
     * lettres tombait "à distance 4" d'un de ces mots courts et était corrigé à tort
     * (ex. "Vin" pouvait être remplacé par "Ail" ou "Riz" alors que ce n'est pas une faute
     * de frappe de l'un ou l'autre).
     *
     * Ici, la tolérance est calculée comme une fraction de la longueur du mot du dictionnaire
     * (~34%), avec un plancher de 1 caractère (pour garder une correction utile même sur les
     * mots courts) et un plafond (maxDistanceCap) pour ne pas devenir trop permissif sur les
     * mots très longs.
     */
    private fun adaptiveThreshold(word: String, ratio: Double, maxDistanceCap: Int): Int =
        (word.length * ratio).toInt().coerceIn(1, maxDistanceCap)

    fun correctText(
        input: String,
        maxDistanceCap: Int = 4,
        maxDistanceRatio: Double = 0.34
    ): List<String> {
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

            var bestMatch: String? = null
            var bestDistance = Int.MAX_VALUE

            for (word in DICTIONARY) {
                val dist = levenshtein(line.lowercase(), word.lowercase())
                val threshold = adaptiveThreshold(word, maxDistanceRatio, maxDistanceCap)
                if (dist <= threshold && dist < bestDistance) {
                    bestDistance = dist
                    bestMatch = word
                }
            }

            correctedLines.add(bestMatch ?: line)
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
