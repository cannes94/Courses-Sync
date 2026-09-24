package com.example.utils

import kotlin.math.min
import com.example.ui.components.removeAccents

object OcrTextCorrector {

    // Dictionnaire consolidé (352 articles) - source de vérité : ce fichier
    // (régénérable depuis dictionnaire-articles.xlsx)
    val CATEGORIES = mapOf(
        "Produits d'entretien" to listOf(
            "Adoucissant", "Allumettes", "Ampoule", "Anti-calcaire", "Ariel alpine", "Bain de bouche", "Balai",
            "Bougies", "Brosse à dents", "Coton-tige", "Crème solaire", "Dentifrice", "Destop", "Déodorant",
            "Désinfectant", "Détachant", "Essuie-tout", "Fil dentaire", "Film alimentaire", "Gants ménage", "Gaz",
            "Gel douche", "Insecticide", "Javel", "Kleenex", "Lacet noir long", "Lave-vitre", "Lessive", "Lingettes désinfectantes",
            "Liquide vaisselle", "Mouchoirs", "Nettoyant sol", "Papier aluminium", "Papier toilette", "Piles",
            "Produit vaisselle", "Ps", "Sac aspirateur", "Sacs congélation", "Sacs poubelle 30L", "Savon", "Serpillière",
            "Shampoing", "Sopalin", "Teinture bleue", "Tena mini", "Tena normal", "Éponge", "Éponge grattante"
        ),
        "Produits frais" to listOf(
            "Bacon", "Beurre", "Beurre demi-sel", "Beurre salé", "Brie", "Camembert", "Caprice des dieux", "Chèvre",
            "Comté", "Cordons bleus", "Crème fraîche", "Crème épaisse", "Emmental", "Emmental en tranches",
            "Faisselle", "Feta", "Fromage", "Fromage blanc", "Gervita", "Gnocchi", "Gruyère", "Houmous",
            "Lait demi-écrémé", "Lait entier", "Lait écrémé", "Marrons suisses", "Mascarpone", "Mozzarella", "Oeufs",
            "Petits suisses", "Pâte brisée", "Pâte feuilletée", "Pâte à pizza", "Pâte à tarte", "Ravioles",
            "Raviolis", "Reblochon", "Ricotta", "Roquefort", "Râpé", "Saint-Nectaire", "Yaourt nature", "Yaourt nature frédéric",
            "Yaourt nature hélène"
        ),
        "Fruits et légumes" to listOf(
            "Abricots", "Ail", "Ananas", "Artichaut", "Asperges", "Aubergine", "Avocat", "Banane", "Basilic",
            "Betterave", "Brocoli", "Carottes", "Cerises", "Champignons", "Chou rouge", "Chou vert", "Chou-fleur",
            "Ciboulette", "Citrons", "Clémentines", "Concombre", "Courgette", "Courgettes", "Céleri", "Endives", "Fenouil",
            "Figues", "Fraises", "Framboises", "Fruits", "Gingembre", "Graine pavot", "Haricots verts frais", "Kiwi", "Laitue",
            "Litchi", "Légumes", "Mandarines", "Mangue", "Melon", "Menthe", "Mûres", "Navet", "Nectarines", "Oignon rouge ou blanc", "Oignons",
            "Oranges", "Pamplemousse", "Papaye", "Patate", "Patates", "Persil", "Poireaux", "Poivron", "Poivrons", "Pomme",
            "Pommes de terre", "Prunes", "Pêches", "Radis", "Salade", "Sucrine", "Tomates", "Épinards"
        ),
        "Viandes et poissons" to listOf(
            "Ailes de poulet", "Andouillette", "Bar", "Bavette", "Blanquette de veau", "Boeuf", "Cabillaud",
            "Calamars", "Chorizo", "Coquilles Saint-Jacques", "Crevettes", "Cuisse de canard", "Cuisse de poulet",
            "Côte de porc", "Côtelettes d'agneau", "Dinde", "Dorade", "Entrecôte", "Escalope de poulet",
            "Escalope de veau", "Filet de poulet", "Gigot d'agneau", "Jambon", "Jambon blanc", "Jambon cru", "Lardons",
            "Magret de canard", "Merguez", "Merlan", "Moules", "Petit boeuf", "Poisson", "Poisson frais", "Poulet",
            "Rôti de porc", "Saucisses", "Saumon", "Saumon fumé", "Sole", "Steak haché", "Travers de porc", "Truite",
            "Viande hachée"
        ),
        "Conserves" to listOf(
            "Ananas en conserve", "Cassoulet", "Champignons en conserve", "Conserve de maïs", "Cornichons",
            "Coulis de tomate", "Cœurs d'artichaut", "Double concentré de tomate", "Flageolets", "Haricots blancs",
            "Haricots verts", "Lentilles", "Macédoine de légumes", "Maquereaux", "Moutarde petit pot", "Petits pois",
            "Pois chiches en boîte", "Pulpe de tomate", "Pêches au sirop", "Ravioli en boîte",
            "Salade de fruits en boîte", "Sardines", "Sauce tomate", "Thon en boîte", "Tomates pelées"
        ),
        "Épicerie" to listOf(
            "Amande", "Baguette", "Barres céréales", "Bicarbonate de soude", "Biscottes", "Biscuits", "Bonbons miel",
            "Bouillon cube", "Boulgour", "Brioche", "Brioche tranchée", "Cacahuète", "Café", "Café en dosettes",
            "Café en grains", "Café moulu", "Cannelle", "Chapelure", "Chips", "Chocolat", "Chocolat en poudre",
            "Chocolat pâtissier", "Compote", "Compotes", "Confiture", "Coquillettes", "Cracottes", "Crêpes", "Cumin", "Curcuma",
            "Curry", "Céréales", "Extrait de vanille", "Farine", "Flocons d'avoine", "Fruits secs", "Gateaux secs",
            "Graine couscous moyen", "Graines couscous moyen", "Gâteaux apéritif", "Herbes de Provence", "Huile", "Huile d'olive",
            "Huile de tournesol", "Ketchup", "Lentilles corail", "Levure boulangère", "Levure chimique", "Mayonnaise",
            "Miel", "Muesli", "Nescafé", "Noisettes", "Noix", "Noix de cajou", "Nutella", "Pain", "Pain azyme", "Pain de mie",
            "Pain raisin", "Paprika", "Pesto", "Pignons de pin", "Pistaches", "Pois cassés", "Poivre", "Pâte de curry",
            "Pâte à tartiner", "Pâtes", "Pépites de chocolat", "Quinoa", "Raisin sec", "Riz", "Riz basmati",
            "Sauce soja", "Saucisson", "Sel", "Semoule", "Spaghetti", "Sucre", "Sucre en poudre", "Sucre morceaux",
            "Sucre roux", "Sucre vanillé", "Tapenade", "Vanille liquide", "Vinaigre", "Vinaigre balsamique",
            "Vinaigrette", "Épices"
        ),
        "Boissons" to listOf(
            "Bière", "Bouteille d'eau", "Champagne", "Eau gazeuse", "Eau minérale", "Jus d'orange", "Jus de pomme",
            "Jus de raisin", "Jus fruit", "Jus multifruits", "Kombucha", "Lait d'amande", "Lait de coco",
            "Lait de soja", "Limonade", "Paquet de lait", "Sirop de grenadine", "Sirop de menthe", "Soda", "Thé",
            "Thé glacé", "Vin blanc", "Vin rouge"
        ),
        "Surgelés" to listOf(
            "Bâtonnets de poisson", "Crevettes surgelées", "Frites de patate douce surgelées", "Frites surgelées",
            "Fruits rouges surgelés", "Glace", "Légumes surgelés", "Pizzas surgelées", "Poisson pané",
            "Poisson surgelé", "Ratatouille surgelée", "Saumon surgelée", "Épinards surgelés"
        ),
        "Autres" to listOf()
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

    /**
     * Produit parsé depuis l'OCR : nom nettoyé + quantité extraite.
     * Ex. "-  citron" -> ParsedProduct("Citron", 1)
     *     "Sardine x5" -> ParsedProduct("Sardine", 5)
     */
    data class ParsedProduct(val name: String, val quantity: Int = 1)

    private val multiItemSplitRegex = Regex("\\s*/\\s*|\\s*\\|\\s*|\\s+–\\s+|\\s+—\\s+|\\s+-\\s+")
    private val leadingBulletsRegex = Regex("^[-*•·○▪>–—_+°#]+\\s*")
    private val leadingNumberingRegex = Regex("^\\d+[.)]\\s+")
    private val separatorOnlyRegex = Regex("^[-_=~*#•·+>\\s.]+$")
    private val leadingQuantityRegex = Regex("^(\\d{1,3})\\s*[x×*]?\\s+(.+)$")
    private val trailingXQuantityRegex =
        Regex("^(.+?)\\s*[\\(\\[]?\\s*[xX×*]\\s*(\\d{1,3})\\s*[\\)\\]]?\\s*$")
    private val trailingNumberRegex = Regex("^(.+?)\\s+(\\d{1,3})\\s*$")

    fun correctText(
        input: String,
        maxDistanceCap: Int = 4,
        maxDistanceRatio: Double = 0.34
    ): List<String> {
        return parseProducts(input, maxDistanceCap, maxDistanceRatio).map { it.name }
    }

    fun parseProducts(
        input: String,
        maxDistanceCap: Int = 4,
        maxDistanceRatio: Double = 0.34
    ): List<ParsedProduct> {
        val result = mutableListOf<ParsedProduct>()
        val lines = input.split('\n')
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            // Découpe multi-articles : "Saucisson - Vinaigrette - chips", "fruits/tomate/saucisses"
            // Ne découpe PAS "Pain au lait" (pas d'espaces autour du tiret) ni "Saint-Nectaire".
            val segments = trimmed.split(multiItemSplitRegex)
            for (segment in segments) {
                parseSingleLine(segment, maxDistanceCap, maxDistanceRatio)?.let { result.add(it) }
            }
        }
        return result
    }

