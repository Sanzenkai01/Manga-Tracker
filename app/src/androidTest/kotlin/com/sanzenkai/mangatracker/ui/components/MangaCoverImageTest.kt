package com.sanzenkai.mangatracker.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MangaCoverImageTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun coverImageDoesNotPlaceAnActionOverTheImage() {
        val contentDescription = InstrumentationRegistry.getInstrumentation()
            .targetContext
            .getString(R.string.manga_change_cover)

        composeRule.setContent {
            MaterialTheme {
                MangaCoverImage(
                    title = "Test manga",
                    imageUri = null,
                )
            }
        }

        composeRule.onAllNodesWithContentDescription(contentDescription).assertCountEquals(0)
    }
}
