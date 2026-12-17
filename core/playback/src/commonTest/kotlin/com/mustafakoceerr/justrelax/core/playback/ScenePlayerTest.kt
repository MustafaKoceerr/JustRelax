package com.mustafakoceerr.justrelax.core.playback

import com.mustafakoceerr.justrelax.core.data.repository.InMemorySceneRepository
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import com.mustafakoceerr.justrelax.core.testing.fake.FakePlaybackController
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.testSound
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScenePlayerTest {

    private val rain = testSound("rain", localPath = "/sounds/rain.mp3")
    private val creek = testSound("creek")
    private val owl = testSound("owl", kind = SoundKind.EVENT)
    private val sounds = FakeSoundRepository(listOf(rain, creek, owl))
    private val scenes = InMemorySceneRepository(sounds)
    private val playback = FakePlaybackController()
    private val player = ScenePlayer(scenes, sounds, playback)

    private fun sceneOf(vararg ids: String) = Scene(ids.map { Layer.Bed(it, 0.5f) })
    private fun ids() = scenes.scene.value.layers.map { it.soundId }

    @Test
    fun allReady_setsTheSceneAndPlays_withoutDownloading() = runTest {
        sounds.download("creek")
        sounds.downloadRequests.clear()

        assertTrue(player.play(sceneOf("rain", "creek")))

        assertEquals(listOf("rain", "creek"), ids())
        assertTrue(playback.isPlaying.value)
        assertEquals(emptyList(), sounds.downloadRequests)
    }

    @Test
    fun oneMissing_isDownloaded_thenTheWholeSceneIsSet() = runTest {
        assertTrue(player.play(sceneOf("rain", "creek")))

        assertEquals(listOf("creek"), sounds.downloadRequests)
        assertEquals(listOf("rain", "creek"), ids())
        assertEquals(1, playback.playCount)
    }

    @Test
    fun oneThatCannotBeDownloaded_isLeftOut_andTheRestPlays() = runTest {
        sounds.onDownload = { it.id != "creek" }

        assertTrue(player.play(sceneOf("rain", "creek")))

        assertEquals(listOf("rain"), ids())
        assertTrue(playback.isPlaying.value)
    }

    @Test
    fun noneAvailable_returnsFalse_andTheSceneThatPlaysIsUntouched() = runTest {
        assertTrue(player.play(sceneOf("rain")))
        sounds.onDownload = { false }

        assertFalse(player.play(sceneOf("creek", "owl")))

        assertEquals(listOf("rain"), ids())
        assertEquals(1, playback.playCount)
    }

    @Test
    fun anUnknownId_syncsFirst_thenUsesTheNewSound() = runTest {
        val fresh = FakeSoundRepository(listOf(rain))
        val scenes = InMemorySceneRepository(fresh)
        val player = ScenePlayer(scenes, fresh, playback)

        assertFalse(player.play(sceneOf("ghost")))
        assertEquals(1, fresh.syncCount)

        fresh.sounds.value = fresh.sounds.value + testSound("ghost", localPath = "/sounds/ghost.mp3")
        assertTrue(player.play(sceneOf("ghost")))
        assertEquals(listOf("ghost"), scenes.scene.value.layers.map { it.soundId })
    }

    @Test
    fun aSceneOfOnlyKnownDownloadedSounds_doesNotSync() = runTest {
        player.play(sceneOf("rain"))

        assertEquals(0, sounds.syncCount)
    }

    @Test
    fun missingSounds_areDownloadedInParallel() = runTest {
        val gate = CompletableDeferred<Unit>()
        var started = 0
        sounds.onDownload = { started++; gate.await(); true }

        val result = launch { player.play(sceneOf("creek", "owl")) }
        runCurrent()

        assertEquals(2, started)
        gate.complete(Unit)
        advanceUntilIdle()
        result.join()
        assertEquals(listOf("creek", "owl"), ids())
    }

    @Test
    fun theLastCallWins_whenAnEarlierOneFinishesLater() = runTest {
        val gate = CompletableDeferred<Unit>()
        sounds.onDownload = { if (it.id == "creek") gate.await(); true }
        var first: Boolean? = null

        val slow = launch { first = player.play(sceneOf("creek")) }
        runCurrent()
        assertTrue(player.play(sceneOf("rain")))
        gate.complete(Unit)
        slow.join()

        assertEquals(false, first)
        assertEquals(listOf("rain"), ids())
    }

    @Test
    fun cancelled_whileDownloading_buildsNoHalfScene() = runTest {
        assertTrue(player.play(sceneOf("rain")))
        val gate = CompletableDeferred<Unit>()
        sounds.onDownload = { gate.await(); true }

        val job = launch { player.play(sceneOf("creek", "owl")) }
        runCurrent()
        job.cancel()
        advanceUntilIdle()

        assertEquals(listOf("rain"), ids())
        assertEquals(1, playback.playCount)
    }

    @Test
    fun events_keepTheirFrequency() = runTest {
        val event = Layer.Event("owl", 0.4f, EventFrequency.RARE)
        sounds.download("owl")

        assertTrue(player.play(Scene(listOf(event))))

        assertEquals(EventFrequency.RARE, (scenes.scene.value.layer("owl") as Layer.Event).frequency)
    }
}
