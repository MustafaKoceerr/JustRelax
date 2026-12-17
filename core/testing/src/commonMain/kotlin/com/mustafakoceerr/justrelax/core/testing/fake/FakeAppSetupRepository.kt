package com.mustafakoceerr.justrelax.core.testing.fake

import com.mustafakoceerr.justrelax.core.data.repository.AppSetupRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAppSetupRepository(installed: Boolean = false, onboardingDone: Boolean = false) : AppSetupRepository {

    override val isStarterPackInstalled = MutableStateFlow(installed)

    override suspend fun setStarterPackInstalled(installed: Boolean) {
        isStarterPackInstalled.value = installed
    }

    override val isOnboardingDone = MutableStateFlow(onboardingDone)

    override suspend fun setOnboardingDone() {
        isOnboardingDone.value = true
    }
}