    private fun parseSingleLine(
        raw: String,
        maxDistanceCap: Int,
        maxDistanceRatio: Double
    ): ParsedProduct? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        if (separatorOnlyRegex.matches(s)) return null

        // 1. Supprime puces / numérotation de début ("-", "*", "•", ">", "1.", "1)")
        // Boucle car l'OCR peut cumuler ("- 1. citron", "*. citron").
        // Note : un nombre seul ("2 pte boites") n'est PAS une puce, c'est une quantité -> on le garde.
        var previous: String
        do {
            previous = s
            s = s.trimStart()
            s = leadingBulletsRegex.replaceFirst(s, "")
            s = leadingNumberingRegex.replaceFirst(s, "")
            s = s.trimStart(' ', '.', ',', ';', ':', '"', '\'', '’', '(', '[').trimStart()
            if (separatorOnlyRegex.matches(s)) return null
        } while (s != previous)

        if (s.isEmpty()) return null

        // 2. Nettoie ponctuation parasite de fin ("chips ?", "tomate.", "caramel,")
        s = s.trim()
            .replaceFirst(Regex("\\s+[.?!,;:]+\\s*$"), "")
            .trimEnd(' ', '.', ',', ';', ':', '!', '?', '"', '\'', '’', ')', ']').trim()
        if (s.isEmpty()) return null
        if (separatorOnlyRegex.matches(s)) return null

