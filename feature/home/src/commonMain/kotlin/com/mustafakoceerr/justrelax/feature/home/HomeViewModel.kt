package com.mustafakoceerr.justrelax.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.core.data.repository.SceneRepository
import com.mustafakoceerr.justrelax.core.model.PresetScene
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.model.soundscape.hasSameSoundsAs
import com.mustafakoceerr.justrelax.core.playback.PlaybackController
import com.mustafakoceerr.justrelax.core.playback.ScenePlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/** The device's time zone, read anew each time: it can change while the app runs. */
fun interface DeviceTimeZone {
    fun current(): TimeZone
}

/**
 * The Scenes screen: the ready-made scenes grouped by mood (the one that suits the hour first), the
 * greeting, and which card is in the player. A tap plays a scene, pauses it or resumes it.
 *
 * The hour is read when the screen is created and on [refreshTime], so the list never reorders
 * under the user's eyes.
 */
class HomeViewModel(
    private val sceneRepository: SceneRepository,
    private val playbackController: PlaybackController,
    private val scenePlayer: ScenePlayer,
    private val clock: Clock,
    private val timeZone: DeviceTimeZone,
) : ViewModel() {

    private val presets = PresetScenes.all

    /** Which card the user tapped last; it tells apart a saved scene and a preset with the same sounds. */
    private sealed interface Choice {
        data class Preset(val id: String) : Choice
        data object Saved : Choice
    }

    private val hour = MutableStateFlow(currentHour())
    private val choice = MutableStateFlow<Choice?>(null)
    private val preparingId = MutableStateFlow<String?>(null)
    private val message = MutableStateFlow<HomeMessage?>(null)

    private var playJob: Job? = null
    private var tapCount = 0

    val uiState: StateFlow<HomeUiState> = combine(
        hour,
        combine(sceneRepository.scene, playbackController.isPlaying, choice, ::current),
        preparingId,
        message,
    ) { hour, current, preparingId, message ->
        HomeUiState(
            greeting = greetingAt(hour),
            groups = groupsAt(hour),
            current = current,
            preparingId = preparingId,
            message = message,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HomeUiState(greeting = greetingAt(hour.value), groups = groupsAt(hour.value)),
    )

    /** Reads the clock again; call it when the screen is shown. */
    fun refreshTime() {
        hour.value = currentHour()
    }

    /**
     * Plays the preset, or pauses it if it is the one playing, or resumes it (with the levels the
     * user set) if it is the one paused. A newer tap cancels one that is still preparing.
     */
    fun onPresetClick(id: String) {
        val preset = presets.find { it.id == id } ?: return
        val token = ++tapCount
        playJob?.cancel()
        choice.value = Choice.Preset(id)

        val current = current(sceneRepository.scene.value, playbackController.isPlaying.value, choice.value)
        if (current?.id == id) {
            preparingId.value = null
            if (current.isPlaying) playbackController.pause() else playbackController.play()
            return
        }

        preparingId.value = id
        playJob = viewModelScope.launch {
            try {
                if (!scenePlayer.play(preset.scene) && tapCount == token) message.value = HomeMessage.PlayFailed
            } finally {
                if (tapCount == token) preparingId.value = null
            }
        }
    }

    /** A saved scene was played or paused from this screen; it now owns the "playing" mark. */
    fun onSavedMixChosen() {
        ++tapCount
        playJob?.cancel()
        preparingId.value = null
        choice.value = Choice.Saved
    }

    fun onMessageShown() {
        message.value = null
    }

    /**
     * The preset with the scene's sounds. The preset tapped last also counts while the scene holds
     * only some of its sounds (the rest could not be prepared).
     */
    private fun current(scene: Scene, isPlaying: Boolean, choice: Choice?): CurrentPreset? {
        if (scene.layers.isEmpty() || choice == Choice.Saved) return null
        val preset = presets.find { it.scene.hasSameSoundsAs(scene) }
            ?: (choice as? Choice.Preset)?.let { chosen -> presets.find { it.id == chosen.id } }
                ?.takeIf { chosen -> scene.layers.all { chosen.scene.layer(it.soundId) != null } }
        return preset?.let { CurrentPreset(it.id, isPlaying) }
    }

    private fun groupsAt(hour: Int): List<PresetGroup> {
        val isNight = hour >= 21 || hour < 5
        val order = if (isNight) {
            listOf(SceneMood.SLEEP, SceneMood.UNWIND, SceneMood.FOCUS)
        } else {
            listOf(SceneMood.FOCUS, SceneMood.UNWIND, SceneMood.SLEEP)
        }
        val byMood: Map<SceneMood, List<PresetScene>> = presets.groupBy { it.mood }
        return order.mapNotNull { mood -> byMood[mood]?.let { PresetGroup(mood, it) } }
    }

    private fun currentHour(): Int = clock.now().toLocalDateTime(timeZone.current()).hour
}
