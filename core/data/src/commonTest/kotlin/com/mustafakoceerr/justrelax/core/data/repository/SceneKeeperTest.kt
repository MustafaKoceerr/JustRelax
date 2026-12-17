package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.common.AppError
import com.mustafakoceerr.justrelax.core.common.Resource
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import com.mustafakoceerr.justrelax.core.testing.fake.FakeAppSetupRepository
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.testSound
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SceneKeeperTest {

    private val rain = testSound("rain", localPath = "/sounds/rain.ogg")
    private val owl = testSound("owl", localPath = "/sounds/owl.ogg", kind = SoundKind.EVENT)
    private val lateOwl = testSound("owl", isInitial = true, kind = SoundKind.EVENT)
    private val sounds = FakeSoundRepository(listOf(rain, owl, testSound("sea", localPath = "/sounds/sea.ogg")))
    private val scenes = InMemorySceneRepository(sounds)
    private val store = FakeLastSceneStore()
    private val setup = FakeAppSetupRepository(installed = false)

    private val kept = Scene(listOf(Layer.Bed("rain", 0.4f), Layer.Event("owl", 0.6f, EventFrequency.OFTEN)))

    private fun TestScope.keeper(): SceneKeeper {
        val installer = StarterPackInstaller(sounds, setup, scope = this)
        return SceneKeeper(scenes, store, sounds, installer, scope = backgroundScope)
    }

    /** advanceUntilIdle() skips backgroundScope work, where the keeper runs. */
    private fun TestScope.settle() {
        advanceTimeBy(30_000)
        runCurrent()
    }

    @Test
    fun theKeptScene_comesBackWithItsVolumesAndFrequencies() = runTest {
        store.kept = kept
        keeper().start()
        settle()

        assertEquals(kept, scenes.scene.value)
    }

    @Test
    fun nothingKept_startsEmpty_andDeletesNothing() = runTest {
        keeper().start()
        settle()

        assertEquals(Scene.EMPTY, scenes.scene.value)
        assertEquals(0, store.saves)
    }

    @Test
    fun theEmptySceneAtStart_doesNotDeleteTheRecord_beforeTheRestore() = runTest {
        store.kept = kept
        sounds.onDownload = { delay(5_000); true }
        sounds.sounds.value = listOf(testSound("rain", isInitial = true), lateOwl)
        keeper().start()
        advanceTimeBy(3_000)
        runCurrent()

        assertEquals(kept, store.kept)
        assertEquals(0, store.clears)
    }

    @Test
    fun aSceneTheUserStartsDuringTheRestore_wins() = runTest {
        store.kept = kept
        sounds.syncResult = Resource.Success(Unit)
        sounds.onDownload = { delay(5_000); true }
        sounds.sounds.value = listOf(testSound("rain", isInitial = true), testSound("sea", localPath = "/sounds/sea.ogg"), owl)
        keeper().start()
        advanceTimeBy(1_000)
        runCurrent()

        scenes.toggle("sea")
        settle()

        assertEquals(listOf("sea"), scenes.scene.value.layers.map { it.soundId })
        assertEquals(listOf("sea"), store.kept?.layers?.map { it.soundId })
    }

    @Test
    fun aSoundStillBeingPrepared_waitsForTheInstall_andIsNotDropped() = runTest {
        store.kept = kept
        sounds.sounds.value = listOf(testSound("rain", isInitial = true), owl)
        keeper().start()
        settle()

        assertEquals(kept, scenes.scene.value)
    }

    @Test
    fun aSoundThatCouldNotBePrepared_isLeftOut_butStaysInTheRecord() = runTest {
        store.kept = kept
        sounds.sounds.value = listOf(testSound("rain", isInitial = true), owl)
        sounds.onDownload = { false }
        keeper().start()
        settle()

        assertEquals(listOf("owl"), scenes.scene.value.layers.map { it.soundId })
        assertEquals(kept, store.kept)
        assertEquals(0, store.saves)
    }

    @Test
    fun aSoundDeletedFromTheCatalog_dropsQuietly_andTheRecordIsRewritten() = runTest {
        store.kept = kept
        sounds.sounds.value = listOf(rain)
        keeper().start()
        settle()
        // The install succeeded, so owl is gone for good. The record follows the next change.
        scenes.setVolume("rain", 0.5f)
        settle()

        assertEquals(Scene(listOf(Layer.Bed("rain", 0.5f))), store.kept)
    }

    @Test
    fun aNoNetworkInstall_neverTurnsAMissingCatalogIntoADeletion() = runTest {
        store.kept = kept
        sounds.sounds.value = emptyList()
        sounds.syncResult = Resource.Error(AppError.Network.NoInternet())
        keeper().start()
        settle()

        assertEquals(Scene.EMPTY, scenes.scene.value)
        assertEquals(kept, store.kept)
    }

    @Test
    fun changes_areSavedAfterASecond() = runTest {
        keeper().start()
        settle()

        scenes.toggle("rain")
        advanceTimeBy(900)
        runCurrent()
        assertNull(store.kept)

        advanceTimeBy(200)
        runCurrent()
        assertEquals(scenes.scene.value, store.kept)
    }

    @Test
    fun stoppingEverything_deletesTheRecord() = runTest {
        store.kept = kept
        keeper().start()
        settle()

        scenes.clear()
        settle()

        assertNull(store.kept)
    }

    @Test
    fun turningOffTheLastSound_deletesTheRecord() = runTest {
        store.kept = Scene(listOf(Layer.Bed("rain", 0.4f)))
        keeper().start()
        settle()

        scenes.toggle("rain")
        settle()

        assertNull(store.kept)
    }

    @Test
    fun whenEverySoundIsAlreadyOnTheDevice_itDoesNotWaitForTheInstall() = runTest {
        store.kept = kept
        sounds.sounds.value = listOf(rain, owl, testSound("extra", isInitial = true))
        sounds.onDownload = { delay(5_000); true }
        keeper().start()
        advanceTimeBy(100)
        runCurrent()

        assertEquals(kept, scenes.scene.value)
    }

    private fun TestScope.lateSetup() {
        store.kept = kept
        sounds.sounds.value = listOf(rain, lateOwl)
        sounds.onDownload = { delay(20_000); true }
    }

    private fun TestScope.untilAfterTheWait() {
        advanceTimeBy(11_000)
        runCurrent()
    }

    @Test
    fun aSoundLateBeyondTheWait_joinsTheSceneWhenItArrives_ifTheUserChangedNothing() = runTest {
        lateSetup()
        keeper().start()
        untilAfterTheWait()
        assertEquals(listOf("rain"), scenes.scene.value.layers.map { it.soundId })

        advanceTimeBy(15_000)
        runCurrent()

        assertEquals(kept, scenes.scene.value)
    }

    @Test
    fun changingOnlyLevelsDuringTheWait_keepsTheLateSoundInTheRecord_andInTheScene() = runTest {
        lateSetup()
        keeper().start()
        untilAfterTheWait()

        scenes.setVolume("rain", 0.9f)
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(Scene(listOf(Layer.Bed("rain", 0.9f), Layer.Event("owl", 0.6f, EventFrequency.OFTEN))), store.kept)

        advanceTimeBy(15_000)
        runCurrent()
        assertEquals(Scene(listOf(Layer.Bed("rain", 0.9f), Layer.Event("owl", 0.6f, EventFrequency.OFTEN))), scenes.scene.value)
    }

    @Test
    fun changingTheSoundsDuringTheWait_makesTheUsersSceneTheOnlyOne() = runTest {
        lateSetup()
        keeper().start()
        untilAfterTheWait()

        scenes.toggle("rain")
        advanceTimeBy(20_000)
        runCurrent()

        assertEquals(Scene.EMPTY, scenes.scene.value)
        assertNull(store.kept)
    }

    @Test
    fun aFailingSave_doesNotStopLaterSaves() = runTest {
        keeper().start()
        settle()
        store.failure = Exception("disk full")
        scenes.toggle("rain")
        settle()

        store.failure = null
        scenes.toggle("sea")
        settle()

        assertEquals(listOf("rain", "sea"), store.kept?.layers?.map { it.soundId })
    }

    private fun TestScope.everySoundLate() {
        store.kept = kept
        sounds.sounds.value = listOf(
            testSound("rain", isInitial = true),
            lateOwl,
            testSound("sea", localPath = "/sounds/sea.ogg"),
        )
        sounds.onDownload = { delay(20_000); true }
    }

    @Test
    fun stoppingEverythingAfterTheWait_isNotUndoneWhenTheLateSoundsArrive() = runTest {
        everySoundLate()
        keeper().start()
        untilAfterTheWait()

        scenes.toggle("sea")
        scenes.clear()
        // The install ends straight away, before the save delay is over.
        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(Scene.EMPTY, scenes.scene.value)
        assertNull(store.kept)
    }

    @Test
    fun stoppingEverythingBeforeTheWaitEnds_isNotUndoneEither() = runTest {
        everySoundLate()
        keeper().start()
        advanceTimeBy(1_000)
        runCurrent()

        scenes.toggle("sea")
        scenes.clear()
        advanceTimeBy(30_000)
        runCurrent()

        assertEquals(Scene.EMPTY, scenes.scene.value)
        assertNull(store.kept)
    }

    @Test
    fun anEmptyRestoreStillTakesLateSounds_whenTheUserOnlyWaits() = runTest {
        everySoundLate()
        keeper().start()
        untilAfterTheWait()

        advanceTimeBy(40_000)
        runCurrent()

        assertEquals(kept, scenes.scene.value)
    }
}
