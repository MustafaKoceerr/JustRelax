package com.mustafakoceerr.justrelax.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.core.data.repository.SavedSceneRepository
import com.mustafakoceerr.justrelax.core.data.repository.SceneRepository
import com.mustafakoceerr.justrelax.core.model.PresetScene
import com.mustafakoceerr.justrelax.core.model.SavedScene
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
    savedSceneRepository: SavedSceneRepository,
    private val scenePlayer: ScenePlayer,
    private val clock: Clock,
    private val timeZone: DeviceTimeZone,
) : ViewModel() {

    private val presets = PresetScenes.all

    /** The card the user tapped last; it tells apart scenes made of the same sounds. */
    private sealed interface Choice {
        data class Preset(val id: String) : Choice
        data class Saved(val id: Long) : Choice
    }

    /** The sounds the player could set up for a preset that is missing some of them. */
    private data class Partial(val presetId: String, val soundIds: Set<String>)

    /** Which card the scene in the player belongs to. */
    private data class Current(val preset: CurrentPreset? = null, val saved: CurrentSaved? = null)

    private val hour = MutableStateFlow(currentHour())
    private val choice = MutableStateFlow<Choice?>(null)
    private val partial = MutableStateFlow<Partial?>(null)
    private val preparingId = MutableStateFlow<String?>(null)
    private val message = MutableStateFlow<HomeMessage?>(null)

    /** Kept warm so a tap can tell at once whether its card is the one in the player. */
    private val savedScenes: StateFlow<List<SavedScene>> = savedSceneRepository.getSavedScenes()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var playJob: Job? = null
    private var tapCount = 0

    private val current = combine(
        sceneRepository.scene,
        playbackController.isPlaying,
        choice,
        partial,
        savedScenes,
        ::current,
    )

    val uiState: StateFlow<HomeUiState> = combine(hour, current, preparingId, message) { hour, current, preparingId, message ->
        HomeUiState(
            greeting = greetingAt(hour),
            groups = groupsAt(hour),
            current = current.preset,
            currentSaved = current.saved,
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
     * user set) if it is the one paused. It is the one in the player if its card is marked or the
     * player holds exactly its scene (also when a saved card is marked for it). A newer tap cancels
     * one that is still preparing.
     */
    fun onPresetClick(id: String) {
        val preset = presets.find { it.id == id } ?: return
        val token = startTap()
        val before = currentNow()
        val previousChoice = choice.value
        choice.value = Choice.Preset(id)

        if (before.preset?.id == id || isInPlayer(preset.scene)) {
            togglePlayback(playbackController.isPlaying.value)
            return
        }

        preparingId.value = id
        playJob = viewModelScope.launch {
            try {
                val played = scenePlayer.play(preset.scene)
                if (tapCount != token) return@launch
                if (played) {
                    partial.value = Partial(id, sceneRepository.scene.value.soundIds)
                } else {
                    choice.value = previousChoice
                    message.value = HomeMessage.PlayFailed
                }
            } finally {
                if (tapCount == token) preparingId.value = null
            }
        }
    }

    /**
     * Pauses or resumes the saved scene if it is the one in the player (its card is marked or the
     * player holds exactly its scene), keeping the user's levels; otherwise plays it as it was saved,
     * first fetching the sounds that are not on the device. As with presets, a newer tap on any card
     * cancels one that is still preparing.
     */
    fun onSavedClick(id: Long) {
        val saved = savedScenes.value.find { it.id == id } ?: return
        val token = startTap()
        val before = currentNow()
        val previousChoice = choice.value
        choice.value = Choice.Saved(id)

        if (before.saved?.id == id || isInPlayer(saved.scene)) {
            togglePlayback(playbackController.isPlaying.value)
            return
        }

        playJob = viewModelScope.launch {
            val played = scenePlayer.play(saved.scene)
            if (tapCount != token || played) return@launch
            choice.value = previousChoice
            message.value = HomeMessage.PlayFailed
        }
    }

    fun onMessageShown() {
        message.value = null
    }

    /** Cancels a tap that is still preparing; returns the new tap's token. */
    private fun startTap(): Int {
        val token = ++tapCount
        playJob?.cancel()
        preparingId.value = null
        return token
    }

    private fun isInPlayer(scene: Scene): Boolean =
        sceneRepository.scene.value.let { it.layers.isNotEmpty() && it.isExactly(scene) }

    private fun togglePlayback(isPlaying: Boolean) {
        if (isPlaying) playbackController.pause() else playbackController.play()
    }

    private fun currentNow() = current(
        sceneRepository.scene.value,
        playbackController.isPlaying.value,
        choice.value,
        partial.value,
        savedScenes.value,
    )

    /**
     * The card for the scene in the player. A saved scene exactly like it (levels and frequencies
     * too) comes first, as in the player; among several, the one tapped last. Then the card tapped
     * last wins if its scene has the playing sounds (a preset also with the exact set the player
     * could set up for it). Otherwise, the same rule as the player's: such an exact preset, then a
     * saved scene with the same sounds (the newest), then such a preset.
     */
    private fun current(scene: Scene, isPlaying: Boolean, choice: Choice?, partial: Partial?, saved: List<SavedScene>): Current {
        if (scene.layers.isEmpty()) return Current()
        val preset = presets.find { it.scene.hasSameSoundsAs(scene) }
            ?: partial?.takeIf { it.soundIds == scene.soundIds }?.let { p -> presets.find { it.id == p.presetId } }
        val savedMatches = saved.filter { it.scene.hasSameSoundsAs(scene) }
        val presetCard = preset?.let { Current(preset = CurrentPreset(it.id, isPlaying)) }
        fun savedCard(match: SavedScene) = Current(saved = CurrentSaved(match.id, isPlaying))

        val exactSaved = savedMatches.filter { it.scene.isExactly(scene) }

        return (exactSaved.find { choice is Choice.Saved && it.id == choice.id } ?: exactSaved.firstOrNull())?.let(::savedCard)
            ?: when {
                choice is Choice.Saved -> savedMatches.find { it.id == choice.id }?.let(::savedCard)
                choice is Choice.Preset && preset?.id == choice.id -> presetCard
                else -> null
            }
            ?: presetCard?.takeIf { preset?.scene?.isExactly(scene) == true }
            ?: savedMatches.firstOrNull()?.let(::savedCard)
            ?: presetCard
            ?: Current()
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

private val Scene.soundIds: Set<String> get() = layers.mapTo(mutableSetOf()) { it.soundId }

/** The same layers with the same levels and frequencies, in any order. */
private fun Scene.isExactly(other: Scene): Boolean = layers.toSet() == other.layers.toSet()
