package com.mustafakoceerr.justrelax.navigation

import androidx.compose.runtime.saveable.SaverScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MainTabStateTest {

    @Test
    fun startsOnScenes() {
        assertEquals(MainTab.HOME, MainTabState().selected)
    }

    @Test
    fun selectingATab_makesItCurrent() {
        val state = MainTabState()

        state.select(MainTab.AI)

        assertEquals(MainTab.AI, state.selected)
    }

    @Test
    fun theBarHasThreeTabs_scenesSoundsAndAi() {
        // Freesound and My sounds open from the sounds tab; the sleep timer is in the scene panel.
        assertEquals(listOf(MainTab.HOME, MainTab.LIBRARY, MainTab.AI), MainTab.entries)
    }

    @Test
    fun backOnSounds_returnsToScenes() {
        val state = MainTabState(MainTab.LIBRARY)

        assertTrue(state.onBack())
        assertEquals(MainTab.HOME, state.selected)
    }

    @Test
    fun backOnAi_returnsToScenes() {
        val state = MainTabState(MainTab.AI)

        val handled = state.onBack()

        assertTrue(handled)
        assertEquals(MainTab.HOME, state.selected)
    }

    @Test
    fun backOnScenes_isNotHandled_soTheAppCanExit() {
        val state = MainTabState()

        assertFalse(state.onBack())
        assertEquals(MainTab.HOME, state.selected)
    }

    @Test
    fun backIsOnlyInterceptedAwayFromScenes() {
        assertFalse(MainTabState(MainTab.HOME).interceptsBack)
        assertTrue(MainTabState(MainTab.AI).interceptsBack)
    }

    @Test
    fun aSelectedTabIsRestoredByName() {
        val saved = with(MainTabState.Saver) { SaverScope { true }.save(MainTabState(MainTab.LIBRARY)) }

        assertEquals(MainTab.LIBRARY, MainTabState.Saver.restore(saved!!)?.selected)
    }

    @Test
    fun aTabFromAnEarlierVersion_restoresAsScenes() {
        for (old in listOf("MIXER", "DISCOVER", "SAVED")) {
            assertEquals(MainTab.HOME, MainTabState.Saver.restore(old)?.selected)
        }
    }
}
