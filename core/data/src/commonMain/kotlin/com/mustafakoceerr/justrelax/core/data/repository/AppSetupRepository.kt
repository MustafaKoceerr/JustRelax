package com.mustafakoceerr.justrelax.core.data.repository

import kotlinx.coroutines.flow.Flow

interface AppSetupRepository {
    val isStarterPackInstalled: Flow<Boolean>
    suspend fun setStarterPackInstalled(installed: Boolean)

    /** Whether the user has been through the introduction on this device (or skipped it). */
    val isOnboardingDone: Flow<Boolean>
    suspend fun setOnboardingDone()
}