        // 3. Extrait la quantité
        var quantity = 1
        var namePart = s

        val leadingMatch = leadingQuantityRegex.matchEntire(s)
        if (leadingMatch != null) {
            val q = leadingMatch.groupValues[1].toIntOrNull()
            val rest = leadingMatch.groupValues[2].trim()
            if (q != null && q in 1..99 && rest.length >= 2 && !separatorOnlyRegex.matches(rest)) {
                quantity = q
                namePart = rest
            }
        } else {
            val trailingXMatch = trailingXQuantityRegex.matchEntire(s)
            if (trailingXMatch != null) {
                val base = trailingXMatch.groupValues[1].trim()
                val q = trailingXMatch.groupValues[2].toIntOrNull()
                if (q != null && q in 1..99 && base.length >= 2) {
                    quantity = q
                    namePart = base
                }
            } else {
                val trailingNumMatch = trailingNumberRegex.matchEntire(s)
                if (trailingNumMatch != null) {
                    val base = trailingNumMatch.groupValues[1].trim()
                    val q = trailingNumMatch.groupValues[2].toIntOrNull()
                    if (q != null && q in 1..99 && base.length >= 2) {
                        // Garde-fou : si la ligne complète est une entrée du dictionnaire
                        // ("Sacs poubelle 30L" ne matche pas ici car finit par L, mais on
                        // protège aussi les futurs libellés avec nombre), on ne l'extrait pas.
                        val isDictEntry = DICTIONARY.any { it.equals(s, ignoreCase = true) }
                        if (!isDictEntry) {
                            quantity = q
                            namePart = base
                        }
                    }
                }
            }
        }

