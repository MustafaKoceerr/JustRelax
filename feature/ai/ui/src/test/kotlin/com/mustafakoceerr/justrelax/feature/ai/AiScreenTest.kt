package com.mustafakoceerr.justrelax.feature.ai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h900dp")
class AiScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var privacyOpened = 0
    private val sent = mutableListOf<String>()

    private fun show() {
        compose.setContent {
            AiScreen(
                uiState = AiUiState(),
                volumeOf = { 0.5f },
                onPromptChange = {},
                onGenerateMix = {},
                onSuggestionClick = { sent += it },
                onRegenerate = {},
                onOpenPrivacyPolicy = { privacyOpened++ },
                onClearMix = {},
                onSoundClick = {},
                onVolumeChange = { _, _ -> },
                onFrequencyChange = { _: String, _: EventFrequency -> },
                onSave = {},
            )
        }
    }

    @Test
    fun theOpenAiNotice_isOnScreenBeforeAnythingIsTapped() {
        show()

        compose.onNodeWithText("What you write and the names of your sounds", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Privacy", substring = true).assertIsDisplayed()
    }

    @Test
    fun tappingTheNotice_opensThePrivacyPolicy() {
        show()

        compose.onNodeWithText("What you write and the names of your sounds", substring = true).performClick()

        assertEquals(1, privacyOpened)
    }

    @Test
    fun theSuggestions_areNotTheReadyMadeScenes() {
        show()

        compose.onNodeWithText("By the fireplace with a cat").assertIsDisplayed()
        compose.onNodeWithText("Deep Sleep").assertDoesNotExist()
    }
}
