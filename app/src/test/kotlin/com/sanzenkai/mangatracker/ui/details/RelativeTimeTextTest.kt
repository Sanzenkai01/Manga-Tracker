package com.sanzenkai.mangatracker.ui.details

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class RelativeTimeTextTest {
    @Test
    fun lowercasesCapitalizedPortugueseRelativeTime() {
        assertEquals(
            "há 1 minuto",
            "Há 1 minuto".lowercaseInitialCharacter(Locale.forLanguageTag("pt-BR")),
        )
    }

    @Test
    fun leavesNumericFirstCharacterUnchanged() {
        assertEquals(
            "1 minute ago",
            "1 minute ago".lowercaseInitialCharacter(Locale.US),
        )
    }
}
