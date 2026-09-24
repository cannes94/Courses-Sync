package com.example

import com.example.utils.OcrTextCorrector
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrTextCorrectorTest {

    @Test
    fun `mot exact du dictionnaire reste inchangé`() {
        val result = OcrTextCorrector.correctText("Jambon")
        assertEquals(listOf("Jambon"), result)
    }

    @Test
    fun `faute de frappe simple est corrigée`() {
        val result = OcrTextCorrector.correctText("Jambo")
        assertEquals(listOf("Jambon"), result)
    }

    @Test
    fun `mot court hors dictionnaire n'est pas sur-corigé (régression seuil adaptatif)`() {
        // "Vin" est à distance 2 de "Riz" et "Ail" : sous l'ancien seuil absolu,
        // il était remplacé à tort. Le seuil adaptatif doit le laisser intact.
        val result = OcrTextCorrector.correctText("Vin")
        assertEquals(listOf("Vin"), result)
    }

    @Test
    fun `corrections manuelles OCR connues`() {
        assertEquals(listOf("Tena mini"), OcrTextCorrector.correctText("activia mini"))
        assertEquals(listOf("Saumon fumé"), OcrTextCorrector.correctText("Saumon fines tranches"))
    }

    @Test
    fun `lignes vides filtrées et ordre préservé`() {
        val result = OcrTextCorrector.correctText("\nJambon\n\n  \nLait entier\n")
        assertEquals(listOf("Jambon", "Lait entier"), result)
    }

    @Test
    fun `catégorie déduite du dictionnaire`() {
        assertEquals("Viandes et poissons", OcrTextCorrector.getCategoryName("Jambon blanc"))
        assertEquals("Boissons", OcrTextCorrector.getCategoryName("Bouteille d'eau"))
    }

    @Test
    fun `catégorie insensible aux accents et à la casse`() {
        assertEquals("Produits frais", OcrTextCorrector.getCategoryName("CREME FRAICHE"))
    }

    @Test
    fun `mapping personnalisé prioritaire sur le dictionnaire`() {
        val mappings = mapOf("jambon" to "Ma catégorie")
        assertEquals("Ma catégorie", OcrTextCorrector.getCategoryName("Jambon", mappings))
    }

    @Test
    fun `produit inconnu classé Autres en fin de liste`() {
        // "Autres" est une catégorie réelle, positionnée en dernier
        assertEquals("Autres", OcrTextCorrector.getCategoryName("Objet mystère xyz"))
        assertEquals(
            OcrTextCorrector.CATEGORIES.size - 1,
            OcrTextCorrector.getCategoryRank("Objet mystère xyz")
        )
    }

    @Test
    fun `puce tiret supprimée et capitalisée`() {
        val result = OcrTextCorrector.parseProducts("-  citron")
        assertEquals(1, result.size)
        // "citron" matche "Citrons" du dictionnaire (distance 1) -> pluriel dictionnaire
        assertEquals("Citrons", result[0].name)
        assertEquals(1, result[0].quantity)
    }

    @Test
    fun `puces étoile et point supprimées`() {
        assertEquals("Quinoa", OcrTextCorrector.parseProducts("*quinoa parfumé")[0].name.take(6))
        assertEquals(listOf("Jambon"), OcrTextCorrector.correctText("- Jambon"))
        assertEquals(listOf("Jambon"), OcrTextCorrector.correctText("* Jambon"))
        assertEquals(listOf("Jambon"), OcrTextCorrector.correctText("• Jambon"))
    }

    @Test
    fun `quantité en tête extraite`() {
        val result = OcrTextCorrector.parseProducts("2 pte boites de lentilles")
        assertEquals(1, result.size)
        assertEquals(2, result[0].quantity)
        assertEquals("Pte boites de lentilles", result[0].name)
    }

    @Test
    fun `quantité x5 et X6 extraites`() {
        val sardine = OcrTextCorrector.parseProducts("Sardine x5")[0]
        assertEquals(5, sardine.quantity)
        assertEquals("Sardine", sardine.name.take(7))

        val maq = OcrTextCorrector.parseProducts("Maquereau X6")[0]
        assertEquals(6, maq.quantity)
    }

    @Test
    fun `quantité trailing nue extraite`() {
        val result = OcrTextCorrector.parseProducts("Dosette 30")[0]
        assertEquals(30, result.quantity)
        assertEquals("Dosette", result.name)
    }

    @Test
    fun `unité avec nombre non extraite`() {
        // "Sacs poubelle 30L" finit par L : le nombre fait partie du nom
        val result = OcrTextCorrector.parseProducts("Sacs poubelle 30L")[0]
        assertEquals(1, result.quantity)
        assertEquals("Sacs poubelle 30L", result.name)
    }

    @Test
    fun `séparateurs tiret et slash découpent multi-articles`() {
        val result = OcrTextCorrector.parseProducts("Saucisson - Vinaigrette - chips ?")
        assertEquals(3, result.size)
        assertEquals("Saucisson", result[0].name)
        assertEquals("Vinaigrette", result[1].name)

        val slash = OcrTextCorrector.parseProducts("fruits/tomate/saucisses")
        assertEquals(3, slash.size)
    }

    @Test
    fun `lignes séparateurs ignorées`() {
        assertEquals(0, OcrTextCorrector.parseProducts("---").size)
        assertEquals(0, OcrTextCorrector.parseProducts("___").size)
        assertEquals(
            listOf("Jambon"),
            OcrTextCorrector.correctText("---\n- Jambon\n___")
        )
    }

    @Test
    fun `exemple photo complet`() {
        val input = "-couscous parfumé\n*quinoa parfumé\n2 pte boites de lentilles\nSardine x5"
        val result = OcrTextCorrector.parseProducts(input)
        assertEquals(4, result.size)
        assertEquals(1, result[0].quantity)
        assertEquals(1, result[1].quantity)
        assertEquals(2, result[2].quantity)
        assertEquals(5, result[3].quantity)
    }
}
