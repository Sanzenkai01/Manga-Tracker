package com.sanzenkai.mangatracker.core.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaTitleSimilarityTest {
    @Test
    fun matchesTitlesIgnoringAccentsCaseAndPunctuation() {
        assertTrue(MangaTitleSimilarity.areSimilar("Árvore Azul!", "arvore azul"))
    }

    @Test
    fun catchesSmallTyposButRejectsShortOrUnrelatedNames() {
        assertTrue(MangaTitleSimilarity.areSimilar("Demon Slayer", "Demon Slayers"))
        assertFalse(MangaTitleSimilarity.areSimilar("Solo", "Sola"))
        assertFalse(MangaTitleSimilarity.areSimilar("Demon Slayer", "One Piece"))
    }
}
