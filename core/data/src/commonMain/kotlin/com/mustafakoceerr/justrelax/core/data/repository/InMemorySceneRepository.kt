package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.common.AppError
import com.mustafakoceerr.justrelax.core.common.AudioDefaults
import com.mustafakoceerr.justrelax.core.common.Resource
import com.mustafakoceerr.justrelax.core.model.Sound
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/** Keeps the scene in memory for the app's lifetime ([SceneKeeper] saves it across starts), and remembers each sound's last volume and frequency. */
class InMemorySceneRepository(
    private val soundRepository: SoundRepository,
) : SceneRepository {

    private val _scene = MutableStateFlow(Scene.EMPTY)
    override val scene: StateFlow<Scene> = _scene.asStateFlow()

    private val volumes = MutableStateFlow<Map<String, Float>>(emptyMap())
    private val frequencies = MutableStateFlow<Map<String, EventFrequency>>(emptyMap())

    private val edits = MutableStateFlow(0)

    /** How many changes the user has made; a restore that started earlier gives way to them. */
    val userEdits: Int get() = edits.value

    private val soundEdits = MutableStateFlow(0)

    /** How many times the user has changed which sounds play (not just levels). */
    val userSoundEdits: StateFlow<Int> = soundEdits.asStateFlow()

    /**
     * Sets up [saved] (sounds that are gone or not downloaded are left out) unless the user has
     * changed the scene since [userEditsSeen]. Returns the scene it set up, or null if the user's
     * own scene stands. Never plays anything.
     */
    suspend fun restore(saved: Scene, userEditsSeen: Int): Scene? {
        val layers = downloadedLayers(saved).values.take(Scene.MAX_LAYERS)
        var restored: Scene? = null
        _scene.update { current ->
            restored = if (edits.value == userEditsSeen) Scene(layers) else null
            restored ?: current
        }
        return restored?.also { rememberLevels(layers) }
    }

    /**
     * Adds the sounds of [saved] that have become downloaded since, unless the user has changed which
     * sounds play since [userSoundEditsSeen] (levels may change). Sounds already in the scene keep
     * their current levels. Returns the new scene, or null if the user's scene stands.
     */
    suspend fun restoreMissing(saved: Scene, userSoundEditsSeen: Int): Scene? {
        val downloaded = downloadedLayers(saved)
        var result: Scene? = null
        _scene.update { current ->
            result = if (soundEdits.value == userSoundEditsSeen) {
                Scene(saved.layers.mapNotNull { current.layer(it.soundId) ?: downloaded[it.soundId] }.take(Scene.MAX_LAYERS))
            } else null
            result ?: current
        }
        return result?.also { scene -> rememberLevels(scene.layers) }
    }

    private suspend fun downloadedLayers(saved: Scene): Map<String, Layer> {
        val soundsById = soundRepository.getSounds().first().associateBy { it.id }
        return saved.layers.mapNotNull { layer ->
            val sound = soundsById[layer.soundId]?.takeIf { it.isDownloaded } ?: return@mapNotNull null
            when (sound.kind) {
                SoundKind.BED -> Layer.Bed(sound.id, layer.volume)
                SoundKind.EVENT -> Layer.Event(sound.id, layer.volume, (layer as? Layer.Event)?.frequency ?: sound.defaultFrequency)
            }
        }.associateBy { it.soundId }
    }

    override suspend fun toggle(soundId: String): Resource<Unit> {
        edits.update { it + 1 }
        soundEdits.update { it + 1 }
        if (_scene.value.layer(soundId) != null) {
            _scene.update { it.remove(soundId) }
            return Resource.Success(Unit)
        }

        val sound = soundRepository.getSound(soundId).first()
        if (sound == null || !sound.isDownloaded) return Resource.Error(AppError.Storage.FileNotFound())

        val layer = layerFor(sound, volumes.value[soundId] ?: AudioDefaults.BASE_VOLUME)
        var limitReached = false
        _scene.update { current ->
            limitReached = false
            when {
                current.layer(soundId) != null -> current
                current.canAdd(layer) -> current.add(layer)
                else -> current.also { limitReached = true }
            }
        }
        return if (limitReached) Resource.Error(AppError.Player.LimitExceeded(Scene.MAX_LAYERS)) else Resource.Success(Unit)
    }

    override fun setVolume(soundId: String, volume: Float) {
        edits.update { it + 1 }
        val clamped = volume.coerceIn(0f, 1f)
        volumes.update { it + (soundId to clamped) }
        _scene.update { it.withVolume(soundId, clamped) }
    }

    override fun setFrequency(soundId: String, frequency: EventFrequency) {
        edits.update { it + 1 }
        frequencies.update { it + (soundId to frequency) }
        _scene.update { it.withFrequency(soundId, frequency) }
    }

    override suspend fun replaceWith(volumes: Map<String, Float>) =
        replaceWith(volumes.map { (soundId, volume) -> Layer.Bed(soundId, volume.coerceIn(0f, 1f)) })

    override suspend fun replaceWith(scene: Scene) = replaceWith(scene.layers)

    private suspend fun replaceWith(layers: List<Layer>) {
        edits.update { it + 1 }
        soundEdits.update { it + 1 }
        val soundsById = soundRepository.getSounds().first().associateBy { it.id }
        rememberLevels(layers)

        _scene.value = Scene(
            layers.mapNotNull { layer ->
                soundsById[layer.soundId]?.takeIf { it.isDownloaded }?.let { layerFor(it, layer.volume) }
            }.take(Scene.MAX_LAYERS)
        )
    }

    private fun rememberLevels(layers: List<Layer>) {
        volumes.update { remembered -> remembered + layers.associate { it.soundId to it.volume } }
        frequencies.update { remembered ->
            remembered + layers.filterIsInstance<Layer.Event>().associate { it.soundId to it.frequency }
        }
    }

    override fun clear() {
        edits.update { it + 1 }
        soundEdits.update { it + 1 }
        _scene.value = Scene.EMPTY
    }

    private fun layerFor(sound: Sound, volume: Float): Layer = when (sound.kind) {
        SoundKind.BED -> Layer.Bed(sound.id, volume)
        SoundKind.EVENT -> Layer.Event(sound.id, volume, frequencies.value[sound.id] ?: sound.defaultFrequency)
    }
}
