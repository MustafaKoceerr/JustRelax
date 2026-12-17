package com.mustafakoceerr.justrelax.feature.scene

import com.mustafakoceerr.justrelax.core.analytics.Params
import com.mustafakoceerr.justrelax.core.analytics.EventTypes
import com.mustafakoceerr.justrelax.core.analytics.AnalyticsEvent
import com.mustafakoceerr.justrelax.core.analytics.AnalyticsHelper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafakoceerr.justrelax.core.common.AppError
import com.mustafakoceerr.justrelax.core.common.Resource
import com.mustafakoceerr.justrelax.core.data.language.LanguageController
import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.core.data.repository.SavedSceneRepository
import com.mustafakoceerr.justrelax.core.model.PresetScene
import com.mustafakoceerr.justrelax.core.model.SavedScene
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.model.soundscape.hasSameSoundsAs
import com.mustafakoceerr.justrelax.core.data.repository.SceneRepository
import com.mustafakoceerr.justrelax.core.playback.PlaybackController
import com.mustafakoceerr.justrelax.core.playback.timer.SleepTimer
import com.mustafakoceerr.justrelax.core.analytics.logTimerStarted
import com.mustafakoceerr.justrelax.core.playback.timer.TimerStatus
import com.mustafakoceerr.justrelax.core.data.repository.SoundRepository
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The scene that is playing: the mini player and the scene panel with each layer's controls. */
class SceneViewModel(
    soundRepository: SoundRepository,
    private val sceneRepository: SceneRepository,
    private val playbackController: PlaybackController,
    private val savedSceneRepository: SavedSceneRepository,
    languageController: LanguageController,
    private val analytics: AnalyticsHelper,
    private val sleepTimer: SleepTimer,
) : ViewModel() {

    private data class ScreenState(
        val isSaveDialogVisible: Boolean = false,
        val saveDialogName: String = "",
        val isSaving: Boolean = false,
        val userMessage: SceneMessage? = null,
    )

    private val screenState = MutableStateFlow(ScreenState())

    /** At most one of the two is set; the order is in [nameOf]. */
    private data class SceneName(val presetId: String? = null, val savedName: String? = null)

    /** Which scene gave the name, by id, so a renamed saved scene shows its new name. */
    private sealed interface NameRef {
        data class Preset(val id: String) : NameRef
        data class Saved(val id: Long) : NameRef
    }

    /**
     * [ref] and the sounds it was chosen for are carried from one scene to the next. The scene
     * travels with its name, so new layers never show up beside the old name. Null [scene] is the
     * start, before anything has been read.
     */
    private data class NameState(
        val ref: NameRef? = null,
        val sounds: Set<String> = emptySet(),
        val name: SceneName = SceneName(),
        val scene: Scene? = null,
    )

    /** Eagerly, so the name that sticks is not forgotten when nothing is collecting for a while. */
    private val namedScene: StateFlow<NameState?> =
        combine(sceneRepository.scene, savedSceneRepository.getSavedScenes(), ::Pair)
            .scan(NameState()) { previous, (scene, saved) -> nameOf(previous, scene, saved, PresetScenes.all) }
            .filter { it.scene != null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val uiState: StateFlow<SceneUiState> = combine(
        soundRepository.getSounds(),
        namedScene.filterNotNull(),
        playbackController.isPlaying,
        languageController.currentLanguage,
        screenState,
    ) { sounds, named, isPlaying, language, screen ->
        val scene = checkNotNull(named.scene)
        val name = named.name
        val soundsById = sounds.associateBy { it.id }
        SceneUiState(
            layers = scene.layers.mapNotNull { layer ->
                val sound = soundsById[layer.soundId] ?: return@mapNotNull null
                SceneLayerItem(
                    soundId = layer.soundId,
                    name = sound.getDisplayName(language.code),
                    icon = sound.icon,
                    frequency = (layer as? Layer.Event)?.frequency,
                )
            },
            isPlaying = isPlaying,
            isSaveDialogVisible = screen.isSaveDialogVisible,
            saveDialogName = screen.saveDialogName,
            isSaving = screen.isSaving,
            userMessage = screen.userMessage,
            presetId = name.presetId,
            savedName = name.savedName,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SceneUiState())

    /** Kept out of [uiState], so dragging a slider redraws only that slider and not the panel. */
    val volumes: StateFlow<Map<String, Float>> = sceneRepository.scene
        .map { it.volumes }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * Seconds left on the sleep timer while it runs or is paused, else null. Kept apart from
     * [miniPlayer], so the tick each second redraws only the countdown.
     */
    val timerRemaining: StateFlow<Long?> = sleepTimer.state
        .map { timer -> timer.remainingSeconds.takeIf { timer.status != TimerStatus.IDLE } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val miniPlayer: StateFlow<MiniPlayerUiState> = uiState
        .map { scene ->
            MiniPlayerUiState(
                icons = scene.layers.map { it.icon },
                names = scene.layers.map { it.name },
                isPlaying = scene.isPlaying,
                presetId = scene.presetId,
                savedName = scene.savedName,
            )
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MiniPlayerUiState())

    fun togglePlayPause() {
        if (playbackController.isPlaying.value) playbackController.pause() else playbackController.play()
    }

    fun changeVolume(soundId: String, volume: Float) = sceneRepository.setVolume(soundId, volume)

    fun changeFrequency(soundId: String, frequency: EventFrequency) = sceneRepository.setFrequency(soundId, frequency)

    fun remove(soundId: String) {
        if (sceneRepository.scene.value.layer(soundId) == null) return
        viewModelScope.launch { sceneRepository.toggle(soundId) }
    }

    fun stopAll() {
        sceneRepository.clear()
    }

    /** A preset from the scene panel; the timer only makes sense while there is something to fade out. */
    fun startTimer(seconds: Long) {
        if (sceneRepository.scene.value.layers.isEmpty() || seconds <= 0) return
        val limited = seconds.coerceAtMost(MAX_SECONDS)
        sleepTimer.start(limited)
        analytics.logTimerStarted(limited)
    }

    /**
     * Adds [SleepTimerLimits.EXTEND_MINUTES] to the time left, up to the longest length. Starting
     * again with the new time is what lets the scene fade back in if it had begun to fall asleep.
     */
    fun extendTimer() {
        val timer = sleepTimer.state.value
        if (timer.status == TimerStatus.IDLE) return
        sleepTimer.start((timer.remainingSeconds + SleepTimerLimits.EXTEND_MINUTES * 60L).coerceAtMost(MAX_SECONDS))
        if (timer.status == TimerStatus.PAUSED) sleepTimer.pause()
    }

    fun cancelTimer() = sleepTimer.cancel()

    /** [suggestedName] fills the name field, such as the name the AI gave its mix. */
    fun openSaveDialog(suggestedName: String? = null) =
        screenState.update { it.copy(isSaveDialogVisible = true, saveDialogName = suggestedName.orEmpty()) }

    fun dismissSaveDialog() = screenState.update { it.copy(isSaveDialogVisible = false) }

    fun saveMix(name: String) {
        viewModelScope.launch {
            screenState.update { it.copy(isSaving = true) }
            val scene = sceneRepository.scene.value
            val result = savedSceneRepository.save(name, scene)
            if (result is Resource.Success) {
                analytics.logEvent(AnalyticsEvent(EventTypes.MIX_SAVED, mapOf(Params.LAYER_COUNT to scene.layers.size.toString())))
            }
            screenState.update {
                it.copy(
                    isSaving = false,
                    isSaveDialogVisible = result !is Resource.Success,
                    userMessage = result.toMessage(name),
                )
            }
        }
    }

    fun onMessageShown() = screenState.update { it.copy(userMessage = null) }

    private fun Resource<Unit>.toMessage(name: String): SceneMessage? = when (this) {
        is Resource.Success -> SceneMessage.Saved(name)
        is Resource.Error -> when (error) {
            is AppError.SaveMix.EmptyName -> SceneMessage.EmptyName
            is AppError.SaveMix.NameAlreadyExists -> SceneMessage.NameTaken
            is AppError.SaveMix.NoSoundsPlaying -> SceneMessage.NothingPlaying
            else -> SceneMessage.SaveFailed
        }
        Resource.Loading -> null
    }

    /**
     * What the scene is called: a saved scene with the same levels and frequencies, the same
     * ready-made scene, the name it already had (if the sounds are the same and that scene still
     * has them), a saved scene with the same sounds (the newest), a ready-made scene with the same
     * sounds. The order of the layers never matters. Keeping the old name is what stops a change of
     * level from moving the title to another scene that happens to have the same sounds.
     */
    private fun nameOf(previous: NameState, scene: Scene, saved: List<SavedScene>, presets: List<PresetScene>): NameState {
        fun Scene.sameLevelsAs(other: Scene) = layers.toSet() == other.layers.toSet()
        val sounds = scene.layers.map { it.soundId }.toSet()
        val kept = previous.ref?.takeIf { ref ->
            sounds == previous.sounds && when (ref) {
                is NameRef.Saved -> saved.any { it.id == ref.id && it.scene.hasSameSoundsAs(scene) }
                is NameRef.Preset -> presets.any { it.id == ref.id && it.scene.hasSameSoundsAs(scene) }
            }
        }
        val ref = saved.firstOrNull { it.scene.sameLevelsAs(scene) }?.let { NameRef.Saved(it.id) }
            ?: presets.firstOrNull { it.scene.sameLevelsAs(scene) }?.let { NameRef.Preset(it.id) }
            ?: kept
            ?: saved.firstOrNull { it.scene.hasSameSoundsAs(scene) }?.let { NameRef.Saved(it.id) }
            ?: presets.firstOrNull { it.scene.hasSameSoundsAs(scene) }?.let { NameRef.Preset(it.id) }
        val name = when (ref) {
            is NameRef.Saved -> SceneName(savedName = saved.first { it.id == ref.id }.name)
            is NameRef.Preset -> SceneName(presetId = ref.id)
            null -> SceneName()
        }
        return NameState(ref, sounds, name, scene)
    }

    private companion object {
        const val MAX_SECONDS = SleepTimerLimits.MAX_MINUTES * 60L
    }
}
