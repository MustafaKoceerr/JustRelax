package com.mustafakoceerr.justrelax.feature.home

import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.core.data.repository.InMemorySceneRepository
import com.mustafakoceerr.justrelax.core.model.SavedScene
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import com.mustafakoceerr.justrelax.core.playback.ScenePlayer
import com.mustafakoceerr.justrelax.core.testing.fake.FakeClock
import com.mustafakoceerr.justrelax.core.testing.fake.FakePlaybackController
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSavedSceneRepository
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.observe
import com.mustafakoceerr.justrelax.core.testing.runMainTest
import com.mustafakoceerr.justrelax.core.testing.testSound
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class HomeViewModelTest {

    // Tent in the rain: rain_tent, nature_crickets and rain_thunder. Night train: travel_train,
    // rain_window and city_bells. Rainy café: city_cafe, rain_window and asmr_page_turn.
    private val sounds = FakeSoundRepository(
        listOf(
            testSound("rain_tent", localPath = "/sounds/rain_tent.ogg"),
            testSound("nature_crickets", localPath = "/sounds/nature_crickets.ogg"),
            testSound("rain_thunder", localPath = "/sounds/rain_thunder.ogg", kind = SoundKind.EVENT),
            testSound("travel_train", localPath = "/sounds/travel_train.ogg"),
            testSound("rain_window", localPath = "/sounds/rain_window.ogg"),
            testSound("city_cafe", localPath = "/sounds/city_cafe.ogg"),
        ),
    )
    private val scenes = InMemorySceneRepository(sounds)
    private val playback = FakePlaybackController()
    private val saved = FakeSavedSceneRepository()
    private val clock = FakeClock(at(hour = 10))
    private var timeZone: TimeZone = TimeZone.UTC

    private fun at(hour: Int, zone: TimeZone = TimeZone.UTC) = LocalDateTime(2026, 12, 17, hour, 30).toInstant(zone)

    private fun TestScope.viewModel() = HomeViewModel(
        sceneRepository = scenes,
        playbackController = playback,
        savedSceneRepository = saved,
        scenePlayer = ScenePlayer(scenes, sounds, playback),
        clock = clock,
        timeZone = { timeZone },
    ).also { observe(it.uiState) }

    private fun HomeViewModel.moods() = uiState.value.groups.map { it.mood }
    private fun ids() = scenes.scene.value.layers.map { it.soundId }.toSet()

    private val tentSounds = Scene(listOf(Layer.Bed("rain_tent", 0.5f), Layer.Bed("nature_crickets", 0.5f), Layer.Event("rain_thunder", 0.5f, EventFrequency.RARE)))

    private fun savedScene(id: Long, scene: Scene = tentSounds) =
        SavedScene(id = id, name = "Mine $id", createdAt = Instant.DISTANT_PAST, scene = scene)

    private fun tap(viewModel: HomeViewModel, savedId: Long) = viewModel.onSavedClick(savedId)

    @Test
    fun everyPresetIsListed_once_inItsGroup() = runMainTest {
        val groups = viewModel().uiState.value.groups

        val all = groups.flatMap { group -> group.presets.onEach { assertEquals(group.mood, it.mood) } }
        assertEquals(19, all.size)
        assertEquals(all.size, all.map { it.id }.distinct().size)
    }

    @Test
    fun inTheDay_focusComesFirst_thenUnwind_thenSleep() = runMainTest {
        clock.current = at(hour = 5)
        assertEquals(listOf(SceneMood.FOCUS, SceneMood.UNWIND, SceneMood.SLEEP), viewModel().moods())
        clock.current = at(hour = 20)
        assertEquals(listOf(SceneMood.FOCUS, SceneMood.UNWIND, SceneMood.SLEEP), viewModel().moods())
    }

    @Test
    fun atNight_sleepComesFirst_thenUnwind_thenFocus() = runMainTest {
        for (hour in listOf(21, 23, 0, 4)) {
            clock.current = at(hour)
            assertEquals(listOf(SceneMood.SLEEP, SceneMood.UNWIND, SceneMood.FOCUS), viewModel().moods(), "at $hour")
        }
    }

    @Test
    fun theHourIsReadInTheDevicesTimeZone() = runMainTest {
        timeZone = TimeZone.of("Asia/Tokyo")
        clock.current = at(hour = 22, zone = timeZone)

        val viewModel = viewModel()

        assertEquals(SceneMood.SLEEP, viewModel.moods().first())
        assertEquals(Greeting.NIGHT, viewModel.uiState.value.greeting)
    }

    @Test
    fun theGreeting_followsTheHour() {
        assertEquals(Greeting.MORNING, greetingAt(5))
        assertEquals(Greeting.MORNING, greetingAt(11))
        assertEquals(Greeting.AFTERNOON, greetingAt(12))
        assertEquals(Greeting.AFTERNOON, greetingAt(16))
        assertEquals(Greeting.EVENING, greetingAt(17))
        assertEquals(Greeting.EVENING, greetingAt(21))
        assertEquals(Greeting.NIGHT, greetingAt(22))
        assertEquals(Greeting.NIGHT, greetingAt(4))
    }

    @Test
    fun aChangedClock_doesNotReorderTheOpenScreen_untilItIsOpenedAgain() = runMainTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        clock.current = at(hour = 23)
        advanceUntilIdle()
        assertEquals(SceneMood.FOCUS, viewModel.moods().first())
        assertEquals(Greeting.MORNING, viewModel.uiState.value.greeting)

        viewModel.refreshTime()
        advanceUntilIdle()
        assertEquals(SceneMood.SLEEP, viewModel.moods().first())
        assertEquals(Greeting.NIGHT, viewModel.uiState.value.greeting)
    }

    @Test
    fun tappingAPreset_playsItsScene_andMarksItPlaying() = runMainTest {
        val viewModel = viewModel()

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()

        assertEquals(setOf("rain_tent", "nature_crickets", "rain_thunder"), ids())
        assertTrue(playback.isPlaying.value)
        assertEquals(CurrentPreset("tent_rain", isPlaying = true), viewModel.uiState.value.current)
        assertNull(viewModel.uiState.value.preparingId)
    }

    @Test
    fun whilePreparing_theCardIsShownAsPreparing() = runMainTest {
        val gate = CompletableDeferred<Boolean>()
        sounds.sounds.value = sounds.sounds.value.map { if (it.id == "rain_tent") testSound("rain_tent") else it }
        sounds.onDownload = { gate.await() }
        val viewModel = viewModel()

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertEquals("tent_rain", viewModel.uiState.value.preparingId)
        assertNull(viewModel.uiState.value.current)

        gate.complete(true)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.preparingId)
        assertEquals("tent_rain", viewModel.uiState.value.current?.id)
    }

    @Test
    fun tappingThePlayingPreset_pausesIt_andTappingAgainResumes_keepingTheUsersLevels() = runMainTest {
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        scenes.setVolume("rain_tent", 0.2f)

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertFalse(playback.isPlaying.value)
        assertEquals(CurrentPreset("tent_rain", isPlaying = false), viewModel.uiState.value.current)

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertTrue(playback.isPlaying.value)
        assertEquals(0.2f, scenes.scene.value.layer("rain_tent")?.volume)
    }

    @Test
    fun aScenePlayingWithAPresetsSounds_marksThatPreset_whateverItsLevels() = runMainTest {
        scenes.replaceWith(Scene(listOf(Layer.Bed("rain_tent", 0.1f), Layer.Bed("nature_crickets", 0.9f), Layer.Event("rain_thunder", 0.2f, EventFrequency.RARE))))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(CurrentPreset("tent_rain", isPlaying = false), viewModel.uiState.value.current)

        playback.play()
        advanceUntilIdle()
        assertEquals(CurrentPreset("tent_rain", isPlaying = true), viewModel.uiState.value.current)

        scenes.toggle("nature_crickets")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.current)
    }

    @Test
    fun aPresetWithSoundsThatCouldNotBePrepared_staysTheChosenCard() = runMainTest {
        // city_bells is not in the catalog, so Night train plays without it.
        val viewModel = viewModel()

        viewModel.onPresetClick("night_train")
        advanceUntilIdle()

        assertEquals(setOf("travel_train", "rain_window"), ids())
        assertEquals(CurrentPreset("night_train", isPlaying = true), viewModel.uiState.value.current)
    }

    @Test
    fun aPresetThatCannotPlay_showsAMessage_andLeavesThePlayingSceneAlone() = runMainTest {
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()

        viewModel.onPresetClick("night_flight")
        advanceUntilIdle()

        assertEquals(HomeMessage.PlayFailed, viewModel.uiState.value.message)
        assertEquals(CurrentPreset("tent_rain", isPlaying = true), viewModel.uiState.value.current)
        assertNull(viewModel.uiState.value.preparingId)

        viewModel.onMessageShown()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun quickTaps_theLastOneWins() = runMainTest {
        val gate = CompletableDeferred<Boolean>()
        sounds.sounds.value = sounds.sounds.value.map { if (it.id == "rain_tent") testSound("rain_tent") else it }
        sounds.onDownload = { gate.await() }
        val viewModel = viewModel()

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        viewModel.onPresetClick("night_train")
        advanceUntilIdle()
        gate.complete(true)
        advanceUntilIdle()

        assertEquals(setOf("travel_train", "rain_window"), ids())
        assertEquals("night_train", viewModel.uiState.value.current?.id)
        assertNull(viewModel.uiState.value.preparingId)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun aSceneHoldingOnlySomeOfAPresetsSounds_isNotThatPreset_soATapPlaysIt() = runMainTest {
        // The user turned on just the rain in the Sounds tab.
        scenes.toggle("rain_window")
        playback.play()
        val viewModel = viewModel()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.current)

        viewModel.onPresetClick("rainy_cafe")
        advanceUntilIdle()

        assertEquals(setOf("city_cafe", "rain_window"), ids())
        assertTrue(playback.isPlaying.value)
        assertEquals(CurrentPreset("rainy_cafe", isPlaying = true), viewModel.uiState.value.current)
    }

    @Test
    fun aPresetThatCannotPlay_givesTheMarkBackToTheCardThatHadIt() = runMainTest {
        saved.scenes.value = listOf(savedScene(5))
        val viewModel = viewModel()
        advanceUntilIdle() // a saved card is on screen only once the saved scenes are loaded
        tap(viewModel, 5)
        advanceUntilIdle()
        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)

        viewModel.onPresetClick("night_flight")
        advanceUntilIdle()

        assertEquals(HomeMessage.PlayFailed, viewModel.uiState.value.message)
        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)
        assertNull(viewModel.uiState.value.current)
    }

    @Test
    fun aSavedSceneWithThePlayingSounds_isMarked_andATapPausesAndResumesIt_keepingTheLevels() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, Scene(listOf(Layer.Bed("travel_train", 0.5f)))))
        val viewModel = viewModel()
        advanceUntilIdle() // a saved card is on screen only once the saved scenes are loaded
        tap(viewModel, 5)
        advanceUntilIdle()
        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)
        scenes.setVolume("travel_train", 0.2f)

        tap(viewModel, 5)
        advanceUntilIdle()
        assertFalse(playback.isPlaying.value)
        assertEquals(CurrentSaved(5, isPlaying = false), viewModel.uiState.value.currentSaved)

        tap(viewModel, 5)
        advanceUntilIdle()
        assertTrue(playback.isPlaying.value)
        assertEquals(0.2f, scenes.scene.value.layer("travel_train")?.volume)
        assertEquals(2, playback.playCount, "played afresh once, then resumed")
    }

    @Test
    fun aSavedSceneThatIsNotInThePlayer_isPlayedAfresh() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, Scene(listOf(Layer.Bed("travel_train", 0.5f)))))
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()

        tap(viewModel, 5)
        advanceUntilIdle()

        assertEquals(2, playback.playCount)
        assertEquals(setOf("travel_train"), ids())
        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)
        assertNull(viewModel.uiState.value.current)
    }

    @Test
    fun withTheSameSounds_thePresetOrSavedCardTappedLast_isTheOnlyOneMarked() = runMainTest {
        saved.scenes.value = listOf(savedScene(7), savedScene(8))
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertEquals("tent_rain", viewModel.uiState.value.current?.id)
        assertNull(viewModel.uiState.value.currentSaved)

        tap(viewModel, 8)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.current)
        assertEquals(8L, viewModel.uiState.value.currentSaved?.id)

        tap(viewModel, 7)
        advanceUntilIdle()
        assertEquals(7L, viewModel.uiState.value.currentSaved?.id)

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertEquals("tent_rain", viewModel.uiState.value.current?.id)
        assertNull(viewModel.uiState.value.currentSaved)
    }

    @Test
    fun onANewStart_theRestoredPausedScene_marksItsPresetPaused_andATapResumesIt() = runMainTest {
        // A new process: no tap remembered, the last scene came back paused.
        scenes.replaceWith(Scene(listOf(Layer.Bed("rain_tent", 0.3f), Layer.Bed("nature_crickets", 0.6f), Layer.Event("rain_thunder", 0.2f, EventFrequency.RARE))))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(CurrentPreset("tent_rain", isPlaying = false), viewModel.uiState.value.current)

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()

        assertTrue(playback.isPlaying.value)
        assertEquals(1, playback.playCount)
        assertEquals(0.3f, scenes.scene.value.layer("rain_tent")?.volume)
    }

    @Test
    fun onANewStart_aRestoredSceneMatchingOnlyASavedOne_marksItPaused() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, Scene(listOf(Layer.Bed("travel_train", 0.4f)))))
        scenes.replaceWith(Scene(listOf(Layer.Bed("travel_train", 0.1f))))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(CurrentSaved(5, isPlaying = false), viewModel.uiState.value.currentSaved)
        tap(viewModel, 5)
        advanceUntilIdle()
        assertTrue(playback.isPlaying.value)
        assertEquals(1, playback.playCount, "resumed, not played afresh")
        assertEquals(0.1f, scenes.scene.value.layer("travel_train")?.volume)
    }

    private val tentPreset = PresetScenes.all.single { it.id == "tent_rain" }.scene
    private val tentChanged = Scene(listOf(Layer.Bed("rain_tent", 0.2f), Layer.Bed("nature_crickets", 0.6f), Layer.Event("rain_thunder", 0.4f, EventFrequency.RARE)))

    @Test
    fun onANewStart_aPresetSavedWithChangedLevels_isTheSavedCard_whenTheSceneIsExactlyThat() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, tentChanged))
        scenes.replaceWith(Scene(tentChanged.layers.reversed()))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(CurrentSaved(5, isPlaying = false), viewModel.uiState.value.currentSaved)
        assertNull(viewModel.uiState.value.current)
    }

    @Test
    fun onANewStart_anUnchangedPreset_isThePresetCard_evenWithASavedSceneOfTheSameSounds() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, tentChanged))
        scenes.replaceWith(tentPreset)
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(CurrentPreset("tent_rain", isPlaying = false), viewModel.uiState.value.current)
        assertNull(viewModel.uiState.value.currentSaved)
    }

    @Test
    fun onANewStart_aSavedSceneExactlyLikeThePreset_comesBeforeThePreset() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, tentPreset))
        scenes.replaceWith(tentPreset)
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(CurrentSaved(5, isPlaying = false), viewModel.uiState.value.currentSaved)
        assertNull(viewModel.uiState.value.current)
    }

    @Test
    fun onANewStart_withNoExactMatch_theNewestSavedSceneOfTheSameSounds_comesBeforeThePreset() = runMainTest {
        // Newest first, as the repository lists them.
        saved.scenes.value = listOf(savedScene(9, tentChanged), savedScene(4, tentChanged))
        scenes.replaceWith(tentSounds)
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(CurrentSaved(9, isPlaying = false), viewModel.uiState.value.currentSaved)
        assertNull(viewModel.uiState.value.current)
    }

    @Test
    fun aTappedPreset_givesWayToASavedSceneExactlyLikeWhatPlays_butNotWhileTheLevelsDiffer() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, tentChanged))
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()

        scenes.setVolume("rain_tent", 0.2f)
        advanceUntilIdle()
        assertEquals("tent_rain", viewModel.uiState.value.current?.id, "a level change alone keeps the card")
        assertNull(viewModel.uiState.value.currentSaved)

        tentChanged.layers.forEach { layer ->
            scenes.setVolume(layer.soundId, layer.volume)
            if (layer is Layer.Event) scenes.setFrequency(layer.soundId, layer.frequency)
        }
        advanceUntilIdle()

        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)
        assertNull(viewModel.uiState.value.current)
    }

    @Test
    fun aSavedSceneWhoseSoundIsNotReady_waitsForItAndStartsWhole() = runMainTest {
        // Right after an update the sound is in the catalog but not on the device yet.
        sounds.sounds.value = sounds.sounds.value.map { if (it.id == "rain_tent") testSound("rain_tent") else it }
        saved.scenes.value = listOf(savedScene(5))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onSavedClick(5)
        advanceUntilIdle()

        assertEquals(listOf("rain_tent"), sounds.downloadRequests)
        assertEquals(tentSounds.layers.toSet(), scenes.scene.value.layers.toSet())
        assertTrue(playback.isPlaying.value)
        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)
    }

    @Test
    fun aSavedSceneThatCannotPlay_saysSo_andLeavesThePlayerAlone() = runMainTest {
        sounds.sounds.value = sounds.sounds.value.map { if (it.id == "travel_train") testSound("travel_train") else it }
        sounds.onDownload = { false }
        saved.scenes.value = listOf(savedScene(5, Scene(listOf(Layer.Bed("travel_train", 0.5f)))))
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()

        viewModel.onSavedClick(5)
        advanceUntilIdle()

        assertEquals(HomeMessage.PlayFailed, viewModel.uiState.value.message)
        assertEquals(CurrentPreset("tent_rain", isPlaying = true), viewModel.uiState.value.current)
        assertNull(viewModel.uiState.value.currentSaved)
    }

    @Test
    fun betweenPresetAndSavedCards_theLastTapWins() = runMainTest {
        val gate = CompletableDeferred<Boolean>()
        sounds.sounds.value = sounds.sounds.value.map { if (it.id == "rain_tent") testSound("rain_tent") else it }
        sounds.onDownload = { gate.await() }
        saved.scenes.value = listOf(savedScene(5, Scene(listOf(Layer.Bed("travel_train", 0.5f)))), savedScene(6))
        val viewModel = viewModel()
        advanceUntilIdle()

        // A saved scene still preparing gives way to a preset tapped after it.
        viewModel.onSavedClick(6)
        advanceUntilIdle()
        viewModel.onPresetClick("night_train")
        advanceUntilIdle()
        gate.complete(true)
        advanceUntilIdle()
        assertEquals(setOf("travel_train", "rain_window"), ids())
        assertEquals("night_train", viewModel.uiState.value.current?.id)

        // And a preset still preparing gives way to a saved scene tapped after it.
        val gate2 = CompletableDeferred<Boolean>()
        sounds.sounds.value = sounds.sounds.value.map { if (it.id == "rain_tent") testSound("rain_tent") else it }
        sounds.onDownload = { gate2.await() }
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        viewModel.onSavedClick(5)
        advanceUntilIdle()
        gate2.complete(true)
        advanceUntilIdle()
        assertEquals(setOf("travel_train"), ids())
        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)
        assertNull(viewModel.uiState.value.current)
        assertNull(viewModel.uiState.value.preparingId)
    }

    @Test
    fun aPresetSavedUnchanged_isMarkedAsTheSavedCard_yetATapOnThePresetPausesAndResumesIt() = runMainTest {
        saved.scenes.value = listOf(savedScene(5, tentPreset))
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertEquals(CurrentSaved(5, isPlaying = true), viewModel.uiState.value.currentSaved)

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertFalse(playback.isPlaying.value)

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertTrue(playback.isPlaying.value)
        assertEquals(2, playback.playCount, "played once, then resumed")
    }

    @Test
    fun aSavedCardExactlyLikeWhatPlays_pausesAndResumes_evenWhenAnotherCardIsMarked() = runMainTest {
        saved.scenes.value = listOf(savedScene(5), savedScene(6))
        val viewModel = viewModel()
        advanceUntilIdle() // a saved card is on screen only once the saved scenes are loaded
        tap(viewModel, 6)
        advanceUntilIdle()
        assertEquals(6L, viewModel.uiState.value.currentSaved?.id)
        scenes.setVolume("rain_tent", 0.2f) // the levels the user set must survive the pause
        scenes.setVolume("rain_tent", 0.5f)

        tap(viewModel, 5)
        advanceUntilIdle()
        assertFalse(playback.isPlaying.value)
        assertEquals(CurrentSaved(5, isPlaying = false), viewModel.uiState.value.currentSaved)

        tap(viewModel, 5)
        advanceUntilIdle()
        assertTrue(playback.isPlaying.value)
        assertEquals(2, playback.playCount)
    }
}
