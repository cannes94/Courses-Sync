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
}
