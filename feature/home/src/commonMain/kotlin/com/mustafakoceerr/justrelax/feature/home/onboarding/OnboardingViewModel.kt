package com.mustafakoceerr.justrelax.feature.home.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.core.data.repository.AppSetupRepository
import com.mustafakoceerr.justrelax.core.model.PresetScene
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.playback.ScenePlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    /** One ready-made scene per mood, for "what do you need right now?". */
    val choices: List<PresetScene>,
    /** The chosen scene, while it is being started. */
    val startingId: String? = null,
    val hasPlayFailed: Boolean = false,
    /** The introduction is over: open the app. */
    val isDone: Boolean = false,
)

/**
 * The introduction at the first start. Its last page asks what the user needs; the answer starts a
 * scene, so the app opens already playing. Skipping opens it silent. Either way it is not shown again.
 */
class OnboardingViewModel(
    private val appSetupRepository: AppSetupRepository,
    private val scenePlayer: ScenePlayer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(choices = SceneMood.entries.map { mood -> PresetScenes.all.first { it.mood == mood } }),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    /** Starts the scene and finishes; if it cannot start, the user stays here and can choose again or leave. */
    fun choose(id: String) {
        val preset = _uiState.value.choices.find { it.id == id } ?: return
        if (_uiState.value.startingId != null) return
        _uiState.update { it.copy(startingId = id, hasPlayFailed = false) }
        viewModelScope.launch {
            if (scenePlayer.play(preset.scene)) {
                finish()
            } else {
                _uiState.update { it.copy(startingId = null, hasPlayFailed = true) }
            }
        }
    }

    /** Opens the app without starting anything. */
    fun skip() {
        viewModelScope.launch { finish() }
    }

    private suspend fun finish() {
        appSetupRepository.setOnboardingDone()
        _uiState.update { it.copy(isDone = true) }
    }
}
