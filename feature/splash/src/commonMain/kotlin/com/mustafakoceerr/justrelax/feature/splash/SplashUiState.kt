package com.mustafakoceerr.justrelax.feature.splash

sealed interface SplashUiState {
    data object Loading : SplashUiState
    /**
     * [needsConsent]: the user has not answered the analytics question yet, so it comes first.
     * [needsOnboarding]: the introduction has not been shown yet (Android; iOS has none).
     */
    data class Ready(val needsConsent: Boolean, val needsOnboarding: Boolean) : SplashUiState {
        constructor(needsConsent: Boolean) : this(needsConsent, needsOnboarding = false)
    }
}
