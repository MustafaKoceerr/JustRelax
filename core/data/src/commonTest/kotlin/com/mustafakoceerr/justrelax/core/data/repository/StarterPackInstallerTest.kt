package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.common.AppError
import com.mustafakoceerr.justrelax.core.common.Resource
import com.mustafakoceerr.justrelax.core.testing.fake.FakeAppSetupRepository
import com.mustafakoceerr.justrelax.core.testing.fake.FakeSoundRepository
import com.mustafakoceerr.justrelax.core.testing.testSound
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StarterPackInstallerTest {

    private val sounds = FakeSoundRepository(
        listOf(testSound("rain", isInitial = true), testSound("owl", isInitial = true), testSound("city"))
    )
    private val setup = FakeAppSetupRepository(installed = false)

    private fun TestScope.installer() = StarterPackInstaller(sounds, setup, scope = this)

    @Test
    fun aFreshInstall_preparesTheStarterPackInTheBackground_andRemembersIt() = runTest {
        installer().install()
        advanceUntilIdle()

        assertEquals(listOf("rain", "owl"), sounds.downloadRequests)
        assertTrue(setup.isStarterPackInstalled.value)
    }

    @Test
    fun everyStart_preparesOnlyTheStarterSoundsThatAreMissing() = runTest {
        setup.isStarterPackInstalled.value = true
        sounds.sounds.value = listOf(testSound("rain", localPath = "/sounds/rain.ogg", isInitial = true), testSound("new_sound", isInitial = true), testSound("optional"))

        installer().install()
        advanceUntilIdle()

        assertEquals(listOf("new_sound"), sounds.downloadRequests)
    }

    @Test
    fun aRunThatSucceeded_isNotRepeatedInTheSameStart() = runTest {
        val installer = installer()
        installer.install()
        advanceUntilIdle()
        val syncs = sounds.syncCount

        installer.install()
        advanceUntilIdle()

        assertEquals(syncs, sounds.syncCount)
        assertTrue(installer.succeeded)
    }

    @Test
    fun aFailedDownload_isTriedAgainNextTime() = runTest {
        sounds.onDownload = { it.id != "owl" }
        val installer = installer()

        installer.install()
        advanceUntilIdle()
        assertFalse(setup.isStarterPackInstalled.value)

        sounds.onDownload = { true }
        installer.install()
        advanceUntilIdle()
        assertTrue(setup.isStarterPackInstalled.value)
    }

    @Test
    fun installingWhileAlreadyInstalling_startsNoSecondDownload() = runTest {
        sounds.onDownload = { delay(1_000); true }
        val installer = installer()

        installer.install()
        installer.install()
        advanceUntilIdle()

        assertEquals(listOf("rain", "owl"), sounds.downloadRequests)
    }

    @Test
    fun withoutANetwork_itFailsQuietly() = runTest {
        sounds.syncResult = Resource.Error(AppError.Network.NoInternet())
        val installer = installer()

        installer.install()
        advanceUntilIdle()

        assertFalse(installer.succeeded)
        assertFalse(setup.isStarterPackInstalled.value)
    }
}
