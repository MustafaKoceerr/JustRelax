package com.mustafakoceerr.justrelax.feature.home.onboarding

import com.mustafakoceerr.justrelax.core.data.repository.InMemorySceneRepository
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import com.mustafakoceerr.justrelax.core.playback.ScenePlayer
import com.mustafakoceerr.justrelax.core.testing.fake.FakeAppSetupRepository
import com.mustafakoceerr.justrelax.core.testing.fake.FakePlaybackController
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.runMainTest
import com.mustafakoceerr.justrelax.core.testing.testSound
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingViewModelTest {

    private val setup = FakeAppSetupRepository()
    private val playback = FakePlaybackController()
    private val sounds = FakeSoundRepository(
        listOf(
            testSound("rain_tent", localPath = "/sounds/rain_tent.ogg"),
            testSound("nature_crickets", localPath = "/sounds/nature_crickets.ogg"),
            testSound("rain_thunder", localPath = "/sounds/rain_thunder.ogg", kind = SoundKind.EVENT),
        ),
    )

    private val scenes = InMemorySceneRepository(sounds)

    private fun viewModel() = OnboardingViewModel(setup, ScenePlayer(scenes, sounds, playback))

    @Test
    fun itOffersOneScenePerMood() = runMainTest {
        assertEquals(SceneMood.entries, viewModel().uiState.value.choices.map { it.mood })
    }

    @Test
    fun choosingAMood_playsItsScene_andOpensTheApp() = runMainTest {
        val viewModel = viewModel()

        viewModel.choose("tent_rain")
        advanceUntilIdle()

        assertEquals(setOf("rain_tent", "nature_crickets", "rain_thunder"), scenes.scene.value.layers.map { it.soundId }.toSet())
        assertTrue(playback.isPlaying.value)
        assertTrue(setup.isOnboardingDone.value)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun skipping_opensTheAppSilent_andIsRemembered() = runMainTest {
        val viewModel = viewModel()

        viewModel.skip()
        advanceUntilIdle()

        assertTrue(scenes.scene.value.layers.isEmpty())
        assertFalse(playback.isPlaying.value)
        assertTrue(setup.isOnboardingDone.value)
        assertTrue(viewModel.uiState.value.isDone)
    }

    /** None of the café's sounds are on the device and they cannot be fetched. */
    @Test
    fun aSceneThatCannotStart_keepsTheQuestionOpen() = runMainTest {
        val viewModel = viewModel()

        viewModel.choose("rainy_cafe")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.hasPlayFailed)
        assertNull(state.startingId)
        assertFalse(state.isDone)
        assertFalse(setup.isOnboardingDone.value)
    }
}
