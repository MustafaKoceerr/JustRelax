package com.mustafakoceerr.justrelax.feature.home

import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.feature.saved.SavedMixItem
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h900dp")
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val groups = PresetScenes.all.groupBy { it.mood }.map { (mood, presets) -> PresetGroup(mood, presets) }
    private val tapped = mutableListOf<String>()
    private val deleted = mutableListOf<Long>()

    private fun show(state: HomeUiState, saved: List<SavedMixItem> = emptyList()) {
        compose.setContent {
            HomeScreen(
                uiState = state,
                saved = saved,
                onOpenSettings = {},
                onPresetClick = { tapped += it },
                onSavedClick = {},
                onSavedDelete = { deleted += it },
                footer = { Text("footer") },
            )
        }
    }

    private fun card(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().config

    @Test
    fun thePlayingCard_saysSo_andOffersToPause() {
        show(HomeUiState(groups = groups, current = CurrentPreset("tent_rain", isPlaying = true)))

        val card = card(HomeTestTags.preset("tent_rain"))
        assertEquals("Playing", card.getOrNull(SemanticsProperties.StateDescription))
        assertEquals("Pause", card.getOrNull(SemanticsActions.OnClick)?.label)
    }

    @Test
    fun aPausedCard_offersToResume_andAnotherCard_toPlay() {
        show(HomeUiState(groups = groups, current = CurrentPreset("tent_rain", isPlaying = false)))

        assertEquals("Paused", card(HomeTestTags.preset("tent_rain")).getOrNull(SemanticsProperties.StateDescription))
        assertEquals("Resume", card(HomeTestTags.preset("tent_rain")).getOrNull(SemanticsActions.OnClick)?.label)
        assertEquals(null, card(HomeTestTags.preset("winter_sea")).getOrNull(SemanticsProperties.StateDescription))
        assertEquals("Play", card(HomeTestTags.preset("winter_sea")).getOrNull(SemanticsActions.OnClick)?.label)
    }

    @Test
    fun tappingACard_reportsItsPreset() {
        show(HomeUiState(groups = groups))

        compose.onNodeWithTag(HomeTestTags.preset("winter_sea")).performClick()

        assertEquals(listOf("winter_sea"), tapped)
    }

    @Test
    fun withoutSavedScenes_theirSectionIsNotShown_butTheFooterIs() {
        show(HomeUiState(groups = groups))

        assertEquals(0, compose.onAllNodesWithTextCount("Your scenes"))
        compose.onNodeWithTag(HomeTestTags.GRID).performScrollToNode(hasText("footer"))
        compose.onNodeWithText("footer").assertIsDisplayed()
    }

    @Test
    fun aSavedScene_isListedFirst_andCanBeDeletedFromTalkBack() {
        val mix = SavedMixItem(id = 3, title = "My night", date = Instant.DISTANT_PAST, icons = emptyList(), soundNames = emptyList())
        show(HomeUiState(groups = groups, currentSaved = CurrentSaved(3, isPlaying = true)), saved = listOf(mix))

        compose.onNodeWithText("Your scenes").assertIsDisplayed()
        val card = card(HomeTestTags.saved(3))
        assertEquals("Playing", card.getOrNull(SemanticsProperties.StateDescription))
        card.getOrNull(SemanticsActions.CustomActions)!!.single { it.label == "Delete" }.action()
        assertEquals(listOf(3L), deleted)
    }

    @Test
    fun aPausedSavedScene_saysSo_andOffersToResume() {
        val mix = SavedMixItem(id = 3, title = "My night", date = Instant.DISTANT_PAST, icons = emptyList(), soundNames = emptyList())
        show(HomeUiState(groups = groups, currentSaved = CurrentSaved(3, isPlaying = false)), saved = listOf(mix))

        val card = card(HomeTestTags.saved(3))
        assertEquals("Paused", card.getOrNull(SemanticsProperties.StateDescription))
        assertEquals("Resume", card.getOrNull(SemanticsActions.OnClick)?.label)
    }

    @Test
    fun theGroupsComeInTheGivenOrder() {
        val night = listOf(SceneMood.SLEEP, SceneMood.UNWIND, SceneMood.FOCUS).map { mood -> groups.single { it.mood == mood } }
        show(HomeUiState(groups = night))

        compose.onNodeWithText("Sleep").assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.GRID).performScrollToNode(hasTestTag(HomeTestTags.preset("late_office")))
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().size
}
