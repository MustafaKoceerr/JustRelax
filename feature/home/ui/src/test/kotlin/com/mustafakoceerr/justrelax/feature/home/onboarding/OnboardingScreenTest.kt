package com.mustafakoceerr.justrelax.feature.home.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.presentation.testing.TestTags
import com.mustafakoceerr.justrelax.feature.home.HomeTestTags
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h900dp")
class OnboardingScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val choices = SceneMood.entries.map { mood -> PresetScenes.all.first { it.mood == mood } }
    private val chosen = mutableListOf<String>()
    private var skips = 0

    /** The level bars on the second page never rest, so the clock is moved by hand. */
    private fun show(state: OnboardingUiState = OnboardingUiState(choices)) {
        compose.mainClock.autoAdvance = false
        compose.setContent { OnboardingScreen(uiState = state, onChoose = { chosen += it }, onSkip = { skips++ }) }
        settle()
    }

    private fun settle() = compose.mainClock.advanceTimeBy(1_500)

    private fun next() {
        compose.onNodeWithText("Next").performClick()
        settle()
    }

    @Test
    fun nextLeadsToTheQuestion_andAnAnswerIsReported() {
        show()
        compose.onNodeWithText("Tap a scene and relax").assertIsDisplayed()

        next()
        compose.onNodeWithText("Make it yours").assertIsDisplayed()

        next()
        compose.onNodeWithText("What do you need right now?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Page 3 of 3").assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.choice("rainy_cafe")).performScrollTo().performClick()

        assertEquals(listOf("rainy_cafe"), chosen)
    }

    @Test
    fun theFirstPageCanBeSkipped() {
        show()

        compose.onNodeWithTag(TestTags.ONBOARDING_SKIP).performClick()

        assertEquals(1, skips)
    }

    @Test
    fun theLastPageOpensTheAppWithoutASound() {
        show()
        next()
        next()

        compose.onNodeWithText("Just look around").performClick()

        assertEquals(1, skips)
    }

    @Test
    fun whileASceneStarts_noOtherCanBeChosen() {
        show(OnboardingUiState(choices, startingId = "tent_rain"))
        next()
        next()

        compose.onNodeWithTag(HomeTestTags.choice("rainy_cafe")).assertIsNotEnabled()
    }
}
