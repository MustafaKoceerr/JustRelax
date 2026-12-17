package com.mustafakoceerr.justrelax.core.playback

import android.app.Application
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import com.mustafakoceerr.justrelax.core.data.repository.InMemorySceneRepository
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.playback.soundscape.PlayableScene
import com.mustafakoceerr.justrelax.core.playback.soundscape.SoundscapeEngine
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSleepTimer
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.testSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SoundscapePlayerTest {

    private class SilentEngine : SoundscapeEngine {
        override val activeSoundIds = MutableStateFlow(emptySet<String>())
        override suspend fun apply(scene: PlayableScene) = Unit
        override suspend fun setRunning(running: Boolean) = Unit
        override suspend fun setMasterVolume(volume: Float) = Unit
        override suspend fun stop() = Unit
    }

    private val dispatcher = UnconfinedTestDispatcher()
    private val sounds = FakeSoundRepository(listOf(testSound("rain", localPath = "/sounds/rain.mp3")))
    private val scenes = InMemorySceneRepository(sounds)
    private val rain = Scene(listOf(Layer.Bed("rain", 0.5f)))
    private lateinit var player: SoundscapePlayer

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        if (::player.isInitialized) player.release()
        Dispatchers.resetMain()
    }

    private fun createPlayer() = SoundscapePlayer(
        context = ApplicationProvider.getApplicationContext(),
        session = SoundscapeSession(scenes, sounds, { SilentEngine() }, FakeSleepTimer(), dispatcher),
        mixMetadata = MediaMetadata.EMPTY,
    ).also { player = it }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun aRestoredScene_staysIdleUntilItIsPlayed_soNoMediaNotificationShows() = runTest(dispatcher) {
        scenes.replaceWith(rain)
        val player = createPlayer()
        idle()

        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertFalse(player.currentTimeline.isEmpty, "the paused scene is still the current item")

        player.play()
        idle()
        assertEquals(Player.STATE_READY, player.playbackState)

        player.pause()
        idle()
        assertEquals(Player.STATE_READY, player.playbackState, "a pause after playing keeps the notification")
    }

    @Test
    fun aSceneRestoredAfterTheServiceStarted_alsoStaysIdle() = runTest(dispatcher) {
        val player = createPlayer()
        idle()

        scenes.replaceWith(rain)
        idle()

        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertFalse(player.currentTimeline.isEmpty)
    }

    @Test
    fun mediaStop_onlyPauses_andKeepsTheScene() = runTest(dispatcher) {
        scenes.replaceWith(rain)
        val player = createPlayer()
        player.play()
        idle()

        player.stop()
        idle()

        assertEquals(rain, scenes.scene.value)
        assertFalse(player.playWhenReady)
        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertFalse(player.currentTimeline.isEmpty)

        player.play()
        idle()
        assertTrue(player.isPlaying)
    }

    @Test
    fun clearingTheScene_leavesNothingToShow() = runTest(dispatcher) {
        scenes.replaceWith(rain)
        val player = createPlayer()
        player.play()
        idle()

        scenes.clear()
        idle()

        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertTrue(player.currentTimeline.isEmpty)
    }
}
