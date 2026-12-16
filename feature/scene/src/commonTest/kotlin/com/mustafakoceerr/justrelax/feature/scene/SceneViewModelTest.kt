package com.mustafakoceerr.justrelax.feature.scene

import com.mustafakoceerr.justrelax.core.analytics.EventTypes
import com.mustafakoceerr.justrelax.core.analytics.AnalyticsEvent
import com.mustafakoceerr.justrelax.core.testing.fake.TestAnalyticsHelper
import com.mustafakoceerr.justrelax.core.common.AppError
import com.mustafakoceerr.justrelax.core.common.Resource
import com.mustafakoceerr.justrelax.core.data.repository.InMemorySceneRepository
import com.mustafakoceerr.justrelax.core.model.AppLanguage
import com.mustafakoceerr.justrelax.core.model.SoundCategory
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import com.mustafakoceerr.justrelax.core.testing.fake.FakeLanguageController
import com.mustafakoceerr.justrelax.core.testing.fake.FakePlaybackController
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSleepTimer
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSavedSceneRepository
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.observe
import com.mustafakoceerr.justrelax.core.testing.runMainTest
import com.mustafakoceerr.justrelax.core.testing.testSound
import app.cash.turbine.test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import com.mustafakoceerr.justrelax.core.model.SavedScene
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.playback.timer.TimerStatus
import kotlin.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SceneViewModelTest {

    private val sounds = FakeSoundRepository(
        listOf(
            testSound("rain", localPath = "/sounds/rain.mp3", category = SoundCategory.RAIN)
                .copy(names = mapOf("en" to "Rain", "tr" to "Yağmur")),
            testSound("fire", localPath = "/sounds/fire.mp3"),
            testSound("owl", localPath = "/sounds/owl.ogg", kind = SoundKind.EVENT, defaultFrequency = EventFrequency.RARE),
            testSound("rain_tent", localPath = "/sounds/rain_tent.ogg"),
            testSound("nature_crickets", localPath = "/sounds/nature_crickets.ogg"),
            testSound("rain_thunder", localPath = "/sounds/rain_thunder.ogg", kind = SoundKind.EVENT),
        )
    )
    private val language = FakeLanguageController()
    private val scene = InMemorySceneRepository(sounds)
    private val playback = FakePlaybackController()
    private val savedScenes = FakeSavedSceneRepository()
    private val analytics = TestAnalyticsHelper()
    private val sleepTimer = FakeSleepTimer()

    private suspend fun TestScope.viewModel(): SceneViewModel {
        scene.toggle("rain")
        playback.play()
        return SceneViewModel(
            soundRepository = sounds,
            sceneRepository = scene,
            playbackController = playback,
            savedSceneRepository = savedScenes,
            languageController = language,
            analytics = analytics,
            sleepTimer = sleepTimer,
        ).also {
            observe(it.uiState)
            observe(it.volumes)
            observe(it.timerRemaining)
            observe(it.miniPlayer)
        }
    }

    @Test
    fun stateShowsTheSoundsCurrentlyPlaying() = runMainTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("rain"), viewModel.uiState.value.layers.map { it.soundId })
        assertTrue(viewModel.uiState.value.isPlaying)
        assertTrue(viewModel.uiState.value.isVisible)
    }

    @Test
    fun theMiniPlayerNamesItsSounds_inTheAppLanguage() = runMainTest {
        language.currentLanguage.value = AppLanguage.TURKISH
        val viewModel = viewModel()
        scene.toggle("fire")
        viewModel.miniPlayer.test {
            var state = awaitItem()
            while (state.names.size < 2) state = awaitItem()
            assertEquals(listOf("Yağmur", "fire"), state.names)
        }
    }

    /** Volume drags change the scene many times a second; the mini player must not redraw for them. */
    @Test
    fun theMiniPlayerIgnoresVolumeChanges() = runMainTest {
        val viewModel = viewModel()
        viewModel.miniPlayer.test {
            var state = awaitItem()
            if (!state.isVisible) state = awaitItem()
            assertTrue(state.isVisible)
            assertTrue(state.isPlaying)

            viewModel.changeVolume("rain", 0.3f)
            advanceUntilIdle()
            expectNoEvents()

            viewModel.togglePlayPause()
            assertFalse(awaitItem().isPlaying)
        }
    }

    @Test
    fun togglePlayPause_pausesAndResumesTheMix() = runMainTest {
        val viewModel = viewModel()

        viewModel.togglePlayPause()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isPlaying)

        viewModel.togglePlayPause()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isPlaying)
    }

    @Test
    fun saving_storesTheCurrentScene_closesTheDialog_andConfirms() = runMainTest {
        val viewModel = viewModel()
        viewModel.openSaveDialog()

        viewModel.saveMix("Night")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSaveDialogVisible)
        assertEquals(SceneMessage.Saved("Night"), viewModel.uiState.value.userMessage)
        val saved = savedScenes.scenes.value.single()
        assertEquals("Night", saved.name)
        assertEquals(scene.scene.value, saved.scene)
    }

    @Test
    fun aRejectedName_keepsTheDialogOpen_andExplains() = runMainTest {
        val viewModel = viewModel()
        savedScenes.saveResult = Resource.Error(AppError.SaveMix.NameAlreadyExists())
        viewModel.openSaveDialog()

        viewModel.saveMix("night")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSaveDialogVisible)
        assertEquals(SceneMessage.NameTaken, viewModel.uiState.value.userMessage)
    }

    @Test
    fun theSaveDialog_canStartWithASuggestedName() = runMainTest {
        val viewModel = viewModel()

        viewModel.openSaveDialog("Rainy cafe")
        advanceUntilIdle()
        assertEquals("Rainy cafe", viewModel.uiState.value.saveDialogName)

        viewModel.dismissSaveDialog()
        viewModel.openSaveDialog()
        advanceUntilIdle()
        assertEquals("", viewModel.uiState.value.saveDialogName)
    }

    @Test
    fun theTimersRemainingTime_showsWhileItRunsOrIsPaused() = runMainTest {
        val viewModel = viewModel()
        assertNull(viewModel.timerRemaining.value)

        sleepTimer.start(90)
        advanceUntilIdle()
        assertEquals(90L, viewModel.timerRemaining.value)

        sleepTimer.pause()
        advanceUntilIdle()
        assertEquals(90L, viewModel.timerRemaining.value)

        sleepTimer.cancel()
        advanceUntilIdle()
        assertNull(viewModel.timerRemaining.value)
    }

    @Test
    fun shownMessage_isCleared() = runMainTest {
        val viewModel = viewModel()
        viewModel.saveMix("Night")
        advanceUntilIdle()

        viewModel.onMessageShown()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.userMessage)
    }

    @Test
    fun stopAll_clearsTheScene_andHidesThePlayer() = runMainTest {
        val viewModel = viewModel()

        viewModel.stopAll()
        advanceUntilIdle()

        assertTrue(scene.scene.value.layers.isEmpty())
        assertFalse(viewModel.uiState.value.isVisible)
    }

    // --- The scene panel

    @Test
    fun layers_showTheirNameInTheAppLanguage_icon_andVolume() = runMainTest {
        language.currentLanguage.value = AppLanguage.TURKISH
        val viewModel = viewModel()
        advanceUntilIdle()

        val rain = viewModel.uiState.value.layers.single()
        assertEquals("Yağmur", rain.name)
        assertEquals(SoundCategory.RAIN.defaultIcon, rain.icon)
        assertEquals(0.5f, viewModel.volumes.value["rain"])
        assertNull(rain.frequency)
    }

    @Test
    fun anEventLayer_showsItsFrequency_andItCanBeChanged() = runMainTest {
        val viewModel = viewModel()
        scene.toggle("owl")
        advanceUntilIdle()
        assertEquals(EventFrequency.RARE, viewModel.uiState.value.layers.last().frequency)

        viewModel.changeFrequency("owl", EventFrequency.OFTEN)
        advanceUntilIdle()

        assertEquals(EventFrequency.OFTEN, viewModel.uiState.value.layers.last().frequency)
    }

    @Test
    fun changeVolume_changesTheLayer() = runMainTest {
        val viewModel = viewModel()

        viewModel.changeVolume("rain", 0.9f)
        advanceUntilIdle()

        assertEquals(0.9f, viewModel.volumes.value["rain"])
    }

    @Test
    fun changeVolume_leavesThePanelStateAlone() = runMainTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        val before = viewModel.uiState.value

        viewModel.changeVolume("rain", 0.9f)
        advanceUntilIdle()

        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun remove_takesTheSoundOutOfTheScene() = runMainTest {
        val viewModel = viewModel()
        scene.toggle("fire")

        viewModel.remove("rain")
        advanceUntilIdle()

        assertEquals(listOf("fire"), viewModel.uiState.value.layers.map { it.soundId })
    }

    @Test
    fun aSavedMixIsCountedWithItsSize_butNotItsName() = runMainTest {
        val viewModel = viewModel()

        viewModel.saveMix("Night")
        advanceUntilIdle()
        savedScenes.saveResult = Resource.Error(AppError.SaveMix.NameAlreadyExists())
        viewModel.saveMix("Night")
        advanceUntilIdle()

        assertEquals(listOf(AnalyticsEvent(EventTypes.MIX_SAVED, mapOf("layer_count" to "1"))), analytics.events)
    }

    @Test
    fun startTimer_startsTheSleepTimerForTheScene() = runMainTest {
        val viewModel = viewModel()

        viewModel.startTimer(30 * 60L)
        advanceUntilIdle()

        assertEquals(30 * 60L, viewModel.timerRemaining.value)
        assertTrue(analytics.events.any { it.type == EventTypes.TIMER_STARTED })
    }

    @Test
    fun startTimer_doesNothingWithoutAScene() = runMainTest {
        val viewModel = viewModel()
        viewModel.stopAll()

        viewModel.startTimer(15 * 60L)
        advanceUntilIdle()

        assertNull(viewModel.timerRemaining.value)
    }

    @Test
    fun cancelTimer_stopsTheCountdown() = runMainTest {
        val viewModel = viewModel()
        viewModel.startTimer(60 * 60L)

        viewModel.cancelTimer()
        advanceUntilIdle()

        assertNull(viewModel.timerRemaining.value)
        assertEquals(1, sleepTimer.cancelCount)
    }

    // --- The scene's name

    /** Swaps the scene the helper started with for the "tent_rain" preset's sounds. */
    private suspend fun TestScope.tentRain(): SceneViewModel {
        val viewModel = viewModel()
        scene.toggle("rain")
        listOf("rain_tent", "nature_crickets", "rain_thunder").forEach { scene.toggle(it) }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun aScene_withNoMatch_hasNoName() = runMainTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.miniPlayer.value.presetId)
        assertNull(viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun aScene_withAPresetsSounds_isNamedAfterThePreset() = runMainTest {
        val viewModel = tentRain()

        assertEquals("tent_rain", viewModel.uiState.value.presetId)
        assertEquals("tent_rain", viewModel.miniPlayer.value.presetId)
        assertNull(viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun changingVolume_keepsTheName_butAddingASound_dropsIt() = runMainTest {
        val viewModel = tentRain()

        viewModel.changeVolume("rain_tent", 0.2f)
        advanceUntilIdle()
        assertEquals("tent_rain", viewModel.miniPlayer.value.presetId)

        scene.toggle("fire")
        advanceUntilIdle()
        assertNull(viewModel.miniPlayer.value.presetId)
    }

    private val tentRainLayers = listOf(
        Layer.Bed("rain_tent", 0.7f), Layer.Bed("nature_crickets", 0.3f), Layer.Event("rain_thunder", 0.4f, EventFrequency.RARE),
    )

    private fun saved(name: String, layers: List<Layer>, id: Long = 1) =
        SavedScene(id, name, Instant.DISTANT_PAST, Scene(layers))

    /** The preset's exact levels, as a preset card sets them; the tent rain preset's layers are these. */
    private suspend fun TestScope.playingPresetLevels(): SceneViewModel {
        val viewModel = tentRain()
        tentRainLayers.forEach { scene.setVolume(it.soundId, it.volume) }
        scene.setFrequency("rain_thunder", EventFrequency.RARE)
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun step1_aSavedScene_withTheSameLevelsAndFrequencies_winsOverTheExactPreset() = runMainTest {
        val viewModel = playingPresetLevels()
        savedScenes.scenes.value = listOf(saved("My storm", tentRainLayers.reversed()))
        advanceUntilIdle()

        assertEquals("My storm", viewModel.miniPlayer.value.savedName)
        assertNull(viewModel.miniPlayer.value.presetId)
    }

    @Test
    fun step2_theExactPreset_winsOverASavedSceneWithOtherLevels() = runMainTest {
        val viewModel = playingPresetLevels()
        savedScenes.scenes.value = listOf(saved("My storm", listOf(Layer.Bed("rain_tent", 0.1f), Layer.Bed("nature_crickets", 0.1f), Layer.Event("rain_thunder", 0.1f, EventFrequency.OFTEN))))
        advanceUntilIdle()

        assertEquals("tent_rain", viewModel.miniPlayer.value.presetId)
        assertNull(viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun step3_aSavedScene_withTheSameSounds_beatsAPresetWithOtherLevels_newestFirst() = runMainTest {
        savedScenes.scenes.value = listOf(
            saved("Newer", listOf(Layer.Bed("rain_tent", 0.9f), Layer.Bed("nature_crickets", 0.9f), Layer.Event("rain_thunder", 0.9f, EventFrequency.NORMAL)), id = 2),
            saved("Older", listOf(Layer.Bed("rain_tent", 0.8f), Layer.Bed("nature_crickets", 0.8f), Layer.Event("rain_thunder", 0.8f, EventFrequency.NORMAL)), id = 1),
        )
        val viewModel = tentRain()
        viewModel.changeVolume("rain_tent", 0.2f)
        advanceUntilIdle()

        assertEquals("Newer", viewModel.miniPlayer.value.savedName)
        assertNull(viewModel.miniPlayer.value.presetId)
    }

    @Test
    fun step4_aPresetWithTheSameSounds_isNamedWhenNothingSavedMatches() = runMainTest {
        val viewModel = tentRain()
        viewModel.changeVolume("rain_tent", 0.2f)
        advanceUntilIdle()

        assertEquals("tent_rain", viewModel.miniPlayer.value.presetId)
        assertNull(viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun step5_withNoMatch_thereIsNoName_evenWithSavedScenesOfOtherSounds() = runMainTest {
        val viewModel = viewModel()
        savedScenes.scenes.value = listOf(saved("Other", listOf(Layer.Bed("fire", 0.5f))))
        advanceUntilIdle()

        assertNull(viewModel.miniPlayer.value.presetId)
        assertNull(viewModel.miniPlayer.value.savedName)
    }

    // --- The name sticks while only the levels change

    /** Sets the playing tent rain sounds to exactly [volume] each, thunder at normal frequency. */
    private suspend fun TestScope.setLevels(volume: Float) {
        listOf("rain_tent", "nature_crickets", "rain_thunder").forEach { scene.setVolume(it, volume) }
        scene.setFrequency("rain_thunder", EventFrequency.NORMAL)
        advanceUntilIdle()
    }

    private fun savedTent(name: String, volume: Float, id: Long) = saved(
        name,
        listOf(Layer.Bed("rain_tent", volume), Layer.Bed("nature_crickets", volume), Layer.Event("rain_thunder", volume, EventFrequency.NORMAL)),
        id,
    )

    @Test
    fun a_aPresetKeepsItsName_whenLevelsChange_evenWithASavedSceneOfTheSameSounds() = runMainTest {
        savedScenes.scenes.value = listOf(savedTent("Mine", 0.9f, 1))
        val viewModel = playingPresetLevels()
        assertEquals("tent_rain", viewModel.miniPlayer.value.presetId)

        viewModel.changeVolume("nature_crickets", 0.05f)
        advanceUntilIdle()

        assertEquals("tent_rain", viewModel.miniPlayer.value.presetId)
        assertNull(viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun b_theOlderOfTwoSavedScenes_isNotReplacedByTheNewer_whenLevelsChange() = runMainTest {
        savedScenes.scenes.value = listOf(savedTent("Newer", 0.9f, 2), savedTent("Older", 0.8f, 1))
        val viewModel = tentRain()
        setLevels(0.8f)
        assertEquals("Older", viewModel.miniPlayer.value.savedName)

        viewModel.changeVolume("rain_tent", 0.1f)
        advanceUntilIdle()

        assertEquals("Older", viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun c_anotherSceneWithTheSameSounds_loadedExactly_takesTheName() = runMainTest {
        savedScenes.scenes.value = listOf(savedTent("Newer", 0.9f, 2), savedTent("Older", 0.8f, 1))
        val viewModel = tentRain()
        setLevels(0.8f)
        viewModel.changeVolume("rain_tent", 0.1f)
        advanceUntilIdle()
        assertEquals("Older", viewModel.miniPlayer.value.savedName)

        setLevels(0.9f)

        assertEquals("Newer", viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun d_whenTheSceneGivingTheNameIsDeleted_theRulesApplyAgain() = runMainTest {
        savedScenes.scenes.value = listOf(savedTent("Newer", 0.9f, 2), savedTent("Older", 0.8f, 1))
        val viewModel = tentRain()
        setLevels(0.8f)
        viewModel.changeVolume("rain_tent", 0.1f)
        advanceUntilIdle()
        assertEquals("Older", viewModel.miniPlayer.value.savedName)

        savedScenes.delete(1)
        advanceUntilIdle()

        assertEquals("Newer", viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun e_addingASound_dropsASavedName() = runMainTest {
        savedScenes.scenes.value = listOf(savedTent("Mine", 0.8f, 1))
        val viewModel = tentRain()
        setLevels(0.8f)
        assertEquals("Mine", viewModel.miniPlayer.value.savedName)

        scene.toggle("fire")
        advanceUntilIdle()

        assertNull(viewModel.miniPlayer.value.savedName)
        assertNull(viewModel.miniPlayer.value.presetId)
    }

    @Test
    fun aRenamedSavedScene_showsItsNewName() = runMainTest {
        savedScenes.scenes.value = listOf(savedTent("Mine", 0.8f, 1))
        val viewModel = tentRain()
        setLevels(0.8f)
        viewModel.changeVolume("rain_tent", 0.1f)
        advanceUntilIdle()

        savedScenes.scenes.value = listOf(savedTent("Rainy", 0.8f, 1))
        advanceUntilIdle()

        assertEquals("Rainy", viewModel.miniPlayer.value.savedName)
    }

    @Test
    fun newLayers_neverShowUpWithTheOldName() = runMainTest {
        val viewModel = tentRain()
        val seen = mutableListOf<SceneUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { seen += it } }
        val players = mutableListOf<MiniPlayerUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.miniPlayer.collect { players += it } }
        assertEquals("tent_rain", seen.last().presetId)

        scene.toggle("fire")
        advanceUntilIdle()

        assertNull(seen.last().presetId)
        assertTrue(seen.none { state -> state.layers.any { it.soundId == "fire" } && state.presetId != null })
        assertTrue(players.none { it.names.contains("fire") && it.presetId != null })
    }

    // --- The sleep timer

    @Test
    fun startTimer_keepsToTheLongestLength() = runMainTest {
        val viewModel = viewModel()

        viewModel.startTimer(100_000L * 60)
        advanceUntilIdle()

        assertEquals(SleepTimerLimits.MAX_MINUTES * 60L, viewModel.timerRemaining.value)
    }

    @Test
    fun extendTimer_adds15Minutes_toWhatIsLeft() = runMainTest {
        val viewModel = viewModel()
        viewModel.startTimer(30 * 60L)
        sleepTimer.state.value = sleepTimer.state.value.copy(remainingSeconds = 10 * 60L)

        viewModel.extendTimer()
        advanceUntilIdle()

        assertEquals(25 * 60L, viewModel.timerRemaining.value)
        assertEquals(TimerStatus.RUNNING, sleepTimer.state.value.status)
    }

    @Test
    fun extendTimer_neverPassesTheLongestLength() = runMainTest {
        val viewModel = viewModel()
        viewModel.startTimer(SleepTimerLimits.MAX_MINUTES * 60L - 60)

        viewModel.extendTimer()
        advanceUntilIdle()

        assertEquals(SleepTimerLimits.MAX_MINUTES * 60L, viewModel.timerRemaining.value)
    }

    @Test
    fun extendTimer_doesNothingWithoutATimer() = runMainTest {
        val viewModel = viewModel()

        viewModel.extendTimer()
        advanceUntilIdle()

        assertNull(viewModel.timerRemaining.value)
    }

    @Test
    fun extendTimer_keepsAPausedTimerPaused() = runMainTest {
        val viewModel = viewModel()
        viewModel.startTimer(10 * 60L)
        sleepTimer.pause()

        viewModel.extendTimer()
        advanceUntilIdle()

        assertEquals(25 * 60L, viewModel.timerRemaining.value)
        assertEquals(TimerStatus.PAUSED, sleepTimer.state.value.status)
    }
}
