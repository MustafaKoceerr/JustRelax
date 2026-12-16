package com.mustafakoceerr.justrelax.feature.home

import com.mustafakoceerr.justrelax.core.data.repository.InMemorySceneRepository
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import com.mustafakoceerr.justrelax.core.playback.ScenePlayer
import com.mustafakoceerr.justrelax.core.testing.fake.FakeClock
import com.mustafakoceerr.justrelax.core.testing.fake.FakePlaybackController
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.observe
import com.mustafakoceerr.justrelax.core.testing.runMainTest
import com.mustafakoceerr.justrelax.core.testing.testSound
import kotlinx.coroutines.CompletableDeferred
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

class HomeViewModelTest {

    // Tent in the rain: rain_tent, nature_crickets and rain_thunder. Night train: travel_train,
    // rain_window and city_bells.
    private val sounds = FakeSoundRepository(
        listOf(
            testSound("rain_tent", localPath = "/sounds/rain_tent.ogg"),
            testSound("nature_crickets", localPath = "/sounds/nature_crickets.ogg"),
            testSound("rain_thunder", localPath = "/sounds/rain_thunder.ogg", kind = SoundKind.EVENT),
            testSound("travel_train", localPath = "/sounds/travel_train.ogg"),
            testSound("rain_window", localPath = "/sounds/rain_window.ogg"),
        ),
    )
    private val scenes = InMemorySceneRepository(sounds)
    private val playback = FakePlaybackController()
    private val clock = FakeClock(at(hour = 10))
    private var timeZone: TimeZone = TimeZone.UTC

    private fun at(hour: Int, zone: TimeZone = TimeZone.UTC) = LocalDateTime(2026, 12, 17, hour, 30).toInstant(zone)

    private fun TestScope.viewModel() = HomeViewModel(
        sceneRepository = scenes,
        playbackController = playback,
        scenePlayer = ScenePlayer(scenes, sounds, playback),
        clock = clock,
        timeZone = { timeZone },
    ).also { observe(it.uiState) }

    private fun HomeViewModel.moods() = uiState.value.groups.map { it.mood }
    private fun ids() = scenes.scene.value.layers.map { it.soundId }.toSet()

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
    fun aSavedMixChosenAfterwards_isTheOneShownPlaying() = runMainTest {
        val viewModel = viewModel()
        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.savedPlayingMixId(fromSaved = 7L))

        // A saved mix made of the same sounds.
        viewModel.onSavedMixChosen()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.current)
        assertEquals(7L, viewModel.uiState.value.savedPlayingMixId(fromSaved = 7L))

        viewModel.onPresetClick("tent_rain")
        advanceUntilIdle()
        assertEquals("tent_rain", viewModel.uiState.value.current?.id)
    }
}
