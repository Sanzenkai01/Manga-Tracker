package com.sanzenkai.mangatracker.ui.details

import java.util.Locale

internal fun String.lowercaseInitialCharacter(locale: Locale): String =
    replaceFirstChar { character -> character.lowercase(locale) }
