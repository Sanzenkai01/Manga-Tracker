package com.sanzenkai.mangatracker.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MangaCoverImageTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun changeCoverButtonEmitsTheSelectionAction() {
        var selectionRequested = false
        val contentDescription = InstrumentationRegistry.getInstrumentation()
            .targetContext
            .getString(R.string.manga_change_cover)

        composeRule.setContent {
            MaterialTheme {
                MangaCoverImage(
                    title = "Test manga",
                    imageUri = null,
                    onChangeCover = { selectionRequested = true },
                )
            }
        }

        composeRule.onNodeWithContentDescription(contentDescription).performClick()
        composeRule.runOnIdle { assertTrue(selectionRequested) }
    }
}
