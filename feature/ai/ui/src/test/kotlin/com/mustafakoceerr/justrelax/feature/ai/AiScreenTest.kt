package com.mustafakoceerr.justrelax.feature.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
    private var prompt by mutableStateOf("")

    private fun show() {
        compose.setContent {
            AiScreen(
                uiState = AiUiState(prompt = prompt),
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

    /** The ViewModel's copy of the prompt comes back a moment after the edit. */
    @Test
    fun typingFasterThanThePromptComesBack_keepsTheLetters() {
        show()
        val field = compose.onNode(hasSetTextAction())

        field.performTextInput("storm")
        field.performTextInput("y")
        prompt = "storm"
        compose.waitForIdle()
        field.performTextInput(" night")
        field.assertTextEquals("stormy night")

        prompt = "stormy night"
        compose.waitForIdle()
        prompt = "Rainforest"
        field.assertTextEquals("Rainforest")
    }
}
