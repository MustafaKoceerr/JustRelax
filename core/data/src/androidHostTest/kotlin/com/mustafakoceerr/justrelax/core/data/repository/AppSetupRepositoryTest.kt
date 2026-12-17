package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.data.factory.createDataStore
import com.mustafakoceerr.justrelax.core.testing.testDispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppSetupRepositoryTest {

    private val directory: File = createTempDirectory("setup").toFile()
    private val dataStore = createDataStore(producePath = { directory.resolve("state.preferences_pb").path })

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun theIntroductionIsNotDone_untilItIsStoredSo() = runTest {
        val repository = AppSetupRepositoryImpl(dataStore, testDispatchers())
        assertFalse(repository.isOnboardingDone.first())

        repository.setOnboardingDone()

        assertTrue(AppSetupRepositoryImpl(dataStore, testDispatchers()).isOnboardingDone.first())
    }
}