        // Re-nettoie après extraction ("2 - citron" -> "- citron" -> "citron")
        namePart = namePart.trim()
            .replaceFirst(leadingBulletsRegex, "")
            .trimStart(' ', '.', ',', ';', ':', '"', '\'', '’', '(', '[').trimStart()
            .trimEnd(' ', '.', ',', ';', ':', '!', '?', '"', '\'', '’', ')', ']').trim()
        if (namePart.isEmpty()) return null
        if (separatorOnlyRegex.matches(namePart)) return null

        // 4. Corrections manuelles pour les erreurs fréquentes de l'OCR
        val lower = namePart.lowercase()
        if (lower.contains("activia mini") || lower.contains("tenia mini")) {
            return ParsedProduct("Tena mini", quantity)
        }
        if (lower.contains("tenia normal")) {
            return ParsedProduct("Tena normal", quantity)
        }
        if (lower.contains("saumon") && (lower.contains("fine") || lower.contains("fines"))) {
            return ParsedProduct("Saumon fumé", quantity)
        }

        // 5. Match flou dictionnaire sur le nom nettoyé (sans puce, sans quantité)
        val bestMatch = findBestMatch(namePart, maxDistanceCap, maxDistanceRatio)
        val finalName = bestMatch ?: capitalizeFrench(namePart)
        return ParsedProduct(finalName, quantity.coerceIn(1, 99))
    }

    private fun findBestMatch(
        line: String,
        maxDistanceCap: Int,
        maxDistanceRatio: Double
    ): String? {
        var bestMatch: String? = null
        var bestDistance = Int.MAX_VALUE
        for (word in DICTIONARY) {
            val dist = levenshtein(line.lowercase(), word.lowercase())
            // Seuil basé sur le plus court des deux pour éviter la sur-correction
            // ("Dosette" vs "Noisettes" : min=7 -> seuil 2, distance 3 -> rejeté).
            val refLen = minOf(line.length, word.length)
            val threshold = (refLen * maxDistanceRatio).toInt().coerceIn(1, maxDistanceCap)
            if (dist <= threshold && dist < bestDistance) {
                bestDistance = dist
                bestMatch = word
            }
        }
        return bestMatch
    }

    private fun capitalizeFrench(input: String): String {
        val t = input.trim()
        if (t.isEmpty()) return t
        return t.lowercase().replaceFirstChar { it.uppercaseChar() }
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
