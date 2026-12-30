package com.sanzenkai.mangatracker.core.domain.model

import java.text.Normalizer
import java.util.Locale

object MangaTitleSimilarity {
    fun areSimilar(first: String, second: String): Boolean {
        val left = normalize(first)
        val right = normalize(second)
        if (left.isEmpty() || right.isEmpty()) return false
        if (left == right) return true
        if (minOf(left.length, right.length) < 6) return false

        val shorter = minOf(left, right, compareBy(String::length))
        val longer = maxOf(left, right, compareBy(String::length))
        if (longer.contains(shorter) && shorter.length.toDouble() / longer.length >= 0.72) {
            return true
        }

        val leftTokens = left.split(' ').toSet()
        val rightTokens = right.split(' ').toSet()
        val sharedTokens = leftTokens.intersect(rightTokens).size
        val tokenDice = 2.0 * sharedTokens / (leftTokens.size + rightTokens.size)
        if (minOf(leftTokens.size, rightTokens.size) >= 2 && tokenDice >= 0.8) {
            return true
        }

        val leftBigrams = left.windowed(2).toSet()
        val rightBigrams = right.windowed(2).toSet()
        val sharedBigrams = leftBigrams.intersect(rightBigrams).size
        val bigramDice = 2.0 * sharedBigrams / (leftBigrams.size + rightBigrams.size)
        return bigramDice >= 0.82
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(DIACRITIC_MARKS, "")
            .lowercase(Locale.ROOT)
            .replace(NON_ALPHANUMERIC, " ")
            .trim()
            .replace(MULTIPLE_SPACES, " ")

    private val DIACRITIC_MARKS = Regex("\\p{M}+")
    private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")
    private val MULTIPLE_SPACES = Regex("\\s+")
}
